#!/usr/bin/env python3
"""Disposable HTTPS contract fixture for an isolated Android emulator.

Uses only synthetic data. This checks the launcher's real TLS/pairing/UI path
and stable create acknowledgements; it is not the production Track server.
Requires externally generated --cert, --key and --token-file. Never logs tokens,
Authorization headers, request bodies or private keys. Bind is loopback-only;
reach https://localhost:8443 with `adb reverse tcp:8443 tcp:8443`.
"""
import argparse
import datetime as dt
import hmac
import http.server
import json
import ssl
import socket
import threading
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--cert", type=Path, required=True)
parser.add_argument("--key", type=Path, required=True)
parser.add_argument("--token-file", type=Path, required=True)
parser.add_argument("--state", type=Path, required=True)
parser.add_argument("--port", type=int, default=8443)
parser.add_argument("--drop-create-ack-once", action="store_true",
                    help="Persist the first task-create batch, then close its socket before replying.")
args = parser.parse_args()
token = args.token_file.read_text().strip()
if len(token) < 24:
    parser.error("Fixture token must be at least 24 characters; generate it in the private task directory.")
lock = threading.Lock()
today = dt.date.today().isoformat()
state = {"tasks": [
    {"id": 1, "title": "Review the launch checklist", "priority": "High", "status": "To do", "due": today},
    {"id": 2, "title": "Read one chapter", "priority": "Medium", "status": "To do", "due": today},
], "seen": {}, "requests": {"pull": 0, "push": 0}}
if args.state.exists():
    state = json.loads(args.state.read_text())
state.setdefault("nextTaskId", max([0] + [t["id"] for t in state["tasks"]]) + 1)

def save():
    args.state.write_text(json.dumps(state, indent=2))
    args.state.chmod(0o600)

class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def reply(self, status, body):
        encoded = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(encoded)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(encoded)

    def authorized(self):
        return hmac.compare_digest(self.headers.get("Authorization", ""), "Bearer " + token)

    def do_GET(self):
        if not self.authorized():
            return self.reply(401, {"error": "Unauthorized"})
        if self.path not in ("/api/v1/pull", "/api/v1/ping"):
            return self.reply(404, {"error": "Not found"})
        with lock:
            state["requests"]["pull"] += 1
            state.setdefault("events", []).append("authenticated pull")
            save()
            self.reply(200, {"ok": True, "serverTime": dt.datetime.now(dt.timezone.utc).isoformat(),
                            "today": dt.date.today().isoformat(), "name": "Test", "focusToday": {"minutes": 0},
                            "data": {"tasks": state["tasks"], "chapters": [], "exams": [],
                                     "lectures": [], "habits": [], "habitLogs": []}})

    def do_POST(self):
        if not self.authorized():
            return self.reply(401, {"error": "Unauthorized"})
        if self.path != "/api/v1/push":
            return self.reply(404, {"error": "Not found"})
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 1024 * 1024:
                return self.reply(413, {"error": "Payload too large"})
            operations = json.loads(self.rfile.read(length))["ops"]
            if not isinstance(operations, list) or len(operations) > 200:
                raise ValueError()
        except (ValueError, KeyError, TypeError):
            return self.reply(400, {"error": "Invalid operations"})
        results = []
        with lock:
            state["requests"]["push"] += 1
            state.setdefault("events", []).append("authenticated push")
            for op in operations:
                op_id = str(op.get("opId", ""))
                if op_id in state["seen"]:
                    results.append(state["seen"][op_id])
                    continue
                result = {"opId": op_id, "ok": False, "error": "Unsupported fixture operation"}
                if op.get("entity") == "tasks":
                    kind = op.get("op")
                    if kind == "create":
                        row = dict(op.get("values", {}))
                        row["id"] = state["nextTaskId"]
                        state["nextTaskId"] += 1
                        row.setdefault("status", "To do")
                        row.setdefault("priority", "Medium")
                        state["tasks"].append(row)
                        result = {"opId": op_id, "ok": True, "id": row["id"]}
                    elif kind == "set":
                        for row in state["tasks"]:
                            if row["id"] == op.get("id") and op.get("field") in ("title", "status", "priority", "due"):
                                row[op["field"]] = op.get("value")
                                result = {"opId": op_id, "ok": True}
                    elif kind == "delete":
                        state["tasks"] = [t for t in state["tasks"] if t["id"] != op.get("id")]
                        result = {"opId": op_id, "ok": True}
                state["seen"][op_id] = result
                results.append(result)
            save()
            if args.drop_create_ack_once and not state.get("droppedCreateAck") and any(
                op.get("entity") == "tasks" and op.get("op") == "create" for op in operations
            ):
                state["droppedCreateAck"] = True
                state.setdefault("events", []).append("dropped create acknowledgement")
                save()
                self.close_connection = True
                try:
                    self.connection.shutdown(socket.SHUT_RDWR)
                except OSError:
                    pass
                self.connection.close()
                return
            self.reply(200, {"results": results})

server = http.server.ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
context.minimum_version = ssl.TLSVersion.TLSv1_2
context.load_cert_chain(args.cert, args.key)
server.socket = context.wrap_socket(server.socket, server_side=True)
print(f"Synthetic HTTPS fixture listening on loopback port {args.port}; credentials are not logged.", flush=True)
server.serve_forever()
