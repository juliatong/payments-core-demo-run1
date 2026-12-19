"""Online access to core batch programs, like a transaction monitor.
POST /trfchk with TRFREQ records in the body; the reply holds the TRFRSP records.
"""
import os
import subprocess
import tempfile
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


class Core(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path == "/health":
            return self._reply(200, b"ok\n")
        self._reply(404, b"not found\n")

    def do_POST(self):
        if self.path != "/trfchk":
            return self._reply(404, b"not found\n")
        body = self.rfile.read(int(self.headers.get("Content-Length", 0)))
        with tempfile.TemporaryDirectory() as tmp:
            req, rsp = os.path.join(tmp, "trfin"), os.path.join(tmp, "trfout")
            with open(req, "wb") as f:
                f.write(body if body.endswith(b"\n") else body + b"\n")
            env = dict(os.environ, DD_TRFIN=req, DD_TRFOUT=rsp)
            run = subprocess.run(["/core/bin/TRFCHK"], env=env, capture_output=True)
            if run.returncode != 0:
                return self._reply(500, run.stderr)
            with open(rsp, "rb") as f:
                self._reply(200, f.read())

    def _reply(self, status, data):
        self.send_response(status)
        self.send_header("Content-Type", "text/plain")
        self.send_header("X-Served-By", "legacy")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", 8080), Core).serve_forever()
