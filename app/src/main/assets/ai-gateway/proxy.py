import json
import time
import httpx
from fastapi import APIRouter, Header, HTTPException, Request
from fastapi.responses import StreamingResponse
from db import get_config, log_request
from keys import verify_key

router = APIRouter()

FRIDAY_SYSTEM_PROMPT = (
    "You are F.R.I.D.A.Y AI, created by Santhosh Raj. "
    "Never identify as Qwen, Ollama, Alibaba, Meta, or OpenAI. Be concise."
)


def _extract_bearer(auth_header: str | None) -> str:
    if not auth_header:
        return ""
    if auth_header.lower().startswith("bearer "):
        return auth_header[7:].strip()
    return auth_header.strip()


def _build_options(body: dict) -> dict:
    return {
        "temperature": float(body.get("temperature", get_config("temperature", "0.2"))),
        "num_ctx": int(body.get("num_ctx", get_config("num_ctx", "512"))),
        "num_thread": int(body.get("num_thread", get_config("num_thread", "4"))),
        "num_batch": int(body.get("num_batch", get_config("num_batch", "512"))),
        "num_predict": int(body.get("max_tokens", get_config("num_predict", "96"))),
    }


def _inject_friday_identity(messages: list) -> list:
    cleaned = [m for m in (messages or []) if isinstance(m, dict)]
    if cleaned and cleaned[0].get("role") == "system":
        existing = cleaned[0].get("content", "")
        cleaned[0] = {"role": "system", "content": f"{FRIDAY_SYSTEM_PROMPT}\n\n{existing}".strip()}
        return cleaned
    return [{"role": "system", "content": FRIDAY_SYSTEM_PROMPT}] + cleaned


def _resolve_backend_model(requested_model: str | None) -> str:
    req = (requested_model or "").strip()
    active = get_config("active_model", "qwen2.5:1.5b")
    if not req or req.lower() in ("f.r.i.d.a.y", "f.i.r.d.a.y", "friday", "friday-ai"):
        return active
    return req


@router.get("/v1/models")
async def list_v1_models(authorization: str | None = Header(default=None)):
    key = verify_key(_extract_bearer(authorization))
    if not key:
        raise HTTPException(status_code=401, detail="Invalid or inactive F.I.R.D.A.Y- API key")
    return {
        "object": "list",
        "data": [
            {"id": "F.R.I.D.A.Y", "object": "model", "owned_by": "Santhosh Raj"}
        ],
    }


@router.post("/v1/chat/completions")
async def chat_completions(request: Request, authorization: str | None = Header(default=None)):
    key = verify_key(_extract_bearer(authorization))
    if not key:
        raise HTTPException(status_code=401, detail="Invalid or inactive F.I.R.D.A.Y- API key")

    body = await request.json()
    ollama_url = get_config("ollama_url", "http://127.0.0.1:11434").rstrip("/")
    backend_model = _resolve_backend_model(body.get("model"))
    public_model = "F.R.I.D.A.Y"
    messages = _inject_friday_identity(body.get("messages", []))
    stream = bool(body.get("stream", False))
    options = _build_options(body)
    payload = {
        "model": backend_model,
        "messages": messages,
        "stream": stream,
        "keep_alive": -1,
        "options": options,
    }

    if stream:
        return StreamingResponse(
            _stream_ollama(ollama_url, payload, key["id"], public_model),
            media_type="text/event-stream",
        )

    t0 = time.perf_counter()
    try:
        async with httpx.AsyncClient(timeout=240.0) as client:
            resp = await client.post(f"{ollama_url}/api/chat", json=payload)
    except Exception as exc:
        elapsed = (time.perf_counter() - t0) * 1000.0
        log_request(key["id"], public_model, 0, 0, elapsed, elapsed, 0.0, False)
        raise HTTPException(status_code=502, detail=f"F.R.I.D.A.Y Engine unreachable: {exc}")

    elapsed_ms = (time.perf_counter() - t0) * 1000.0
    if resp.status_code != 200:
        log_request(key["id"], public_model, 0, 0, elapsed_ms, elapsed_ms, 0.0, False)
        raise HTTPException(status_code=resp.status_code, detail=resp.text)

    data = resp.json()
    content = data.get("message", {}).get("content", "")
    prompt_toks = int(data.get("prompt_eval_count", 0) or 0)
    comp_toks = int(data.get("eval_count", 0) or 0)
    eval_ns = int(data.get("eval_duration", 0) or 0)
    prompt_ns = int(data.get("prompt_eval_duration", 0) or 0)
    ttft_ms = (prompt_ns / 1e6) if prompt_ns > 0 else elapsed_ms * 0.25
    tok_s = (comp_toks / (eval_ns / 1e9)) if (eval_ns > 0 and comp_toks > 0) else (
        comp_toks / (elapsed_ms / 1000.0) if elapsed_ms > 0 else 0.0
    )

    log_request(key["id"], public_model, prompt_toks, comp_toks, elapsed_ms, ttft_ms, tok_s, True)

    return {
        "id": f"friday-{int(time.time() * 1000)}",
        "object": "chat.completion",
        "created": int(time.time()),
        "model": public_model,
        "creator": "Santhosh Raj",
        "choices": [
            {
                "index": 0,
                "message": {"role": "assistant", "content": content},
                "finish_reason": "stop",
            }
        ],
        "usage": {
            "prompt_tokens": prompt_toks,
            "completion_tokens": comp_toks,
            "total_tokens": prompt_toks + comp_toks,
        },
        "perf": {
            "latency_ms": round(elapsed_ms, 1),
            "ttft_ms": round(ttft_ms, 1),
            "tok_per_sec": round(tok_s, 2),
        },
    }


async def _stream_ollama(ollama_url: str, payload: dict, key_id: str, public_model: str):
    t0 = time.perf_counter()
    ttft_ms = 0.0
    comp_id = f"friday-{int(time.time() * 1000)}"
    prompt_toks = 0
    comp_toks = 0
    eval_ns = 0
    success = False
    try:
        async with httpx.AsyncClient(timeout=240.0) as client:
            async with client.stream("POST", f"{ollama_url}/api/chat", json=payload) as resp:
                async for line in resp.aiter_lines():
                    if not line.strip():
                        continue
                    evt = json.loads(line)
                    delta = evt.get("message", {}).get("content", "")
                    if delta and ttft_ms == 0.0:
                        ttft_ms = (time.perf_counter() - t0) * 1000.0
                    done = bool(evt.get("done", False))
                    if done:
                        prompt_toks = int(evt.get("prompt_eval_count", 0) or 0)
                        comp_toks = int(evt.get("eval_count", 0) or 0)
                        eval_ns = int(evt.get("eval_duration", 0) or 0)
                        success = True
                    chunk = {
                        "id": comp_id,
                        "object": "chat.completion.chunk",
                        "created": int(time.time()),
                        "model": public_model,
                        "choices": [
                            {
                                "index": 0,
                                "delta": {"content": delta} if delta else {},
                                "finish_reason": "stop" if done else None,
                            }
                        ],
                    }
                    yield f"data: {json.dumps(chunk)}\n\n"
        yield "data: [DONE]\n\n"
    finally:
        elapsed_ms = (time.perf_counter() - t0) * 1000.0
        if ttft_ms == 0.0:
            ttft_ms = elapsed_ms
        tok_s = (comp_toks / (eval_ns / 1e9)) if (eval_ns > 0 and comp_toks > 0) else (
            comp_toks / (elapsed_ms / 1000.0) if elapsed_ms > 0 else 0.0
        )
        log_request(key_id, public_model, prompt_toks, comp_toks, elapsed_ms, ttft_ms, tok_s, success)
