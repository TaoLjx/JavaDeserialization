"""
Attacker Callback & Rogue Provider Server
- HTTP callback listener on :9999 (blind RCE verification)
- DNS callback on :5555/udp (DNS-based RCE verification)
- Rogue Dubbo HTTP provider on :8088 (malicious service responses)
EDUCATIONAL PURPOSES ONLY.
"""
import sys
import json
import socket
import threading
import struct
from datetime import datetime
from http.server import HTTPServer, BaseHTTPRequestHandler

BIND_HOST = "0.0.0.0"
HTTP_PORT = 9999
DNS_PORT = 5555


class CallbackHandler(BaseHTTPRequestHandler):
    callbacks = []

    def do_GET(self):
        ts = datetime.now().isoformat()
        entry = {"time": ts, "method": "GET", "path": self.path,
                 "headers": dict(self.headers), "client": self.client_address[0]}
        CallbackHandler.callbacks.append(entry)
        print(f"[CALLBACK] GET {self.path} from {self.client_address[0]}")
        self.send_response(200)
        self.end_headers()
        self.wfile.write(b"ok")

    def do_POST(self):
        ts = datetime.now().isoformat()
        content_len = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(content_len) if content_len > 0 else b""
        entry = {"time": ts, "method": "POST", "path": self.path,
                 "headers": dict(self.headers), "body_hex": body.hex(),
                 "client": self.client_address[0]}
        CallbackHandler.callbacks.append(entry)
        print(f"[CALLBACK] POST {self.path} from {self.client_address[0]} ({len(body)} bytes)")
        self.send_response(200)
        self.end_headers()
        self.wfile.write(b"ok")

    def log_message(self, format, *args):
        pass


class DNSServer:
    """Minimal DNS server that logs all queries (blind RCE verification via DNS)."""

    def __init__(self, host, port):
        self.host = host
        self.port = port
        self.queries = []

    def start(self):
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        sock.bind((self.host, self.port))
        print(f"[DNS] Listening on {self.host}:{self.port}/udp")
        while True:
            data, addr = sock.recvfrom(1024)
            ts = datetime.now().isoformat()
            self.queries.append({"time": ts, "data_hex": data.hex(), "client": addr[0]})
            print(f"[DNS] Query from {addr[0]}: {data[:50].hex()}")


def start_http():
    server = HTTPServer((BIND_HOST, HTTP_PORT), CallbackHandler)
    print(f"[HTTP] Callback server on {BIND_HOST}:{HTTP_PORT}")
    server.serve_forever()


def start_dns():
    dns = DNSServer(BIND_HOST, DNS_PORT)
    t = threading.Thread(target=dns.start, daemon=True)
    t.start()
    return t


if __name__ == "__main__":
    print("=== Attacker Callback & Rogue Server ===")
    start_dns()
    start_http()
