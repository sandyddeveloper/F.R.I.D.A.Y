import json
import math
import re
import sqlite3
import time
import uuid

DEFAULT_AGENTS = [
    ("life", "Life Agent", "Schedule, reminders, daily briefing & task planning"),
    ("developer", "Developer Agent", "GitHub repos, PR summaries, build & CI monitoring"),
    ("phone", "Phone Agent", "Notification classification, battery & device health"),
    ("memory", "Memory Agent", "Persistent personal knowledge, decisions & facts"),
    ("fitness", "Fitness Agent", "Workout tracking, goals & weekly progress"),
    ("finance", "Finance Agent", "Voice/text expense logging, budgets & alerts"),
    ("home", "Home Agent", "TV/RIAAN, smart devices & laptop controller"),
]


def init_friday_tables(conn: sqlite3.Connection) -> None:
    """Create F.I.R.D.A.Y. core, memory, workflow, approval & domain tables."""
    conn.executescript(
        """
        PRAGMA foreign_keys = ON;

        CREATE TABLE IF NOT EXISTS agents (
            id TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            description TEXT NOT NULL,
            enabled INTEGER NOT NULL DEFAULT 1,
            last_run_at INTEGER NOT NULL DEFAULT 0,
            runs_count INTEGER NOT NULL DEFAULT 0
        );

        CREATE TABLE IF NOT EXISTS conversations (
            id TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS messages (
            id TEXT PRIMARY KEY,
            conversation_id TEXT NOT NULL,
            role TEXT NOT NULL,
            content TEXT NOT NULL,
            agent_id TEXT DEFAULT '',
            trace_json TEXT DEFAULT '{}',
            created_at INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS memories (
            id TEXT PRIMARY KEY,
            memory_type TEXT NOT NULL DEFAULT 'FACT',
            project TEXT NOT NULL DEFAULT 'general',
            content TEXT NOT NULL,
            source TEXT NOT NULL DEFAULT 'user',
            confidence REAL NOT NULL DEFAULT 1.0,
            sensitivity TEXT NOT NULL DEFAULT 'NORMAL',
            created_at INTEGER NOT NULL,
            expires_at INTEGER DEFAULT NULL,
            last_accessed_at INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS idx_memories_type ON memories(memory_type);

        CREATE TABLE IF NOT EXISTS workflows (
            id TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            agent_id TEXT NOT NULL,
            trigger_type TEXT NOT NULL DEFAULT 'schedule',
            trigger_expr TEXT NOT NULL DEFAULT '0 21 * * *',
            steps_json TEXT NOT NULL DEFAULT '[]',
            enabled INTEGER NOT NULL DEFAULT 1,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS workflow_runs (
            id TEXT PRIMARY KEY,
            workflow_id TEXT NOT NULL,
            status TEXT NOT NULL,
            summary TEXT NOT NULL DEFAULT '',
            started_at INTEGER NOT NULL,
            completed_at INTEGER DEFAULT NULL,
            idempotency_key TEXT UNIQUE
        );

        CREATE TABLE IF NOT EXISTS approvals (
            id TEXT PRIMARY KEY,
            agent_id TEXT NOT NULL,
            action_type TEXT NOT NULL,
            title TEXT NOT NULL,
            payload_json TEXT NOT NULL DEFAULT '{}',
            risk_level TEXT NOT NULL DEFAULT 'L2',
            status TEXT NOT NULL DEFAULT 'PENDING',
            created_at INTEGER NOT NULL,
            resolved_at INTEGER DEFAULT NULL
        );

        CREATE TABLE IF NOT EXISTS action_logs (
            id TEXT PRIMARY KEY,
            agent_id TEXT NOT NULL,
            tool_name TEXT NOT NULL,
            arguments_json TEXT NOT NULL DEFAULT '{}',
            result_json TEXT NOT NULL DEFAULT '{}',
            risk_level TEXT NOT NULL DEFAULT 'L0',
            status TEXT NOT NULL,
            created_at INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS events (
            id TEXT PRIMARY KEY,
            event_type TEXT NOT NULL,
            source TEXT NOT NULL,
            payload_json TEXT NOT NULL DEFAULT '{}',
            handled INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS workouts (
            id TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            category TEXT NOT NULL DEFAULT 'STRENGTH',
            duration_min INTEGER NOT NULL DEFAULT 30,
            calories INTEGER NOT NULL DEFAULT 200,
            notes TEXT NOT NULL DEFAULT '',
            ts INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS expenses (
            id TEXT PRIMARY KEY,
            amount REAL NOT NULL,
            currency TEXT NOT NULL DEFAULT 'INR',
            category TEXT NOT NULL DEFAULT 'GENERAL',
            description TEXT NOT NULL,
            source TEXT NOT NULL DEFAULT 'MANUAL',
            ts INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS budgets (
            category TEXT PRIMARY KEY,
            monthly_limit REAL NOT NULL
        );

        CREATE TABLE IF NOT EXISTS dev_events (
            id TEXT PRIMARY KEY,
            repo TEXT NOT NULL,
            event_type TEXT NOT NULL,
            title TEXT NOT NULL,
            status TEXT NOT NULL DEFAULT 'OPEN',
            ts INTEGER NOT NULL
        );

        CREATE TABLE IF NOT EXISTS home_devices (
            id TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            device_type TEXT NOT NULL,
            endpoint TEXT NOT NULL DEFAULT '',
            state TEXT NOT NULL DEFAULT 'OFF',
            updated_at INTEGER NOT NULL
        );
        """
    )
    try:
        conn.execute(
            "CREATE VIRTUAL TABLE IF NOT EXISTS memories_fts USING fts5(id UNINDEXED, content, project, memory_type)"
        )
    except sqlite3.OperationalError:
        pass

    for aid, name, desc in DEFAULT_AGENTS:
        conn.execute(
            "INSERT OR IGNORE INTO agents (id, name, description) VALUES (?, ?, ?)",
            (aid, name, desc),
        )
    now = int(time.time() * 1000)
    conn.execute(
        "INSERT OR IGNORE INTO budgets (category, monthly_limit) VALUES ('FOOD', 8000), ('TRAVEL', 5000), ('GENERAL', 10000)"
    )
    conn.execute(
        "INSERT OR IGNORE INTO home_devices (id, name, device_type, endpoint, state, updated_at) VALUES "
        "('tv-riaan', 'Living Room Android TV', 'TV', 'riaan://local', 'STANDBY', ?),"
        "('lap-main', 'Primary Laptop', 'LAPTOP', 'friday-lap://9876', 'READY', ?)",
        (now, now),
    )


def save_memory(conn: sqlite3.Connection, content: str, memory_type: str = "FACT", project: str = "general", source: str = "user") -> dict:
    now = int(time.time() * 1000)
    mid = uuid.uuid4().hex[:12]
    mtype = memory_type.upper()
    conn.execute(
        "INSERT INTO memories (id, memory_type, project, content, source, created_at, last_accessed_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
        (mid, mtype, project, content, source, now, now),
    )
    try:
        conn.execute(
            "INSERT INTO memories_fts (id, content, project, memory_type) VALUES (?, ?, ?, ?)",
            (mid, content, project, mtype),
        )
    except sqlite3.OperationalError:
        pass
    conn.commit()
    return {"id": mid, "memory_type": mtype, "project": project, "content": content, "source": source, "created_at": now}


def _cosine_overlap(q_tokens: set, text: str) -> float:
    t_tokens = set(re.findall(r"[a-z0-9]+", text.lower()))
    if not q_tokens or not t_tokens:
        return 0.0
    return len(q_tokens & t_tokens) / math.sqrt(len(q_tokens) * len(t_tokens))


def search_memories(conn: sqlite3.Connection, query: str = "", memory_type: str = "", limit: int = 12) -> list:
    now = int(time.time() * 1000)
    q = query.strip()
    rows = []
    if q:
        try:
            fts_q = " OR ".join(re.findall(r"[a-zA-Z0-9]+", q)[:6])
            if fts_q:
                sql = "SELECT m.* FROM memories m JOIN memories_fts f ON m.id = f.id WHERE memories_fts MATCH ?"
                params = [fts_q]
                if memory_type:
                    sql += " AND m.memory_type = ?"
                    params.append(memory_type.upper())
                sql += " LIMIT ?"
                params.append(limit)
                rows = conn.execute(sql, params).fetchall()
        except sqlite3.OperationalError:
            rows = []

    if not rows:
        sql = "SELECT * FROM memories WHERE (expires_at IS NULL OR expires_at > ?)"
        params: list = [now]
        if memory_type:
            sql += " AND memory_type = ?"
            params.append(memory_type.upper())
        if q:
            sql += " AND (LOWER(content) LIKE ? OR LOWER(project) LIKE ?)"
            like = f"%{q.lower()}%"
            params.extend([like, like])
        sql += " ORDER BY last_accessed_at DESC LIMIT ?"
        params.append(limit * 2)
        rows = conn.execute(sql, params).fetchall()

    q_tokens = set(re.findall(r"[a-z0-9]+", q.lower()))
    results = []
    for r in rows:
        item = dict(r)
        item["score"] = round(_cosine_overlap(q_tokens, item["content"]), 3) if q_tokens else 1.0
        results.append(item)
    results.sort(key=lambda x: (x["score"], x["last_accessed_at"]), reverse=True)
    return results[:limit]


def delete_memory(conn: sqlite3.Connection, mid: str) -> bool:
    cur = conn.execute("DELETE FROM memories WHERE id = ?", (mid,))
    try:
        conn.execute("DELETE FROM memories_fts WHERE id = ?", (mid,))
    except sqlite3.OperationalError:
        pass
    conn.commit()
    return cur.rowcount > 0


def log_action(conn: sqlite3.Connection, agent_id: str, tool_name: str, arguments: dict, result: dict, risk_level: str = "L0", status: str = "SUCCESS") -> str:
    lid = uuid.uuid4().hex[:12]
    now = int(time.time() * 1000)
    conn.execute(
        "INSERT INTO action_logs (id, agent_id, tool_name, arguments_json, result_json, risk_level, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        (lid, agent_id, tool_name, json.dumps(arguments), json.dumps(result), risk_level, status, now),
    )
    conn.execute("UPDATE agents SET runs_count = runs_count + 1, last_run_at = ? WHERE id = ?", (now, agent_id))
    conn.commit()
    return lid
