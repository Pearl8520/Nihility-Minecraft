"""A stand-in for Nihility's API. Writes the events it gets to a file and sends one Discord message."""
import json
import sys
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


class Handler(BaseHTTPRequestHandler):
    messages = [{"author": "Tester", "text": "hello"}]

    def do_GET(self):
        if "wait=0" not in self.path:
            time.sleep(1)
        messages, Handler.messages = Handler.messages, []
        self.reply({"messages": messages})

    def do_POST(self):
        body = self.rfile.read(int(self.headers["Content-Length"])).decode()
        with open(sys.argv[1], "a") as file:
            file.write(body + "\n")
        self.reply({})

    def reply(self, data):
        body = json.dumps(data).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        try:
            self.wfile.write(body)
        except ConnectionError:
            pass  # The server stopped while it was waiting for messages.

    def log_message(self, *args):
        pass


ThreadingHTTPServer(("127.0.0.1", 18080), Handler).serve_forever()
