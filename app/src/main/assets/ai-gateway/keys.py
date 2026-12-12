import secrets
import time
from typing import Optional
from db import get_conn

KEY_PREFIX = "F.I.R.D.A.Y-"


def generate_key_value() -> str:
    return f"{KEY_PREFIX}{secrets.token_hex(20)}"


def mask_key(raw: str) -> str:
    if len(raw) <= len(KEY_PREFIX) + 8:
        return raw
    return f"{raw[:len(KEY_PREFIX) + 4]}••••{raw[-4:]}"


def create_key(name: str) -> dict:
    clean_name = (name or "App Key").strip()[:64]
    key_id = f"k_{int(time.time() * 1000)}_{secrets.token_hex(3)}"
    raw = generate_key_value()
    masked = mask_key(raw)
    now = int(time.time() * 1000)
    with get_conn() as conn:
        conn.execute(
            """
            INSERT INTO api_keys (id, name, key_value, key_masked, is_active, created_at)
            VALUES (?, ?, ?, ?, 1, ?)
            """,
            (key_id, clean_name, raw, masked, now),
        )
        conn.commit()
    return {
        "id": key_id,
        "name": clean_name,
        "key": raw,
        "key_masked": masked,
        "is_active": True,
        "total_requests": 0,
        "prompt_tokens": 0,
        "completion_tokens": 0,
        "created_at": now,
        "last_used_at": 0,
    }


def list_keys() -> list[dict]:
    with get_conn() as conn:
        rows = conn.execute(
            """
            SELECT id, name, key_value, key_masked, is_active, total_requests,
                   prompt_tokens, completion_tokens, created_at, last_used_at
            FROM api_keys ORDER BY created_at DESC
            """
        ).fetchall()
    return [
        {
            "id": r["id"],
            "name": r["name"],
            "key": r["key_value"],
            "key_masked": r["key_masked"],
            "is_active": bool(r["is_active"]),
            "total_requests": r["total_requests"],
            "prompt_tokens": r["prompt_tokens"],
            "completion_tokens": r["completion_tokens"],
            "total_tokens": r["prompt_tokens"] + r["completion_tokens"],
            "created_at": r["created_at"],
            "last_used_at": r["last_used_at"],
        }
        for r in rows
    ]


def verify_key(bearer_token: str) -> Optional[dict]:
    token = (bearer_token or "").strip()
    if not token.startswith(KEY_PREFIX):
        return None
    with get_conn() as conn:
        row = conn.execute(
            "SELECT id, name, is_active FROM api_keys WHERE key_value = ?", (token,)
        ).fetchone()
    if not row or not bool(row["is_active"]):
        return None
    return {"id": row["id"], "name": row["name"]}


def set_key_active(key_id: str, active: bool) -> bool:
    with get_conn() as conn:
        cur = conn.execute(
            "UPDATE api_keys SET is_active = ? WHERE id = ?", (1 if active else 0, key_id)
        )
        conn.commit()
        return cur.rowcount > 0


def delete_key(key_id: str) -> bool:
    with get_conn() as conn:
        cur = conn.execute("DELETE FROM api_keys WHERE id = ?", (key_id,))
        conn.commit()
        return cur.rowcount > 0
