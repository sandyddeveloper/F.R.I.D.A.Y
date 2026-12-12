import json
import re
import time
import uuid
from db import get_conn
from memory_db import log_action, save_memory, search_memories

TOOL_RISK_LEVELS = {
    "tasks.summary": "L0",
    "memories.search": "L0",
    "memories.save": "L1",
    "fitness.log": "L1",
    "fitness.summary": "L0",
    "finance.log": "L1",
    "finance.summary": "L0",
    "developer.summary": "L0",
    "developer.log": "L1",
    "phone.digest": "L0",
    "home.status": "L0",
    "home.toggle": "L1",
    "external.send_message": "L2",
    "finance.transfer": "L3",
    "system.delete_all": "L3",
}


def execute_tool(tool_name: str, args: dict, agent_id: str) -> dict:
    """Execute a registered, deterministic tool against the phone SQLite DB."""
    now = int(time.time() * 1000)
    with get_conn() as conn:
        if tool_name == "memories.save":
            res = save_memory(
                conn,
                content=args.get("content", ""),
                memory_type=args.get("memory_type", "FACT"),
                project=args.get("project", "general"),
                source=args.get("source", agent_id),
            )
        elif tool_name == "memories.search":
            res = {"items": search_memories(conn, args.get("query", ""), args.get("memory_type", ""), 5)}
        elif tool_name == "finance.log":
            amount = float(args.get("amount", 0))
            cat = str(args.get("category", "GENERAL")).upper()
            desc = str(args.get("description", "Expense"))
            eid = uuid.uuid4().hex[:12]
            conn.execute(
                "INSERT INTO expenses (id, amount, currency, category, description, source, ts) VALUES (?, ?, 'INR', ?, ?, ?, ?)",
                (eid, amount, cat, desc, args.get("source", "VOICE"), now),
            )
            conn.commit()
            res = {"id": eid, "amount": amount, "currency": "INR", "category": cat, "description": desc}
        elif tool_name == "finance.summary":
            rows = conn.execute("SELECT category, SUM(amount) as total FROM expenses GROUP BY category").fetchall()
            total = sum(r["total"] or 0 for r in rows)
            res = {"total_spent": total, "by_category": [dict(r) for r in rows]}
        elif tool_name == "fitness.log":
            wid = uuid.uuid4().hex[:12]
            title = str(args.get("title", "Workout Session"))
            cat = str(args.get("category", "STRENGTH")).upper()
            dur = int(args.get("duration_min", 30))
            cal = int(args.get("calories", dur * 7))
            conn.execute(
                "INSERT INTO workouts (id, title, category, duration_min, calories, notes, ts) VALUES (?, ?, ?, ?, ?, ?, ?)",
                (wid, title, cat, dur, cal, args.get("notes", ""), now),
            )
            conn.commit()
            res = {"id": wid, "title": title, "category": cat, "duration_min": dur, "calories": cal}
        elif tool_name == "fitness.summary":
            rows = conn.execute("SELECT * FROM workouts ORDER BY ts DESC LIMIT 7").fetchall()
            res = {"recent_count": len(rows), "workouts": [dict(r) for r in rows]}
        elif tool_name == "developer.summary":
            rows = conn.execute("SELECT * FROM dev_events ORDER BY ts DESC LIMIT 10").fetchall()
            res = {"events": [dict(r) for r in rows]}
        elif tool_name == "developer.log":
            did = uuid.uuid4().hex[:12]
            conn.execute(
                "INSERT INTO dev_events (id, repo, event_type, title, status, ts) VALUES (?, ?, ?, ?, 'OPEN', ?)",
                (did, args.get("repo", "friday-os"), args.get("event_type", "PR"), args.get("title", "Update"), now),
            )
            conn.commit()
            res = {"id": did, "repo": args.get("repo", "friday-os"), "title": args.get("title", "Update")}
        elif tool_name == "phone.digest":
            rows = conn.execute(
                "SELECT event_type, payload_json, created_at FROM events WHERE event_type LIKE 'PHONE_%' ORDER BY created_at DESC LIMIT 8"
            ).fetchall()
            res = {"notifications": [dict(r) for r in rows]}
        elif tool_name == "home.status":
            rows = conn.execute("SELECT * FROM home_devices ORDER BY name").fetchall()
            res = {"devices": [dict(r) for r in rows]}
        elif tool_name == "home.toggle":
            did = args.get("device_id", "tv-riaan")
            state = args.get("state", "ON").upper()
            conn.execute("UPDATE home_devices SET state = ?, updated_at = ? WHERE id = ?", (state, now, did))
            conn.commit()
            res = {"device_id": did, "state": state}
        elif tool_name == "tasks.summary":
            pending = conn.execute("SELECT COUNT(*) as c FROM approvals WHERE status = 'PENDING'").fetchone()["c"]
            mems = conn.execute("SELECT COUNT(*) as c FROM memories").fetchone()["c"]
            res = {"pending_approvals": pending, "saved_memories": mems}
        else:
            res = {"note": f"Queued {tool_name}", "args": args}

        log_action(conn, agent_id, tool_name, args, res, TOOL_RISK_LEVELS.get(tool_name, "L1"), "SUCCESS")
        return res


def classify_intent(text: str) -> tuple:
    """Fast deterministic intent router for the 7 specialized agents."""
    low = text.lower().strip()

    # High-impact L2/L3 detection (always requires approval)
    if any(k in low for k in ("transfer", "send money", "pay ", "wire ")) and re.search(r"\d+", low):
        return ("finance", "finance.transfer", {"request": text})
    if any(k in low for k in ("send email", "send whatsapp", "message ", "post to ")):
        return ("phone", "external.send_message", {"request": text})
    if "delete all" in low or "wipe " in low:
        return ("memory", "system.delete_all", {"request": text})

    # Memory capture / recall
    if low.startswith("remember ") or "save memory" in low or "note that" in low:
        clean = re.sub(r"^(remember\s+(that\s+)?|note\s+that\s+)", "", text.strip(), flags=re.I)
        mtype = "DECISION" if "decid" in low else "PROJECT" if "project" in low else "FACT"
        return ("memory", "memories.save", {"content": clean, "memory_type": mtype})
    if any(k in low for k in ("what did we", "remember?", "recall", "search memory", "what time does")):
        return ("memory", "memories.search", {"query": text})

    # Finance expense parsing
    m_exp = re.search(r"(?:spent|paid|expense|cost)\s*(?:rs\.?|inr|₹)?\s*(\d+(?:\.\d+)?)\s*(?:rupees|rs|inr)?\s*(?:on|for)?\s*(.*)", low)
    if m_exp:
        amt = float(m_exp.group(1))
        desc = (m_exp.group(2) or "Expense").strip().title()
        cat = "FOOD" if any(w in low for w in ("lunch", "dinner", "breakfast", "coffee", "food", "tea")) else "TRAVEL" if any(w in low for w in ("uber", "cab", "bus", "train", "fuel", "petrol")) else "GENERAL"
        return ("finance", "finance.log", {"amount": amt, "category": cat, "description": desc, "source": "CHAT"})
    if any(k in low for k in ("budget", "expense", "spending", "finance")):
        return ("finance", "finance.summary", {})

    # Fitness
    m_fit = re.search(r"(?:log|did|finished|completed)\s+(?:a\s+)?(\d+)\s*(?:min|mins|minutes)?\s*(.*workout|run|push|pull|leg|cardio|walk|gym)", low)
    if m_fit:
        return ("fitness", "fitness.log", {"duration_min": int(m_fit.group(1)), "title": m_fit.group(2).strip().title()})
    if any(k in low for k in ("workout", "fitness", "gym", "exercise")):
        return ("fitness", "fitness.summary", {})

    # Home / TV / Laptop
    if any(k in low for k in ("evening mode", "turn on tv", "smart home", "home device", "riaan")):
        if "evening mode" in low or "turn on" in low:
            return ("home", "home.toggle", {"device_id": "tv-riaan", "state": "ON"})
        return ("home", "home.status", {})

    # Developer
    if any(k in low for k in ("github", "pull request", "pr ", "build", "repo", "sonar")):
        return ("developer", "developer.summary", {})

    # Phone digest
    if any(k in low for k in ("notification", "battery", "phone status", "alerts")):
        return ("phone", "phone.digest", {})

    # Default: Life Agent briefing/planning
    return ("life", "tasks.summary", {})
