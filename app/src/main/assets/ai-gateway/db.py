import sqlite3
import time
from pathlib import Path

DB_PATH = Path(__file__).resolve().parent / "friday_ai.db"


def get_conn() -> sqlite3.Connection:
    conn = sqlite3.connect(str(DB_PATH), check_same_thread=False)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA journal_mode=WAL;")
    return conn


def init_db() -> None:
    with get_conn() as conn:
        conn.executescript(
            """
            CREATE TABLE IF NOT EXISTS config (
                k TEXT PRIMARY KEY,
                v TEXT NOT NULL
            );

            CREATE TABLE IF NOT EXISTS api_keys (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                key_value TEXT NOT NULL UNIQUE,
                key_masked TEXT NOT NULL,
                is_active INTEGER NOT NULL DEFAULT 1,
                total_requests INTEGER NOT NULL DEFAULT 0,
                prompt_tokens INTEGER NOT NULL DEFAULT 0,
                completion_tokens INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                last_used_at INTEGER NOT NULL DEFAULT 0
            );

            CREATE TABLE IF NOT EXISTS request_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                key_id TEXT NOT NULL,
                model TEXT NOT NULL,
                prompt_tokens INTEGER NOT NULL DEFAULT 0,
                completion_tokens INTEGER NOT NULL DEFAULT 0,
                latency_ms REAL NOT NULL DEFAULT 0,
                ttft_ms REAL NOT NULL DEFAULT 0,
                tok_per_sec REAL NOT NULL DEFAULT 0,
                success INTEGER NOT NULL DEFAULT 1,
                ts INTEGER NOT NULL
            );

            CREATE TABLE IF NOT EXISTS benchmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                model TEXT NOT NULL,
                accuracy_pct REAL NOT NULL,
                avg_latency_ms REAL NOT NULL,
                avg_tok_per_sec REAL NOT NULL,
                ttft_ms REAL NOT NULL,
                passed_cases INTEGER NOT NULL,
                total_cases INTEGER NOT NULL,
                ts INTEGER NOT NULL
            );
            """
        )
        defaults = {
            "ollama_url": "http://127.0.0.1:11434",
            "active_model": "qwen2.5:1.5b",
            "temperature": "0.2",
            "speed_profile": "turbo",
            "num_ctx": "512",
            "num_thread": "4",
            "num_batch": "512",
            "num_predict": "96",
        }
        for k, v in defaults.items():
            conn.execute("INSERT OR IGNORE INTO config (k, v) VALUES (?, ?)", (k, v))
        from memory_db import init_friday_tables
        init_friday_tables(conn)
        conn.commit()


def get_config(key: str, default: str = "") -> str:
    with get_conn() as conn:
        row = conn.execute("SELECT v FROM config WHERE k = ?", (key,)).fetchone()
        return row["v"] if row else default


def set_config(key: str, value: str) -> None:
    with get_conn() as conn:
        conn.execute(
            "INSERT INTO config (k, v) VALUES (?, ?) ON CONFLICT(k) DO UPDATE SET v = excluded.v",
            (key, value),
        )
        conn.commit()


def log_request(
    key_id: str,
    model: str,
    prompt_tokens: int,
    completion_tokens: int,
    latency_ms: float,
    ttft_ms: float,
    tok_per_sec: float,
    success: bool,
) -> None:
    now = int(time.time() * 1000)
    with get_conn() as conn:
        conn.execute(
            """
            INSERT INTO request_logs
            (key_id, model, prompt_tokens, completion_tokens, latency_ms, ttft_ms, tok_per_sec, success, ts)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (key_id, model, prompt_tokens, completion_tokens, latency_ms, ttft_ms, tok_per_sec, 1 if success else 0, now),
        )
        conn.execute(
            """
            UPDATE api_keys
            SET total_requests = total_requests + 1,
                prompt_tokens = prompt_tokens + ?,
                completion_tokens = completion_tokens + ?,
                last_used_at = ?
            WHERE id = ?
            """,
            (prompt_tokens, completion_tokens, now, key_id),
        )
        conn.execute(
            "DELETE FROM request_logs WHERE id NOT IN (SELECT id FROM request_logs ORDER BY id DESC LIMIT 500)"
        )
        conn.commit()
