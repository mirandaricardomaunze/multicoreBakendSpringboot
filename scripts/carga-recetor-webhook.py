"""Receptor HTTPS de webhooks para o teste de carga (docs/CARGA_POSTGRES_SPEC.md, CG-14).

Faz de servidor do cliente da loja: aceita cada POST, espera um pouco como um servidor real e responde
200. Conta os pedidos em /tmp/recebidos, que o load-test.yml lê no fim para conferir com a base.

    python carga-recetor-webhook.py cert.pem key.pem 443 50    # certificado, chave, porta, atraso ms
"""
import ssl
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

CERT, KEY = sys.argv[1], sys.argv[2]
PORT = int(sys.argv[3]) if len(sys.argv) > 3 else 443
DELAY_SECONDS = (int(sys.argv[4]) if len(sys.argv) > 4 else 50) / 1000
COUNTER_FILE = "/tmp/recebidos"

lock = threading.Lock()
received = 0


class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        global received
        self.rfile.read(int(self.headers.get("Content-Length") or 0))
        time.sleep(DELAY_SECONDS)
        with lock:
            received += 1
            with open(COUNTER_FILE, "w", encoding="utf-8") as counter:
                counter.write(str(received))
        self.send_response(200)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def log_message(self, *args):
        pass  # um registo por pedido enchia o log com milhares de linhas


with open(COUNTER_FILE, "w", encoding="utf-8") as counter:
    counter.write("0")
server = ThreadingHTTPServer(("0.0.0.0", PORT), Handler)
context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
context.load_cert_chain(CERT, KEY)
server.socket = context.wrap_socket(server.socket, server_side=True)
print(f"Receptor de webhooks em https://0.0.0.0:{PORT}, {DELAY_SECONDS * 1000:.0f} ms por pedido", flush=True)
server.serve_forever()
