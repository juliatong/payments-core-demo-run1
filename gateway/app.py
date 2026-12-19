"""API gateway: matches a channel endpoint in routes.yaml and forwards the
request to its backend. Backend base URLs come from the environment:
core:TRFCHK -> BACKEND_CORE_TRFCHK, svc:statements -> BACKEND_SVC_STATEMENTS.
"""
import os
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import yaml

ROUTES_FILE = os.environ.get("ROUTES_FILE", "/app/routes.yaml")
PASS_HEADERS = ("Content-Type", "X-Cell")


def load_routes():
    with open(ROUTES_FILE) as f:
        return yaml.safe_load(f)["routes"]


def match(routes, path):
    """Return (route, remainder) for the first route matching path."""
    for route in routes:
        pattern = route["path"]
        if pattern.endswith("/*"):
            prefix = pattern[:-2]
            if path.startswith(prefix + "/"):
                return route, path[len(prefix):]
        elif path == pattern:
            return route, ""
    return None, None


def backend_url(backend):
    env = "BACKEND_" + backend.replace(":", "_").replace("-", "_").upper()
    return os.environ.get(env)


class Gateway(BaseHTTPRequestHandler):
    routes = load_routes()

    def _forward(self):
        if self.path == "/health":
            return self._reply(200, b"ok\n", {"Content-Type": "text/plain"})
        route, remainder = match(self.routes, self.path)
        if route is None:
            return self._reply(404, b"no route\n", {"Content-Type": "text/plain"})
        base = backend_url(route["backend"])
        if not base:
            msg = f"backend {route['backend']} is not available here\n".encode()
            return self._reply(502, msg, {"Content-Type": "text/plain"})

        length = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(length) if length else None
        req = urllib.request.Request(base + remainder, data=body, method=self.command)
        for name in PASS_HEADERS:
            if self.headers.get(name):
                req.add_header(name, self.headers[name])
        req.add_header("X-Channel", route["channel"])
        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                status, data, headers = resp.status, resp.read(), resp.headers
        except urllib.error.HTTPError as err:
            status, data, headers = err.code, err.read(), err.headers
        out = {k: headers[k] for k in ("Content-Type", "X-Served-By") if headers.get(k)}
        self._reply(status, data, out)

    def _reply(self, status, data, headers):
        self.send_response(status)
        for k, v in headers.items():
            self.send_header(k, v)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    do_GET = do_POST = _forward

    def log_message(self, fmt, *args):
        print(f"gateway cell={self.headers.get('X-Cell', '-')} {fmt % args}", flush=True)


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", int(os.environ.get("PORT", 8080))), Gateway).serve_forever()
