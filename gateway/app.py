"""API gateway: matches a channel endpoint in routes.yaml and forwards the
request to its backend. Backend base URLs come from the environment:
core:TRFCHK -> BACKEND_CORE_TRFCHK, svc:statements -> BACKEND_SVC_STATEMENTS.

A slice:<name> backend is resolved per request from the cell in X-Cell and the
cells file (CELLS_FILE), which is read on every request so a cell can be moved
between legacy and service without a deployment.
"""
import os
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import yaml

ROUTES_FILE = os.environ.get("ROUTES_FILE", "/app/routes.yaml")
CELLS_FILE = os.environ.get("CELLS_FILE", "/config/cells.yaml")
PASS_HEADERS = ("Content-Type", "X-Cell")


def load_routes():
    with open(ROUTES_FILE) as f:
        config = yaml.safe_load(f)
    return config["routes"], config.get("slices", {})


def slice_target(name, cell):
    """'service' if the cell is set to the new service for this slice, else 'legacy'.

    Anything unexpected (no cell, unknown cell, unreadable file, unknown value)
    falls back to legacy, which is what every cell ran before the slice existed.
    """
    try:
        with open(CELLS_FILE) as f:
            cells = yaml.safe_load(f)["cells"]
        target = cells[cell]["slices"][name]
    except (OSError, yaml.YAMLError, KeyError, TypeError) as err:
        print(f"gateway: slice {name} cell={cell}: {err.__class__.__name__}, using legacy", flush=True)
        return "legacy"
    if target not in ("legacy", "service"):
        print(f"gateway: slice {name} cell={cell}: unknown setting {target!r}, using legacy", flush=True)
        return "legacy"
    return target


def resolve(slices, backend, cell):
    if not backend.startswith("slice:"):
        return backend
    name = backend[len("slice:"):]
    return slices[name][slice_target(name, cell)]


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
    routes, slices = load_routes()

    def _forward(self):
        if self.path == "/health":
            return self._reply(200, b"ok\n", {"Content-Type": "text/plain"})
        route, remainder = match(self.routes, self.path)
        if route is None:
            return self._reply(404, b"no route\n", {"Content-Type": "text/plain"})
        backend = resolve(self.slices, route["backend"], self.headers.get("X-Cell"))
        base = backend_url(backend)
        if not base:
            msg = f"backend {backend} is not available here\n".encode()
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
