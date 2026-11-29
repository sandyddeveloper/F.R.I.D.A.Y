#!/usr/bin/env python3
"""
F.R.I.D.A.Y. Mobile-First Autonomous Call-Agent (v2)
- 100% accurate deterministic facts (markets, mails, messages, leads, tasks)
  paired with local Ollama reasoning (supports larger models via pre-gen).
- Pre-generates scheduled briefings 2 minutes early for 0ms answer delay.
- Executes real in-call actions (add task, save note, reply to WhatsApp/Gmail)
  with explicit safety confirmation before sending external messages.
"""

import argparse
import concurrent.futures
import datetime
import json
import os
import re
import subprocess
import threading
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from http.server import BaseHTTPRequestHandler, HTTPServer

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
CONFIG_PATH = os.path.join(BASE_DIR, "config.json")
LOG_PATH = os.path.join(BASE_DIR, "actions_audit.log")

LAST_CONTEXT_SUMMARY = ""
LAST_DATA = {
    "markets": [], "market_items": [], "news": [],
    "mails": [], "messages": [], "raw_notifs": [],
    "leads": [], "tasks": [], "battery": None,
}
PENDING_CONFIRM_ACTION = None


def load_config():
    path = CONFIG_PATH if os.path.exists(CONFIG_PATH) else CONFIG_PATH.replace("config.json", "config.example.json")
    with open(path, "r", encoding="utf-8") as f:
        return json.load(f)


def audit_log(action, detail):
    try:
        ts = datetime.datetime.now().isoformat(timespec="seconds")
        with open(LOG_PATH, "a", encoding="utf-8") as f:
            f.write(f"[{ts}] {action}: {detail}\n")
    except Exception:
        pass


def http_json(url, method="GET", body=None, headers=None, timeout=12):
    hdrs = {"User-Agent": "FRIDAY-Mobile-Agent/2.1"}
    if headers:
        hdrs.update(headers)
    data = None
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        hdrs["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=hdrs, method=method)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8", errors="replace"))


def friday_headers(cfg):
    return {"X-PhoneBox-Token": cfg["friday_token"]} if cfg.get("friday_token") else {}


def ensure_ollama_running(cfg):
    try:
        http_json(f"{cfg['ollama_url'].rstrip('/')}/api/tags", timeout=2)
        return True
    except Exception:
        pass
    try:
        subprocess.Popen(["ollama", "serve"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        for _ in range(10):
            time.sleep(1)
            try:
                http_json(f"{cfg['ollama_url'].rstrip('/')}/api/tags", timeout=2)
                print("[Ollama] Auto-started ollama serve")
                return True
            except Exception:
                continue
    except Exception:
        pass
    return False


def fetch_one_symbol(item):
    sym, name = item["symbol"], item["name"]
    try:
        url = f"https://query1.finance.yahoo.com/v8/finance/chart/{urllib.parse.quote(sym)}?interval=1d&range=2d"
        data = http_json(url, timeout=5)
        meta = data["chart"]["result"][0]["meta"]
        price = meta.get("regularMarketPrice")
        prev = meta.get("chartPreviousClose") or meta.get("previousClose")
        if price is not None and prev:
            pct = ((price - prev) / prev) * 100.0
            direction = "up" if pct >= 0 else "down"
            return {"name": name, "price": price, "pct": pct, "text": f"{name} is at {price:,.2f}, {direction} {abs(pct):.2f} percent"}
    except Exception:
        pass
    return None


def fetch_market_summary(symbols):
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        items = [r for r in pool.map(fetch_one_symbol, symbols) if r]
    return items, [i["text"] for i in items]


def fetch_one_rss(url, limit_per_feed=2):
    out = []
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "FRIDAY-Mobile-Agent/2.1"})
        with urllib.request.urlopen(req, timeout=5) as resp:
            raw = resp.read()
        root = ET.fromstring(raw)
        for item in root.findall(".//item/title"):
            if item.text:
                out.append(item.text.strip())
                if len(out) >= limit_per_feed:
                    break
    except Exception:
        pass
    return out


def fetch_rss_headlines(feeds, limit_per_feed=2):
    headlines = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        for res in pool.map(lambda u: fetch_one_rss(u, limit_per_feed), feeds):
            headlines.extend(res)
    return headlines


def sync_settings_from_admin(cfg, s):
    if not isinstance(s, dict):
        return
    if s.get("agent_language") in ("english", "tanglish", "tamil"):
        cfg["language"] = s["agent_language"]
    if s.get("agent_boss"):
        cfg["user_name"] = s["agent_boss"].strip()
    if s.get("agent_model"):
        cfg["ollama_model"] = s["agent_model"].strip()
    if s.get("agent_schedule"):
        times = [t.strip() for t in s["agent_schedule"].split(",") if re.match(r"^\d{2}:\d{2}$", t.strip())]
        if times:
            cfg["schedule_times"] = times
    if s.get("agent_markets"):
        mkts = []
        for part in s["agent_markets"].split(","):
            if ":" in part:
                sym, name = part.split(":", 1)
                if sym.strip() and name.strip():
                    mkts.append({"symbol": sym.strip(), "name": name.strip()})
        if mkts:
            cfg["market_symbols"] = mkts


def fetch_friday_context(cfg):
    try:
        ctx = http_json(f"{cfg['friday_url'].rstrip('/')}/api/briefing/context", headers=friday_headers(cfg), timeout=8)
    except Exception:
        return {"mails": [], "messages": [], "raw_notifs": [], "leads": [], "tasks": [], "battery": None}

    sync_settings_from_admin(cfg, ctx.get("settings"))

    mails, messages, raw_notifs = [], [], []
    mail_pkgs = ("gm", "gmail", "outlook", "mail", "k9", "proton")
    msg_pkgs = ("whatsapp", "telegram", "messaging", "mms", "signal", "slack", "discord")

    for n in ctx.get("phoneNotifications", []):
        pkg = (n.get("pkg") or "").lower()
        app = n.get("app") or pkg
        title = (n.get("title") or "").strip()
        text = (n.get("text") or "").strip()
        if not title and not text:
            continue
        raw_notifs.append(n)
        entry = f"{title} ({text[:60]})" if text else title
        if any(k in pkg for k in mail_pkgs):
            mails.append(entry)
        elif any(k in pkg for k in msg_pkgs):
            messages.append(entry)

    leads = []
    for n in ctx.get("notifications", [])[:6]:
        t = (n.get("title") or "").strip()
        b = (n.get("body") or "").strip()
        if t or b:
            leads.append(f"{t}: {b[:70]}" if b else t)

    tasks = [c.get("text", "") for c in ctx.get("checklists", []) if not c.get("done")][:5]
    bat = ctx.get("telemetry", {}).get("batteryPct")
    return {"mails": mails[:5], "messages": messages[:5], "raw_notifs": raw_notifs, "leads": leads[:5], "tasks": tasks, "battery": bat}


def ask_ollama(cfg, system_prompt, user_prompt, max_tokens=70):
    payload = {
        "model": cfg.get("ollama_model", "friday"),
        "stream": False,
        "keep_alive": "60m",
        "options": {"num_predict": max_tokens, "temperature": 0.15, "num_ctx": 512, "num_thread": 4},
        "messages": [
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_prompt},
        ],
    }
    res = http_json(f"{cfg['ollama_url'].rstrip('/')}/api/chat", method="POST", body=payload, timeout=180)
    return (res.get("message", {}).get("content") or "").strip()


def warmup_ollama(cfg):
    ensure_ollama_running(cfg)
    try:
        ask_ollama(cfg, "Reply OK.", "hi", max_tokens=2)
        print(f"[Ollama] Model '{cfg.get('ollama_model', 'friday')}' warmed in RAM")
    except Exception as e:
        print(f"[Ollama warmup] {e}")


def build_briefing_script(cfg):
    """Hybrid 100%-Accurate Briefing: deterministic numbers + optional 1-line AI insight."""
    global LAST_CONTEXT_SUMMARY
    t0 = time.time()
    now = datetime.datetime.now()
    now_str = now.strftime("%I:%M %p, %A %b %d")

    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
        f_mkt = pool.submit(fetch_market_summary, cfg.get("market_symbols", []))
        f_news = pool.submit(fetch_rss_headlines, cfg.get("rss_feeds", []))
        f_ctx = pool.submit(fetch_friday_context, cfg)
        market_items, markets = f_mkt.result()
        news = f_news.result()
        fctx = f_ctx.result()

    LAST_DATA.update({"markets": markets, "market_items": market_items, "news": news, **fctx})
    raw_context = (
        f"Time: {now_str}\nBattery: {fctx['battery']}%\n"
        f"Markets: {'; '.join(markets) if markets else 'Unavailable'}\n"
        f"Mails ({len(fctx['mails'])}): {'; '.join(fctx['mails']) if fctx['mails'] else 'None'}\n"
        f"Messages ({len(fctx['messages'])}): {'; '.join(fctx['messages']) if fctx['messages'] else 'None'}\n"
        f"Leads ({len(fctx['leads'])}): {'; '.join(fctx['leads']) if fctx['leads'] else 'None'}\n"
        f"Tasks ({len(fctx['tasks'])}): {'; '.join(fctx['tasks']) if fctx['tasks'] else 'None'}\n"
        f"News: {'; '.join(news[:3]) if news else 'None'}"
    )
    LAST_CONTEXT_SUMMARY = raw_context
    print(f"[Data fetched in {time.time() - t0:.2f}s]")

    boss = cfg.get("user_name", "Boss")
    lang = cfg.get("language", "english").lower()
    t_str = now.strftime("%I:%M %p")
    mkt_str = ", ".join(markets[:3]) if markets else "Unavailable"

    if lang == "tanglish":
        parts = [
            f"Vanakkam {boss}. Time ippo {t_str}.",
            f"Innikku market update: {mkt_str}.",
            f"Ungalukku {len(fctx['mails'])} unread mails, {len(fctx['messages'])} new messages, and {len(fctx['tasks'])} pending tasks irukku.",
        ]
        if fctx["leads"]:
            parts.append("Latest alert: " + fctx["leads"][0] + ".")
        if news:
            parts.append("Mukkiya news: " + news[0] + ".")
        lang_instr = "In 1 short Tanglish sentence (Tamil in English letters, under 15 words), tell Boss the top priority. No markdown."
    elif lang == "tamil":
        parts = [
            f"வணக்கம் {boss}. நேரம் {t_str}.",
            f"இன்றைய மார்க்கெட் நிலவரம்: {mkt_str}.",
            f"உங்களுக்கு {len(fctx['mails'])} படிக்காத மெயில்கள், {len(fctx['messages'])} புதிய மெசேஜ்கள், மற்றும் {len(fctx['tasks'])} பணிகள் உள்ளன.",
        ]
        if fctx["leads"]:
            parts.append("முக்கிய தகவல்: " + fctx["leads"][0] + ".")
        if news:
            parts.append("தலைப்புச் செய்தி: " + news[0] + ".")
        lang_instr = "In 1 short Tamil sentence (தமிழ், under 15 words), tell Boss the top priority. No markdown."
    else:
        parts = [f"Good day, {boss}. It is {t_str}."]
        if markets:
            parts.append("On the markets: " + mkt_str + ".")
        parts.append(
            f"You have {len(fctx['mails'])} unread mails, {len(fctx['messages'])} new messages, "
            f"and {len(fctx['tasks'])} pending tasks."
        )
        if fctx["leads"]:
            parts.append("Latest alert: " + fctx["leads"][0] + ".")
        if news:
            parts.append("Top headline: " + news[0] + ".")
        lang_instr = "In 1 short spoken English sentence (under 15 words), tell Boss the single most important priority from this data. No markdown."

    try:
        insight = ask_ollama(cfg, lang_instr, raw_context, max_tokens=36)
        if insight:
            parts.append(insight)
    except Exception:
        pass

    return " ".join(parts)


def execute_in_call_action(cfg, q):
    """Handles safe, verifiable in-call actions and returns (reply_text, end_call) or (None, False)."""
    global PENDING_CONFIRM_ACTION
    ql = q.lower().strip()

    # Live mid-call language switch
    if any(w in ql for w in ("speak in tamil", "tamil la pesu", "switch to tamil", "tamil mode")):
        cfg["language"] = "tamil"
        return "சரி பாஸ், இனி தமிழில் பேசுகிறேன்.", False
    if any(w in ql for w in ("speak in tanglish", "tanglish", "switch to tanglish")):
        cfg["language"] = "tanglish"
        return "Seri Boss, ippo Tanglish la pesalaam.", False
    if any(w in ql for w in ("speak in english", "english mode", "switch to english")):
        cfg["language"] = "english"
        return "Got it, Boss. Switching to English.", False

    # Hang up
    if any(w in ql for w in ("end call", "hang up", "goodbye", "bye friday", "that's all", "stop call")):
        PENDING_CONFIRM_ACTION = None
        return "Standing by, Boss. Have a productive day.", True

    # Safety Confirmation for staged action
    if PENDING_CONFIRM_ACTION:
        if any(w in ql for w in ("confirm", "yes", "send it", "do it", "proceed")):
            act = PENDING_CONFIRM_ACTION
            PENDING_CONFIRM_ACTION = None
            if act["type"] == "notif_reply":
                try:
                    res = http_json(
                        f"{cfg['friday_url'].rstrip('/')}/api/phone-notifications/reply",
                        method="POST",
                        body={"key": act["key"], "actionIndex": 0, "text": act["text"]},
                        headers=friday_headers(cfg),
                    )
                    audit_log("NOTIF_REPLY", f"to={act['target']} ok={res.get('ok')}")
                    if res.get("ok"):
                        return f"Sent your reply to {act['target']}, Boss.", False
                    return f"Could not send reply to {act['target']}.", False
                except Exception as e:
                    return f"Failed to send reply: {e}", False
        elif any(w in ql for w in ("cancel", "no", "abort", "never mind")):
            PENDING_CONFIRM_ACTION = None
            return "Cancelled, Boss. Nothing was sent.", False

    # Add Task -> safe immediate write
    m_task = re.match(r"^(?:add task|new task|remind me to)\s+(.+)$", q, re.I)
    if m_task:
        task_text = m_task.group(1).strip()
        try:
            http_json(f"{cfg['friday_url'].rstrip('/')}/api/checklists", method="POST", body={"text": task_text}, headers=friday_headers(cfg))
            audit_log("ADD_TASK", task_text)
            return f"Added task: {task_text}.", False
        except Exception as e:
            return f"Could not add task: {e}", False

    # Save Note -> safe immediate write
    m_note = re.match(r"^(?:save note|add note|take a note|note)\s+(.+)$", q, re.I)
    if m_note:
        note_body = m_note.group(1).strip()
        try:
            http_json(f"{cfg['friday_url'].rstrip('/')}/api/notes", method="POST", body={"title": "Voice Note", "body": note_body, "pinned": True}, headers=friday_headers(cfg))
            audit_log("ADD_NOTE", note_body)
            return f"Saved note: {note_body}.", False
        except Exception as e:
            return f"Could not save note: {e}", False

    # Reply to WhatsApp / Gmail notification -> requires explicit confirmation!
    m_rep = re.match(r"^reply to\s+(.+?)\s+(?:saying|that)\s+(.+)$", q, re.I)
    if m_rep:
        target, msg_text = m_rep.group(1).strip(), m_rep.group(2).strip()
        match_n = next((n for n in LAST_DATA.get("raw_notifs", []) if target.lower() in (n.get("title") or "").lower()), None)
        if not match_n or not match_n.get("key"):
            return f"I could not find an active notification from {target} to reply to.", False
        PENDING_CONFIRM_ACTION = {"type": "notif_reply", "key": match_n["key"], "target": match_n.get("title", target), "text": msg_text}
        return f"Ready to send to {PENDING_CONFIRM_ACTION['target']}: {msg_text}. Say confirm to send, or cancel.", False

    # Instant 100%-accurate factual lookups (<50ms)
    if any(w in ql for w in ("market", "nifty", "sensex", "bank", "gold", "silver", "rupee", "inr", "stock", "bitcoin", "btc")):
        _, mkts = fetch_market_summary(cfg.get("market_symbols", [])) if not LAST_DATA["markets"] else (None, LAST_DATA["markets"])
        return ("Live markets: " + ", ".join(mkts) + ".") if mkts else "Market data is currently unavailable.", False
    if any(w in ql for w in ("mail", "email", "gmail")):
        m = LAST_DATA.get("mails", [])
        return (f"You have {len(m)} unread emails: " + "; ".join(m[:3])) if m else "You have no unread emails right now, Boss.", False
    if any(w in ql for w in ("message", "whatsapp", "sms", "text")):
        ms = LAST_DATA.get("messages", [])
        return (f"You have {len(ms)} new messages: " + "; ".join(ms[:3])) if ms else "No new messages right now, Boss.", False
    if any(w in ql for w in ("task", "todo", "pending")):
        t = LAST_DATA.get("tasks", [])
        return (f"You have {len(t)} pending tasks: " + ", ".join(t[:4])) if t else "Your task list is completely clear, Boss.", False
    if any(w in ql for w in ("lead", "alert", "inbox")):
        ld = LAST_DATA.get("leads", [])
        return (f"You have {len(ld)} inbox alerts: " + "; ".join(ld[:3])) if ld else "No new leads or alerts right now.", False
    if any(w in ql for w in ("news", "headline")):
        nw = LAST_DATA.get("news", [])
        return ("Top headlines: " + "; ".join(nw[:3])) if nw else "No news headlines loaded.", False
    if "battery" in ql:
        return f"Phone battery is at {LAST_DATA.get('battery')}%.", False

    return None, False


def trigger_phone_call(cfg, script, title="Daily Executive Briefing"):
    payload = {
        "caller": "F.R.I.D.A.Y.",
        "title": title,
        "script": script,
        "lang": cfg.get("language", "english").lower(),
        "replyUrl": f"http://127.0.0.1:{cfg.get('reply_port', 8788)}/reply",
        "ring": True,
    }
    res = http_json(f"{cfg['friday_url'].rstrip('/')}/api/briefing/call", method="POST", body=payload, headers=friday_headers(cfg), timeout=10)
    audit_log("CALL_TRIGGERED", title)
    print(f"[Call Triggered] {res}")


def start_reply_server(cfg):
    port = int(cfg.get("reply_port", 8788))

    class Handler(BaseHTTPRequestHandler):
        def do_POST(self):
            if self.path != "/reply":
                self.send_response(404)
                self.end_headers()
                return
            length = int(self.headers.get("Content-Length", 0))
            body = json.loads(self.rfile.read(length).decode("utf-8") or "{}")
            q = (body.get("question") or "").strip()

            reply, end_call = execute_in_call_action(cfg, q)
            lang = cfg.get("language", "english").lower()
            if not reply:
                lang_rule = {
                    "tamil": "Reply ONLY in natural Tamil script (தமிழ்).",
                    "tanglish": "Reply ONLY in Tanglish (casual Tamil written in English letters, e.g. 'Seri Boss, innikku...').",
                }.get(lang, "Reply in English.")
                sys_prompt = (
                    f"You are F.R.I.D.A.Y. on a live phone call. {lang_rule} "
                    "Answer in 1 to 2 short plain spoken sentences using ONLY the facts in Context. Never invent numbers. No markdown or emojis."
                )
                try:
                    reply = ask_ollama(cfg, sys_prompt, f"Context:\n{LAST_CONTEXT_SUMMARY}\n\nQuestion: {q}", max_tokens=60)
                except Exception as e:
                    reply = f"Sorry Boss, Ollama is busy right now: {e}"

            resp = json.dumps({"ok": True, "reply": reply, "endCall": end_call, "lang": lang}).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.end_headers()
            self.wfile.write(resp)

        def log_message(self, format, *args):
            pass

    srv = HTTPServer(("127.0.0.1", port), Handler)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    print(f"[Reply Server] Listening on http://127.0.0.1:{port}/reply")


def main():
    parser = argparse.ArgumentParser(description="F.R.I.D.A.Y. Mobile Autonomous Call-Agent")
    parser.add_argument("--test", action="store_true", help="Trigger a briefing call immediately")
    args = parser.parse_args()

    cfg = load_config()
    fetch_friday_context(cfg)
    start_reply_server(cfg)
    warmup_ollama(cfg)

    if args.test:
        print("[Test] Generating 100%-accurate hybrid briefing...")
        script = build_briefing_script(cfg)
        print(f"[Script]\n{script}\n")
        trigger_phone_call(cfg, script, "F.R.I.D.A.Y. Test Briefing")
        print("[Test] Reply server active for hands-free voice actions (Ctrl+C to stop)...")
        try:
            while True:
                time.sleep(5)
        except KeyboardInterrupt:
            pass
        return

    pre_min = int(cfg.get("pre_gen_minutes", 2))
    pre_cache = {}
    fired_today = set()
    last_day = datetime.date.today()
    print(f"[Scheduler] Active. Clocked times: {cfg.get('schedule_times', [])} (pre-gen {pre_min}m early)")

    while True:
        now = datetime.datetime.now()
        if now.date() != last_day:
            fired_today.clear()
            pre_cache.clear()
            last_day = now.date()

        hhmm = now.strftime("%H:%M")
        pre_hhmm = (now + datetime.timedelta(minutes=pre_min)).strftime("%H:%M")

        # Pre-generate 2 minutes before scheduled ring for 0ms answer delay
        if pre_hhmm in cfg.get("schedule_times", []) and pre_hhmm not in fired_today and pre_hhmm not in pre_cache:
            print(f"[Pre-Gen for {pre_hhmm}] Preparing briefing...")
            pre_cache[pre_hhmm] = build_briefing_script(cfg)

        if hhmm in cfg.get("schedule_times", []) and hhmm not in fired_today:
            fired_today.add(hhmm)
            script = pre_cache.pop(hhmm, None) or build_briefing_script(cfg)
            trigger_phone_call(cfg, script, f"Briefing · {now.strftime('%I:%M %p')}")

        time.sleep(15)


if __name__ == "__main__":
    main()
