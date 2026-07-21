#!/usr/bin/env python3
import hmac
import json
import os
import subprocess
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


TOKEN = os.environ["TIMEDTAP_NOTIFY_TOKEN"]
TARGET = os.environ["TIMEDTAP_WEIXIN_TARGET"]
OPENCLAW = "/root/.nvm/versions/node/v22.23.1/bin/openclaw"
OPENCLAW_PATH = "/root/.nvm/versions/node/v22.23.1/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        if self.path != "/notify":
            self.respond(404, {"ok": False})
            return
        supplied = self.headers.get("Authorization", "")
        if not hmac.compare_digest(supplied, f"Bearer {TOKEN}"):
            self.respond(401, {"ok": False})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if length < 1 or length > 4096:
                raise ValueError("invalid length")
            payload = json.loads(self.rfile.read(length))
            event = payload.get("event")
            messages = {
                "playback_success": "定时点击助手执行完成",
                "clock_in_success": "上班打卡成功",
                "clock_out_success": "下班打卡成功",
                "notification_test": "定时点击助手通知测试成功",
            }
            if event not in messages:
                raise ValueError("invalid event")
            occurred_at = str(payload.get("occurredAt", "")).strip()[:40]
        except (ValueError, json.JSONDecodeError):
            self.respond(400, {"ok": False})
            return

        message = messages[event]
        if occurred_at:
            message += f"\n时间：{occurred_at}"
        env = os.environ.copy()
        env.update({"HOME": "/root", "PATH": OPENCLAW_PATH})
        try:
            result = subprocess.run(
                [OPENCLAW, "message", "send", "--channel", "openclaw-weixin",
                 "--target", TARGET, "--message", message, "--json"],
                env=env, capture_output=True, text=True, timeout=30, check=False)
        except (OSError, subprocess.TimeoutExpired):
            self.respond(502, {"ok": False})
            return
        if result.returncode != 0:
            self.respond(502, {"ok": False})
            return
        self.respond(200, {"ok": True})

    def respond(self, status, body):
        data = json.dumps(body, separators=(",", ":")).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, format_string, *args):
        print(f"{self.client_address[0]} {format_string % args}", flush=True)


if __name__ == "__main__":
    ThreadingHTTPServer(("127.0.0.1", 18790), Handler).serve_forever()
