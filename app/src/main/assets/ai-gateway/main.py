import asyncio
import json
import httpx
from fastapi import FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from benchmark import run_benchmark
from db import get_config, get_conn, init_db, set_config
from keys import create_key, delete_key, list_keys, set_key_active
from proxy import FRIDAY_SYSTEM_PROMPT, router as proxy_router
from v1_routes import router as v1_router

app = FastAPI(title="F.I.R.D.A.Y AI Gateway", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://127.0.0.1:8765", "http://localhost:8765"],
    allow_methods=["*"],
    allow_headers=["*"],
)
app.include_router(proxy_router)
app.include_router(v1_router)

SPEED_PROFILES = {
    "turbo": {"num_ctx": "512", "num_thread": "4", "num_batch": "512", "num_predict": "96"},
    "balanced": {"num_ctx": "1024", "num_thread": "4", "num_batch": "256", "num_predict": "192"},
    "quality": {"num_ctx": "2048", "num_thread": "4", "num_batch": "256", "num_predict": "384"},
}

FAST_TURBO_MODELS = ("qwen2.5:0.5b", "llama3.2:1b", "qwen2.5:1.5b")

pull_state = {"active": False, "model": "", "status": "idle", "percent": 0.0, "completed_mb": 0.0, "total_mb": 0.0, "error": ""}
_pull_task = None


async def _warmup_active_model():
    await asyncio.sleep(2.0)
    ollama_url = get_config("ollama_url", "http://127.0.0.1:11434").rstrip("/")
    model = get_config("active_model", "qwen2.5:1.5b")
    try:
        async with httpx.AsyncClient(timeout=120.0) as client:
            tags = await client.get(f"{ollama_url}/api/tags")
            if tags.status_code == 200:
                installed = [m["name"] for m in tags.json().get("models", [])]
                if any(m == model or m.startswith(f"{model}:") for m in installed):
                    await client.post(
                        f"{ollama_url}/api/chat",
                        json={
                            "model": model,
                            "messages": [
                                {"role": "system", "content": FRIDAY_SYSTEM_PROMPT},
                                {"role": "user", "content": "hi"},
                            ],
                            "stream": False,
                            "keep_alive": -1,
                            "options": {
                                "num_predict": 1,
                                "num_ctx": int(get_config("num_ctx", "512")),
                                "num_thread": int(get_config("num_thread", "4")),
                                "num_batch": int(get_config("num_batch", "512")),
                            },
                        },
                    )
    except Exception:
        pass


@app.on_event("startup")
async def on_startup():
    init_db()
    if not list_keys():
        create_key("Default F.I.R.D.A.Y Key")
    asyncio.create_task(_warmup_active_model())


@app.get("/health")
async def health():
    ollama_url = get_config("ollama_url", "http://127.0.0.1:11434").rstrip("/")
    ollama_ok = False
    models = []
    try:
        async with httpx.AsyncClient(timeout=2.5) as client:
            r = await client.get(f"{ollama_url}/api/tags")
            if r.status_code == 200:
                ollama_ok = True
                models = [m["name"] for m in r.json().get("models", [])]
    except Exception:
        pass
    return {
        "ok": True,
        "service": "F.R.I.D.A.Y AI",
        "creator": "Santhosh Raj",
        "ollama_online": ollama_ok,
        "active_model": get_config("active_model", "qwen2.5:1.5b"),
        "models": models,
    }


@app.get("/api/keys")
def api_list_keys():
    keys = list_keys()
    active_count = sum(1 for k in keys if k["is_active"])
    return {"ok": True, "active_count": active_count, "total_count": len(keys), "keys": keys}


@app.post("/api/keys")
async def api_create_key(request: Request):
    body = await request.json()
    created = create_key(body.get("name", "App Key"))
    return {"ok": True, "key": created}


@app.patch("/api/keys/{key_id}")
async def api_toggle_key(key_id: str, request: Request):
    body = await request.json()
    ok = set_key_active(key_id, bool(body.get("is_active", True)))
    if not ok:
        raise HTTPException(status_code=404, detail="Key not found")
    return {"ok": True}


@app.delete("/api/keys/{key_id}")
def api_delete_key(key_id: str):
    return {"ok": delete_key(key_id)}


@app.post("/api/config")
async def api_update_config(request: Request):
    body = await request.json()
    if "active_model" in body:
        set_config("active_model", str(body["active_model"]).strip())
    if "ollama_url" in body:
        set_config("ollama_url", str(body["ollama_url"]).strip())
    if "speed_profile" in body:
        prof = str(body["speed_profile"]).strip().lower()
        if prof in SPEED_PROFILES:
            set_config("speed_profile", prof)
            for k, v in SPEED_PROFILES[prof].items():
                set_config(k, v)
            if prof == "turbo" and "active_model" not in body and ":7b" in get_config("active_model", ""):
                try:
                    ollama_url = get_config("ollama_url", "http://127.0.0.1:11434").rstrip("/")
                    async with httpx.AsyncClient(timeout=2.0) as client:
                        tags = await client.get(f"{ollama_url}/api/tags")
                        if tags.status_code == 200:
                            installed = [m["name"] for m in tags.json().get("models", [])]
                            for fast in FAST_TURBO_MODELS:
                                if fast in installed:
                                    set_config("active_model", fast)
                                    break
                except Exception:
                    pass
    return {
        "ok": True,
        "active_model": get_config("active_model"),
        "speed_profile": get_config("speed_profile", "balanced"),
    }


async def _pull_worker(model: str):
    ollama_url = get_config("ollama_url", "http://127.0.0.1:11434").rstrip("/")
    pull_state.update({"active": True, "model": model, "status": "starting", "percent": 0.0, "completed_mb": 0.0, "total_mb": 0.0, "error": ""})
    try:
        async with httpx.AsyncClient(timeout=None) as client:
            async with client.stream("POST", f"{ollama_url}/api/pull", json={"name": model, "stream": True}) as resp:
                if resp.status_code != 200:
                    err = await resp.aread()
                    pull_state.update({"active": False, "status": "error", "error": err.decode(errors="ignore")[:180]})
                    return
                async for line in resp.aiter_lines():
                    if not line.strip():
                        continue
                    try:
                        evt = json.loads(line)
                    except Exception:
                        continue
                    if "error" in evt:
                        pull_state.update({"active": False, "status": "error", "error": str(evt["error"])[:180]})
                        return
                    st = str(evt.get("status", "pulling"))
                    comp = float(evt.get("completed", 0) or 0)
                    tot = float(evt.get("total", 0) or 0)
                    pct = round((comp / tot) * 100.0, 1) if tot > 0 else pull_state["percent"]
                    pull_state.update({
                        "status": st,
                        "percent": pct,
                        "completed_mb": round(comp / (1024 * 1024), 1),
                        "total_mb": round(tot / (1024 * 1024), 1),
                    })
        set_config("active_model", model)
        pull_state.update({"active": False, "status": "done", "percent": 100.0})
    except Exception as exc:
        pull_state.update({"active": False, "status": "error", "error": str(exc)[:180]})


@app.post("/api/models/pull")
async def api_pull_model(request: Request):
    global _pull_task
    body = await request.json()
    model = str(body.get("model", "")).strip()
    if not model:
        raise HTTPException(status_code=400, detail="model required")
    set_config("active_model", model)
    if _pull_task and not _pull_task.done() and pull_state.get("model") == model:
        return {"ok": True, "started": True, "pull_state": pull_state}
    _pull_task = asyncio.create_task(_pull_worker(model))
    return {"ok": True, "started": True, "active_model": model}


@app.post("/api/benchmark/run")
async def api_run_benchmark(request: Request):
    body = {}
    try:
        body = await request.json()
    except Exception:
        pass
    res = await run_benchmark(str(body.get("model", "")))
    return {"ok": True, "benchmark": res}


@app.get("/api/metrics")
async def api_metrics():
    h = await health()
    keys = list_keys()
    active_keys = sum(1 for k in keys if k["is_active"])
    with get_conn() as conn:
        agg = conn.execute(
            """
            SELECT COUNT(*) AS total_req,
                   COALESCE(SUM(prompt_tokens), 0) AS p_tok,
                   COALESCE(SUM(completion_tokens), 0) AS c_tok,
                   COALESCE(AVG(latency_ms), 0) AS avg_ms,
                   COALESCE(AVG(ttft_ms), 0) AS avg_ttft,
                   COALESCE(AVG(tok_per_sec), 0) AS avg_tps,
                   COALESCE(SUM(CASE WHEN success = 1 THEN 1 ELSE 0 END), 0) AS ok_req
            FROM request_logs
            """
        ).fetchone()
        bench = conn.execute(
            "SELECT * FROM benchmarks ORDER BY id DESC LIMIT 1"
        ).fetchone()
        recent_toks = conn.execute(
            "SELECT (prompt_tokens + completion_tokens) AS toks, latency_ms FROM request_logs ORDER BY id DESC LIMIT 30"
        ).fetchall()

    total_req = agg["total_req"] or 0
    success_rate = round((agg["ok_req"] / total_req) * 100.0, 1) if total_req > 0 else 100.0
    accuracy = bench["accuracy_pct"] if bench else success_rate
    avg_ms = round(bench["avg_latency_ms"], 1) if (bench and total_req == 0) else round(agg["avg_ms"], 1)
    avg_tps = round(bench["avg_tok_per_sec"], 2) if (bench and total_req == 0) else round(agg["avg_tps"], 2)

    return {
        "ok": True,
        "ollama_online": h["ollama_online"],
        "active_model": h["active_model"],
        "models": h["models"],
        "active_keys": active_keys,
        "total_keys": len(keys),
        "total_requests": total_req,
        "prompt_tokens": agg["p_tok"],
        "completion_tokens": agg["c_tok"],
        "total_tokens": agg["p_tok"] + agg["c_tok"],
        "avg_response_ms": avg_ms,
        "avg_ttft_ms": round(agg["avg_ttft"] or 0, 1),
        "avg_tok_per_sec": avg_tps,
        "speed_profile": get_config("speed_profile", "balanced"),
        "accuracy_pct": accuracy,
        "last_benchmark": dict(bench) if bench else None,
        "token_history": [r["toks"] for r in reversed(recent_toks)],
        "pull_state": pull_state,
    }
