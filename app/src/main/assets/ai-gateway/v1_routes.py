import json
import time
import uuid
from fastapi import APIRouter, HTTPException, Request
from fastapi.responses import Response
from agents import execute_tool
from db import get_config, get_conn, set_config
from engine import run_autonomous_turn
from memory_db import delete_memory, save_memory, search_memories
from workflows import emit_event, run_workflow

router = APIRouter(prefix="/api/v1")


@router.get("/health")
async def v1_health():
    with get_conn() as conn:
        agents_count = conn.execute("SELECT COUNT(*) as c FROM agents WHERE enabled = 1").fetchone()["c"]
        pending_approvals = conn.execute("SELECT COUNT(*) as c FROM approvals WHERE status = 'PENDING'").fetchone()["c"]
        memories_count = conn.execute("SELECT COUNT(*) as c FROM memories").fetchone()["c"]
    return {
        "ok": True,
        "service": "F.I.R.D.A.Y. Server",
        "state": "READY",
        "active_model": get_config("active_model", "qwen2.5:1.5b"),
        "speed_profile": get_config("speed_profile", "turbo"),
        "battery_pct": get_config("device_battery_pct", "100"),
        "ram_avail_mb": get_config("device_ram_avail_mb", "0"),
        "thermal_ok": get_config("device_thermal_ok", "1") == "1",
        "agents_active": agents_count,
        "pending_approvals": pending_approvals,
        "memories_count": memories_count,
        "timezone": "Asia/Kolkata",
    }


@router.get("/briefing")
async def v1_briefing():
    with get_conn() as conn:
        approvals = conn.execute("SELECT COUNT(*) as c FROM approvals WHERE status = 'PENDING'").fetchone()["c"]
        workouts = conn.execute("SELECT COUNT(*) as c FROM workouts").fetchone()["c"]
        spent = conn.execute("SELECT COALESCE(SUM(amount), 0) as s FROM expenses").fetchone()["s"]
        mems = conn.execute("SELECT COUNT(*) as c FROM memories").fetchone()["c"]
        dev = conn.execute("SELECT COUNT(*) as c FROM dev_events WHERE status = 'OPEN'").fetchone()["c"]
    return {
        "ok": True,
        "headline": "Good day. F.I.R.D.A.Y. local intelligence is online.",
        "pending_approvals": approvals,
        "workouts_logged": workouts,
        "total_spent_inr": spent,
        "memories_count": mems,
        "dev_updates": dev,
    }


@router.post("/chat")
async def v1_chat(req: Request):
    body = await req.json()
    text = (body.get("message") or "").strip()
    if not text:
        raise HTTPException(status_code=400, detail="message required")
    conv_id = body.get("conversation_id", "default")
    return await run_autonomous_turn(text, conv_id)


@router.get("/chat/history")
async def v1_chat_history(conversation_id: str = "default"):
    with get_conn() as conn:
        rows = conn.execute(
            "SELECT * FROM messages WHERE conversation_id = ? ORDER BY created_at DESC LIMIT 30",
            (conversation_id,),
        ).fetchall()
    return {"ok": True, "messages": [dict(r) for r in reversed(rows)]}


@router.get("/agents")
async def v1_agents():
    with get_conn() as conn:
        rows = conn.execute("SELECT * FROM agents ORDER BY id").fetchall()
    return {"ok": True, "agents": [dict(r) for r in rows]}


@router.post("/agents/{agent_id}/run")
async def v1_run_agent(agent_id: str, req: Request):
    body = await req.json() if (await req.body()) else {}
    tool_map = {
        "life": "tasks.summary",
        "developer": "developer.summary",
        "phone": "phone.digest",
        "memory": "memories.search",
        "fitness": "fitness.summary",
        "finance": "finance.summary",
        "home": "home.status",
    }
    tool = body.get("tool") or tool_map.get(agent_id, "tasks.summary")
    return {"ok": True, "agent_id": agent_id, "result": execute_tool(tool, body.get("arguments", {}), agent_id)}


@router.get("/memories/search")
async def v1_search_memories(q: str = "", memory_type: str = "", limit: int = 20):
    with get_conn() as conn:
        items = search_memories(conn, q, memory_type, limit)
    return {"ok": True, "items": items}


@router.post("/memories")
async def v1_add_memory(req: Request):
    body = await req.json()
    content = (body.get("content") or "").strip()
    if not content:
        raise HTTPException(status_code=400, detail="content required")
    with get_conn() as conn:
        item = save_memory(conn, content, body.get("memory_type", "FACT"), body.get("project", "general"), "manual")
    return {"ok": True, "item": item}


@router.delete("/memories/{mid}")
async def v1_delete_memory(mid: str):
    with get_conn() as conn:
        ok = delete_memory(conn, mid)
    return {"ok": ok}


@router.get("/workflows")
async def v1_list_workflows():
    with get_conn() as conn:
        wfs = [dict(r) for r in conn.execute("SELECT * FROM workflows ORDER BY updated_at DESC").fetchall()]
        runs = [dict(r) for r in conn.execute("SELECT * FROM workflow_runs ORDER BY started_at DESC LIMIT 20").fetchall()]
    return {"ok": True, "workflows": wfs, "runs": runs}


@router.post("/workflows")
async def v1_create_workflow(req: Request):
    body = await req.json()
    wid = uuid.uuid4().hex[:12]
    now = int(time.time() * 1000)
    name = (body.get("name") or "Custom Automation").strip()
    agent_id = body.get("agent_id", "life")
    steps = body.get("steps") or [{"tool": body.get("tool", "tasks.summary"), "arguments": {}}]
    with get_conn() as conn:
        conn.execute(
            "INSERT INTO workflows (id, name, agent_id, trigger_type, trigger_expr, steps_json, enabled, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?)",
            (wid, name, agent_id, body.get("trigger_type", "schedule"), body.get("trigger_expr", "0 21 * * *"), json.dumps(steps), now, now),
        )
        conn.commit()
    return {"ok": True, "id": wid, "name": name}


@router.post("/workflows/{wid}/run")
async def v1_trigger_workflow(wid: str):
    return run_workflow(wid, f"manual:{wid}:{int(time.time())}")


@router.post("/workflows/tick")
async def v1_workflows_tick():
    with get_conn() as conn:
        wfs = conn.execute("SELECT id FROM workflows WHERE enabled = 1").fetchall()
    ran = [run_workflow(w["id"]) for w in wfs]
    return {"ok": True, "executed": len(ran)}


@router.get("/approvals")
async def v1_list_approvals():
    with get_conn() as conn:
        rows = [dict(r) for r in conn.execute("SELECT * FROM approvals ORDER BY created_at DESC LIMIT 30").fetchall()]
    return {"ok": True, "approvals": rows}


@router.post("/approvals/{aid}")
async def v1_resolve_approval(aid: str, req: Request):
    body = await req.json()
    decision = str(body.get("decision", "APPROVE")).upper()
    now = int(time.time() * 1000)
    with get_conn() as conn:
        row = conn.execute("SELECT * FROM approvals WHERE id = ?", (aid,)).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="Approval not found")
        new_status = "APPROVED" if decision == "APPROVE" else "REJECTED"
        conn.execute("UPDATE approvals SET status = ?, resolved_at = ? WHERE id = ?", (new_status, now, aid))
        conn.commit()
    result = None
    if new_status == "APPROVED":
        result = execute_tool(row["action_type"], json.loads(row["payload_json"] or "{}"), row["agent_id"])
    return {"ok": True, "status": new_status, "result": result}


@router.get("/logs")
async def v1_logs():
    with get_conn() as conn:
        rows = [dict(r) for r in conn.execute("SELECT * FROM action_logs ORDER BY created_at DESC LIMIT 40").fetchall()]
    return {"ok": True, "logs": rows}


@router.post("/events")
async def v1_post_event(req: Request):
    body = await req.json()
    ev = emit_event(body.get("event_type", "CUSTOM"), body.get("source", "android"), body.get("payload", {}))
    return {"ok": True, "event": ev}


@router.post("/device/telemetry")
async def v1_device_telemetry(req: Request):
    body = await req.json()
    for k in ("device_battery_pct", "device_ram_avail_mb", "device_thermal_ok"):
        if k in body:
            set_config(k, str(body[k]))
    return {"ok": True}


@router.get("/fitness")
async def v1_get_fitness():
    with get_conn() as conn:
        rows = [dict(r) for r in conn.execute("SELECT * FROM workouts ORDER BY ts DESC LIMIT 20").fetchall()]
    return {"ok": True, "workouts": rows}


@router.post("/fitness")
async def v1_add_fitness(req: Request):
    body = await req.json()
    return {"ok": True, "workout": execute_tool("fitness.log", body, "fitness")}


@router.get("/finance")
async def v1_get_finance():
    with get_conn() as conn:
        expenses = [dict(r) for r in conn.execute("SELECT * FROM expenses ORDER BY ts DESC LIMIT 30").fetchall()]
        budgets = [dict(r) for r in conn.execute("SELECT * FROM budgets").fetchall()]
        total = conn.execute("SELECT COALESCE(SUM(amount), 0) as s FROM expenses").fetchone()["s"]
    return {"ok": True, "total_spent": total, "expenses": expenses, "budgets": budgets}


@router.post("/finance")
async def v1_add_finance(req: Request):
    body = await req.json()
    return {"ok": True, "expense": execute_tool("finance.log", body, "finance")}


@router.get("/developer")
async def v1_get_developer():
    with get_conn() as conn:
        rows = [dict(r) for r in conn.execute("SELECT * FROM dev_events ORDER BY ts DESC LIMIT 20").fetchall()]
    return {"ok": True, "events": rows}


@router.post("/developer")
async def v1_add_developer(req: Request):
    body = await req.json()
    return {"ok": True, "event": execute_tool("developer.log", body, "developer")}


@router.get("/home")
async def v1_get_home():
    with get_conn() as conn:
        rows = [dict(r) for r in conn.execute("SELECT * FROM home_devices ORDER BY name").fetchall()]
    return {"ok": True, "devices": rows}


@router.post("/home/toggle")
async def v1_toggle_home(req: Request):
    body = await req.json()
    return {"ok": True, "device": execute_tool("home.toggle", body, "home")}


@router.post("/tts")
async def v1_tts(req: Request):
    """Synthesize natural human neural speech (en-IN-PrabhatNeural) via edge-tts."""
    body = await req.json()
    text = (body.get("text") or "").strip()
    if not text:
        raise HTTPException(status_code=400, detail="text required")
    voice = body.get("voice") or "en-IN-PrabhatNeural"
    rate = body.get("rate") or "+4%"
    pitch = body.get("pitch") or "+2Hz"
    try:
        import edge_tts
        comm = edge_tts.Communicate(text=text, voice=voice, rate=rate, pitch=pitch)
        buf = bytearray()
        async for chunk in comm.stream():
            if chunk.get("type") == "audio":
                buf.extend(chunk["data"])
        return Response(content=bytes(buf), media_type="audio/mpeg")
    except Exception as e:
        raise HTTPException(status_code=503, detail=f"Neural TTS unavailable: {e}")


DEFAULT_DASH_CONFIG = {
    "expenses": True,
    "tasks": True,
    "gym": True,
    "plans": True,
    "memories": True,
    "home": True,
}


@router.get("/dashboard/config")
async def v1_get_dashboard_config():
    raw = get_config("dashboard_cards", "")
    cards = dict(DEFAULT_DASH_CONFIG)
    if raw:
        try:
            saved = json.loads(raw)
            if isinstance(saved, dict):
                for k in DEFAULT_DASH_CONFIG:
                    if k in saved:
                        cards[k] = bool(saved[k])
        except Exception:
            pass
    return {"ok": True, "cards": cards}


@router.post("/dashboard/config")
async def v1_set_dashboard_config(req: Request):
    body = await req.json()
    incoming = body.get("cards") if isinstance(body.get("cards"), dict) else body
    cards = dict(DEFAULT_DASH_CONFIG)
    for k in DEFAULT_DASH_CONFIG:
        if k in incoming:
            cards[k] = bool(incoming[k])
    set_config("dashboard_cards", json.dumps(cards))
    return {"ok": True, "cards": cards}
