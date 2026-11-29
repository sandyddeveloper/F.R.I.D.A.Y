#!/usr/bin/env bash
set -e

echo "=== F.R.I.D.A.Y. Mobile Ollama Call-Agent Setup (Termux) ==="
pkg update -y && pkg upgrade -y
pkg install -y python ollama termux-api

if [ ! -f config.json ]; then
  cp config.example.json config.json
  echo "Created config.json from config.example.json"
fi

echo "Starting Ollama server in background..."
pgrep -x ollama >/dev/null || (ollama serve >/dev/null 2>&1 &)
sleep 3

MODEL=$(python3 -c "import json; print(json.load(open('config.json')).get('ollama_model', 'qwen2.5:1.5b'))")
echo "Pulling mobile-friendly model: $MODEL ..."
ollama pull "$MODEL"

echo ""
echo "Setup complete!"
echo "1. (Optional) Edit config.json to set schedule_times, market_symbols, and rss_feeds."
echo "2. Test an incoming F.R.I.D.A.Y. briefing call right now:"
echo "   python3 friday_call_agent.py --test"
echo "3. Run the 24/7 clocked call-agent daemon:"
echo "   termux-wake-lock && python3 friday_call_agent.py"
