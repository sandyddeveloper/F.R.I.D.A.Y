import json
import re
import time
import httpx
from db import get_config, get_conn

BENCH_CASES = [
    {
        "name": "math_arithmetic",
        "prompt": "Compute (17 * 24) + 59. Reply with ONLY the integer.",
        "check": lambda out: "467" in out.strip(),
    },
    {
        "name": "json_schema",
        "prompt": 'Return ONLY valid JSON with keys "status" and "code" where status is "ok" and code is 200.',
        "check": lambda out: _valid_json_case(out),
    },
    {
        "name": "python_code",
        "prompt": "Write a Python function named add_nums(a, b) that returns a + b. Reply with code only.",
        "check": lambda out: "def add_nums" in out and "return" in out,
    },
    {
        "name": "logic_reason",
        "prompt": "If all servers need power and GravityPro is a server, does GravityPro need power? Reply YES or NO only.",
        "check": lambda out: "yes" in out.lower(),
    },
]


def _valid_json_case(raw: str) -> bool:
    m = re.search(r"\{.*\}", raw, re.DOTALL)
    if not m:
        return False
    try:
        obj = json.loads(m.group(0))
        return obj.get("status") == "ok" and int(obj.get("code", 0)) == 200
    except Exception:
        return False


async def run_benchmark(model_override: str = "") -> dict:
    ollama_url = get_config("ollama_url", "http://127.0.0.1:11434").rstrip("/")
    model = model_override.strip() or get_config("active_model", "qwen2.5:7b")

    passed = 0
    latencies: list[float] = []
    tps_list: list[float] = []
    results: list[dict] = []

    async with httpx.AsyncClient(timeout=120.0) as client:
        for case in BENCH_CASES:
            t0 = time.perf_counter()
            ok = False
            tok_s = 0.0
            out_text = ""
            try:
                resp = await client.post(
                    f"{ollama_url}/api/chat",
                    json={
                        "model": model,
                        "messages": [{"role": "user", "content": case["prompt"]}],
                        "stream": False,
                        "options": {"temperature": 0.0},
                    },
                )
                elapsed_ms = (time.perf_counter() - t0) * 1000.0
                if resp.status_code == 200:
                    data = resp.json()
                    out_text = data.get("message", {}).get("content", "")
                    eval_count = int(data.get("eval_count", 0) or 0)
                    eval_dur_ns = int(data.get("eval_duration", 0) or 0)
                    if eval_dur_ns > 0 and eval_count > 0:
                        tok_s = eval_count / (eval_dur_ns / 1e9)
                    elif elapsed_ms > 0 and eval_count > 0:
                        tok_s = eval_count / (elapsed_ms / 1000.0)
                    ok = bool(case["check"](out_text))
                else:
                    out_text = f"HTTP {resp.status_code}"
            except Exception as exc:
                elapsed_ms = (time.perf_counter() - t0) * 1000.0
                out_text = str(exc)

            if ok:
                passed += 1
            latencies.append(elapsed_ms)
            tps_list.append(tok_s)
            results.append(
                {
                    "name": case["name"],
                    "passed": ok,
                    "latency_ms": round(elapsed_ms, 1),
                    "tok_per_sec": round(tok_s, 2),
                }
            )

    total = len(BENCH_CASES)
    accuracy_pct = round((passed / total) * 100.0, 1) if total else 0.0
    avg_latency = round(sum(latencies) / len(latencies), 1) if latencies else 0.0
    avg_tps = round(sum(tps_list) / len(tps_list), 2) if tps_list else 0.0
    ttft_ms = round(avg_latency * 0.25, 1)
    now = int(time.time() * 1000)

    with get_conn() as conn:
        conn.execute(
            """
            INSERT INTO benchmarks
            (model, accuracy_pct, avg_latency_ms, avg_tok_per_sec, ttft_ms, passed_cases, total_cases, ts)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (model, accuracy_pct, avg_latency, avg_tps, ttft_ms, passed, total, now),
        )
        conn.commit()

    return {
        "model": model,
        "accuracy_pct": accuracy_pct,
        "avg_latency_ms": avg_latency,
        "avg_tok_per_sec": avg_tps,
        "ttft_ms": ttft_ms,
        "passed_cases": passed,
        "total_cases": total,
        "ts": now,
        "cases": results,
    }
