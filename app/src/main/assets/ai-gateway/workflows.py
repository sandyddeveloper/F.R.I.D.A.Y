import json
import time
import uuid
from agents import TOOL_RISK_LEVELS, execute_tool
from db import get_conn


def emit_event(event_type: str, source: str, payload: dict) -> dict:
    eid = uuid.uuid4().hex[:12]
    now = int(time.time() * 1000)
    with get_conn() as conn:
        conn.execute(
            "INSERT INTO events (id, event_type, source, payload_json, handled, created_at) VALUES (?, ?, ?, ?, 0, ?)",
            (eid, event_type, source, json.dumps(payload), now),
        )
        conn.commit()
    return {"id": eid, "event_type": event_type, "source": source, "created_at": now}


def run_workflow(workflow_id: str, idempotency_key: str = "") -> dict:
    """Execute a workflow safely with idempotency protection and step logging."""
    now = int(time.time() * 1000)
    idem = idempotency_key or f"{workflow_id}:{now // 60000}"

    with get_conn() as conn:
        existing = conn.execute("SELECT * FROM workflow_runs WHERE idempotency_key = ?", (idem,)).fetchone()
        if existing:
            return {"ok": True, "deduplicated": True, "run": dict(existing)}

        wf = conn.execute("SELECT * FROM workflows WHERE id = ?", (workflow_id,)).fetchone()
        if not wf:
            return {"ok": False, "error": "Workflow not found"}

        run_id = uuid.uuid4().hex[:12]
        conn.execute(
            "INSERT INTO workflow_runs (id, workflow_id, status, started_at, idempotency_key) VALUES (?, ?, 'RUNNING', ?, ?)",
            (run_id, workflow_id, now, idem),
        )
        conn.commit()

    steps = json.loads(wf["steps_json"] or "[]")
    outputs = []
    status = "COMPLETED"
    for step in steps[:8]:
        tool = step.get("tool", "tasks.summary")
        args = step.get("arguments", {})
        if TOOL_RISK_LEVELS.get(tool, "L1") in ("L2", "L3"):
            with get_conn() as conn:
                conn.execute(
                    "INSERT INTO approvals (id, agent_id, action_type, title, payload_json, risk_level, status, created_at) VALUES (?, ?, ?, ?, ?, 'L2', 'PENDING', ?)",
                    (uuid.uuid4().hex[:12], wf["agent_id"], tool, f"Workflow: {wf['name']}", json.dumps(args), now),
                )
                conn.commit()
            outputs.append({"tool": tool, "status": "PENDING_APPROVAL"})
            status = "WAITING_APPROVAL"
        else:
            res = execute_tool(tool, args, wf["agent_id"])
            outputs.append({"tool": tool, "result": res})

    summary = json.dumps(outputs)[:400]
    with get_conn() as conn:
        conn.execute(
            "UPDATE workflow_runs SET status = ?, summary = ?, completed_at = ? WHERE id = ?",
            (status, summary, int(time.time() * 1000), run_id),
        )
        conn.commit()
    return {"ok": True, "run_id": run_id, "status": status, "outputs": outputs}
