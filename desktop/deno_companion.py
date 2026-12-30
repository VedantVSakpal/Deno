#!/usr/bin/env python3
"""
DENO Windows 10/11 Companion Server
----------------------------------
Runs locally on your Windows laptop and exposes an authenticated,
strictly allowlisted WebSocket endpoint for the DENO Android app.

Security invariants:
- No unrestricted shell or arbitrary command execution.
- Every incoming command must pass bearer token auth + nonce replay guard.
- Destructive power commands (shutdown, restart, sleep) require `confirmed: true`.
- Generates a fresh pairing token if DENO_TOKEN is not set in the environment.
"""

import asyncio
import json
import os
import platform
import secrets
import subprocess
import time
import urllib.parse
import webbrowser
from collections import deque

import psutil
from aiohttp import web

try:
    import pyautogui
except ImportError:
    pyautogui = None

PORT = int(os.getenv("DENO_PORT", "8765"))
TOKEN = os.getenv("DENO_TOKEN") or secrets.token_urlsafe(24)
SEEN_NONCES = deque(maxlen=500)


ALLOWLISTED_APPS = {
    "open_chrome": ["chrome.exe", r"C:\Program Files\Google\Chrome\Application\chrome.exe"],
    "open_vscode": ["code.cmd", "code"],
    "open_word": ["winword.exe"],
    "open_excel": ["excel.exe"],
    "open_powerpoint": ["powerpnt.exe"],
    "open_explorer": ["explorer.exe"],
}


def get_telemetry() -> dict:
    battery = psutil.sensors_battery()
    disk = psutil.disk_usage(os.path.abspath(os.sep))
    return {
        "type": "telemetry",
        "cpu": int(round(psutil.cpu_percent(interval=0.1))),
        "ram": int(round(psutil.virtual_memory().percent)),
        "disk": int(round(disk.percent)),
        "battery": int(round(battery.percent)) if battery else None,
        "host": platform.node(),
    }


def launch_allowlisted(action: str) -> tuple[bool, str]:
    candidates = ALLOWLISTED_APPS.get(action, [])
    for target in candidates:
        try:
            subprocess.Popen([target], shell=False)
            return True, f"Launched {action.replace('open_', '').title()}."
        except OSError:
            continue
    return False, f"Could not find executable for {action}."


def handle_action(action: str, argument: str, confirmed: bool) -> tuple[bool, str]:
    if action == "system_stats":
        return True, "Telemetry updated."

    if action in ALLOWLISTED_APPS:
        return launch_allowlisted(action)

    if action == "search_web_browser":
        q = urllib.parse.quote_plus(argument.strip() or "DENO AI")
        webbrowser.open(f"https://www.google.com/search?q={q}")
        return True, f"Opened browser search for '{argument}'."

    if action == "volume_up" and pyautogui:
        pyautogui.press("volumeup", presses=3)
        return True, "Laptop volume raised."

    if action == "volume_down" and pyautogui:
        pyautogui.press("volumedown", presses=3)
        return True, "Laptop volume lowered."

    if action == "media_toggle" and pyautogui:
        pyautogui.press("playpause")
        return True, "Toggled laptop media playback."

    if action == "lock" and platform.system() == "Windows":
        subprocess.run(["rundll32.exe", "user32.dll,LockWorkStation"], check=False, shell=False)
        return True, "Laptop locked."

    if action in ("sleep", "restart", "shutdown"):
        if not confirmed:
            return False, f"Confirmation required before {action}."
        if platform.system() != "Windows":
            return False, f"{action} is only supported on Windows."
        if action == "shutdown":
            subprocess.run(["shutdown", "/s", "/t", "5"], check=False, shell=False)
            return True, "Windows shutdown scheduled in 5 seconds."
        if action == "restart":
            subprocess.run(["shutdown", "/r", "/t", "5"], check=False, shell=False)
            return True, "Windows restart scheduled in 5 seconds."
        if action == "sleep":
            subprocess.run(["rundll32.exe", "powrprof.dll,SetSuspendState", "0,1,0"], check=False, shell=False)
            return True, "Laptop entering sleep mode."

    if action == "screenshot":
        try:
            from PIL import ImageGrab
            out = os.path.join(os.path.expanduser("~"), "Pictures", f"deno_shot_{int(time.time())}.png")
            os.makedirs(os.path.dirname(out), exist_ok=True)
            ImageGrab.grab().save(out)
            return True, f"Screenshot saved to {out}."
        except Exception as exc:
            return False, f"Screenshot failed: {exc}"

    return False, f"Action '{action}' is not allowlisted or missing optional dependency."


def check_auth(request: web.Request, payload: dict) -> bool:
    header = request.headers.get("Authorization", "")
    supplied = header.removeprefix("Bearer ").strip() if header.startswith("Bearer ") else payload.get("token", "")
    return bool(supplied) and secrets.compare_digest(supplied, TOKEN)


async def ws_handler(request: web.Request) -> web.WebSocketResponse:
    ws = web.WebSocketResponse(heartbeat=20)
    await ws.prepare(request)

    async for msg in ws:
        if msg.type != web.WSMsgType.TEXT:
            continue
        try:
            data = json.loads(msg.data)
        except json.JSONDecodeError:
            await ws.send_json({"type": "error", "message": "Invalid JSON payload."})
            continue

        if not check_auth(request, data):
            await ws.send_json({"type": "error", "message": "Unauthorized pairing token."})
            await ws.close(code=4001, message=b"Unauthorized")
            break

        nonce = str(data.get("nonce", ""))
        ts = int(data.get("timestamp", 0))
        if not nonce or nonce in SEEN_NONCES or abs(time.time() * 1000 - ts) > 120_000:
            await ws.send_json({"type": "error", "message": "Replay or expired timestamp rejected."})
            continue
        SEEN_NONCES.append(nonce)

        if data.get("type") == "command":
            action = str(data.get("action", "")).strip()
            argument = str(data.get("argument", "")).strip()[:500]
            confirmed = bool(data.get("confirmed", False))
            ok, message = handle_action(action, argument, confirmed)
            await ws.send_json({"type": "result", "ok": ok, "message": message})
            await ws.send_json(get_telemetry())

    return ws


async def health_handler(_request: web.Request) -> web.Response:
    return web.json_response({"status": "ok", "service": "DENO-Windows", "host": platform.node()})


def main() -> None:
    app = web.Application()
    app.router.add_get("/health", health_handler)
    app.router.add_get("/ws", ws_handler)
    print("=" * 56)
    print("DENO Windows Companion")
    print(f"Host       : {platform.node()}")
    print(f"WebSocket  : ws://<YOUR_LAN_IP>:{PORT}/ws")
    print(f"Pair Token : {TOKEN}")
    print("=" * 56)
    print("Keep this token private. Enter it in DENO Android -> Control Center -> Pair Laptop.")
    web.run_app(app, host="0.0.0.0", port=PORT)


if __name__ == "__main__":
    main()
