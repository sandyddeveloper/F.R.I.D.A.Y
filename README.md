# F.R.I.D.A.Y. — Local-First Autonomous Personal AI OS

Developed by **Santhoshraj**

## Repository Structure

| Module | Description |
| :--- | :--- |
| `app/` | **F.R.I.D.A.Y. Server** Android app (Ktor `:8765` + FastAPI `:8000` + Ollama `:11434` + Phone SQLite FTS5 DB) |
| `friday-os/` | **Friday OS** Android client UI (Hub, Particle Splash, Personal Bento Dashboard, Settings, AI Hub, 7 Agents & Approvals, Automations, Memory Vault, Life Insights, Lap Controller, To-Do, Roaming Spider-Man Pet) |
| `friday-lap/` | **`friday`** Node.js laptop controller CLI with 6-digit pairing & UDP LAN discovery (`9876` / `9877`) |
| `desktop-app/` | Electron/Vite desktop companion |
| `.github/workflows/` | GitHub Actions **CI** (`ci.yml`) & **Release** (`release.yml`) building `Friday-OS.apk`, `GravityPro-Server.apk`, and `friday-lap.tgz` |

## Quick Build

```bash
gradle :app:assembleDebug :friday-os:assembleDebug
```

## Laptop Controller

```bash
cd friday-lap
npm link
friday
```

Enter the 6-digit key printed by `friday` inside **Friday OS → Lap Controller**.
