import json
import time
import uuid
import httpx
from agents import TOOL_RISK_LEVELS, classify_intent, execute_tool
from db import get_config, get_conn
from memory_db import search_memories


async def run_autonomous_turn(user_text: str, conversation_id: str = "default") -> dict:
    """5-step F.I.R.D.A.Y. decision lifecycle: Observe -> Understand -> Plan -> Authorize -> Execute & Verify."""
    now = int(time.time() * 1000)

    # 1. Observe & Understand
    agent_id, tool_name, tool_args = classify_intent(user_text)
    risk_level = TOOL_RISK_LEVELS.get(tool_name, "L0")

    with get_conn() as conn:
        memories = search_memories(conn, user_text, limit=4)
        conn.execute(
            "INSERT OR IGNORE INTO conversations (id, title, created_at, updated_at) VALUES (?, 'F.I.R.D.A.Y. Hub', ?, ?)",
            (conversation_id, now, now),
        )
        conn.execute(
            "INSERT INTO messages (id, conversation_id, role, content, agent_id, created_at) VALUES (?, ?, 'user', ?, ?, ?)",
            (uuid.uuid4().hex[:12], conversation_id, user_text, agent_id, now),
        )
        conn.commit()

    # 2. Plan & Authorize (L2/L3 require explicit approval in Friday OS)
    approval_created = None
    tool_result = None
    if risk_level in ("L2", "L3"):
        aid = uuid.uuid4().hex[:12]
        with get_conn() as conn:
            conn.execute(
                "INSERT INTO approvals (id, agent_id, action_type, title, payload_json, risk_level, status, created_at) VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?)",
                (aid, agent_id, tool_name, user_text[:80], json.dumps(tool_args), risk_level, now),
            )
            conn.commit()
        approval_created = {"id": aid, "risk_level": risk_level, "tool": tool_name, "status": "PENDING"}
        reply = f"Approval required ({risk_level}): I queued '{tool_name}' via the {agent_id.title()} Agent. Approve or reject it in Agents & Approvals."
    else:
        # 3. Execute & Verify
        tool_result = execute_tool(tool_name, tool_args, agent_id)
        reply = await _synthesize_reply(user_text, agent_id, tool_name, tool_result, memories)

    trace = {
        "agent": agent_id,
        "tool": tool_name,
        "risk_level": risk_level,
        "memories_used": len(memories),
        "approval": approval_created,
        "result": tool_result,
    }

    with get_conn() as conn:
        conn.execute(
            "INSERT INTO messages (id, conversation_id, role, content, agent_id, trace_json, created_at) VALUES (?, ?, 'assistant', ?, ?, ?, ?)",
            (uuid.uuid4().hex[:12], conversation_id, reply, agent_id, json.dumps(trace), int(time.time() * 1000)),
        )
        conn.commit()

    return {"ok": True, "reply": reply, "agent": agent_id, "trace": trace}


async def _synthesize_reply(user_text: str, agent_id: str, tool_name: str, tool_result: dict, memories: list) -> str:
    """Use local Ollama model for natural response, with instant deterministic fallback if model is idle/offline."""
    ollama_url = get_config("ollama_url", "http://127.0.0.1:11434").rstrip("/")
    model = get_config("active_model", "qwen2.5:1.5b")
    mem_ctx = "\n".join([f"- [{m['memory_type']}] {m['content']}" for m in memories[:3]])
    prompt = (
        f"You are F.I.R.D.A.Y., a concise local-first personal AI on the user's phone.\n"
        f"Active Agent: {agent_id} | Tool Executed: {tool_name}\n"
        f"Tool Result JSON: {json.dumps(tool_result)}\n"
        f"Relevant Memories:\n{mem_ctx or 'None'}\n\n"
        f"Reply concisely in 1-3 sentences confirming the exact result."
    )
    try:
        async with httpx.AsyncClient(timeout=20.0) as client:
            r = await client.post(
                f"{ollama_url}/api/chat",
                json={
                    "model": model,
                    "messages": [
                        {"role": "system", "content": prompt},
                        {"role": "user", "content": user_text},
                    ],
                    "stream": False,
                    "options": {"num_predict": 120, "temperature": 0.2},
                },
            )
            if r.status_code == 200:
                msg = (r.json().get("message") or {}).get("content", "").strip()
                if msg:
                    return msg
    except Exception:
        pass

    # Deterministic fallback so Friday OS never stalls even when LLM is unloaded
    if tool_name == "memories.save":
        return f"Saved to {tool_result.get('memory_type', 'FACT')} memory: {tool_result.get('content', '')}"
    if tool_name == "memories.search":
        items = tool_result.get("items", [])
        if not items:
            return "No matching memories found in your local vault."
        return "Found in memory:\n" + "\n".join([f"• [{i['memory_type']}] {i['content']}" for i in items[:3]])
    if tool_name == "finance.log":
        return f"Logged ₹{tool_result.get('amount', 0):.0f} under {tool_result.get('category')} ({tool_result.get('description')})."
    if tool_name == "finance.summary":
        return f"Total recorded spend: ₹{tool_result.get('total_spent', 0):.0f}."
    if tool_name == "fitness.log":
        return f"Logged {tool_result.get('title')} ({tool_result.get('duration_min')} min, ~{tool_result.get('calories')} kcal)."
    if tool_name == "fitness.summary":
        return f"You have {tool_result.get('recent_count', 0)} recent workouts logged."
    if tool_name == "home.toggle":
        return f"Updated {tool_result.get('device_id')} state to {tool_result.get('state')}."
    return f"[{agent_id.title()} Agent] Executed {tool_name}: {json.dumps(tool_result)}"
