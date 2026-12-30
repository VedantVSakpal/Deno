# DENO Windows Companion (Windows 10 / 11)

This companion connects your Windows PC to the **DENO Android app** over an authenticated WebSocket.

## Setup
```powershell
cd desktop
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
python deno_companion.py
```

On launch, the console prints your pairing token. Enter your laptop's LAN IP, port (`8765`), and token in **DENO Android → Control → Pair Laptop**.

## Build standalone executable (`DENO-Windows.exe`)
```powershell
pyinstaller --onefile --name DENO-Windows deno_companion.py
```
The compiled executable will be placed in `desktop/dist/DENO-Windows.exe`.

## Security
- No arbitrary shell commands are executed.
- All commands require a matching bearer token and a non-replayed nonce within a 2-minute window.
- Power actions (`shutdown`, `restart`, `sleep`) require explicit confirmation from the mobile app.
- For remote access outside local Wi-Fi, place this endpoint behind a TLS-terminated reverse proxy (`wss://`) or private VPN such as Tailscale.
