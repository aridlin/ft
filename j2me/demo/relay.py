"""One local CP1 printer, serialized jobs, file output unless explicitly enabled."""
import argparse
import hmac
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path
import secrets
import shutil
import subprocess
import tempfile


class ReviewHandler(BaseHTTPRequestHandler):
    timeout = 8

    def reply(self, status):
        self.send_response(status)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def do_POST(self):
        if self.path != "/review":
            return self.reply(404)
        code = self.headers.get("X-FT-Code", "")
        if not code.isascii() or not hmac.compare_digest(code, self.server.code):
            return self.reply(403)
        stars = self.headers.get("X-FT-Stars")
        if stars not in ("1", "2", "3", "4", "5"):
            return self.reply(400)
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 1 <= length <= 640:
                return self.reply(400)
            raw = self.rfile.read(length)
            text = raw.decode("utf-8").strip()
            if len(raw) != length or not text or len(text) > 160 or "\0" in text:
                return self.reply(400)
        except ValueError:
            return self.reply(400)

        opts = self.server.options
        args = [opts.cp1, "--review", "--stars", stars, "--headline", "FT",
                "--text", text, "--footer", "JAVA ME"]
        try:
            if opts.printer:
                subprocess.run(args + ["--address", opts.printer], check=True, timeout=60)
                return self.reply(204)
            with tempfile.TemporaryDirectory(dir=opts.preview.parent) as tmp:
                output = Path(tmp) / "preview.cp1bits"
                subprocess.run(args + ["--out", str(output)], check=True, timeout=15)
                if not output.stat().st_size:
                    return self.reply(502)
                output.replace(opts.preview)
        except (OSError, subprocess.SubprocessError) as error:
            print("CP1 failed", type(error).__name__, flush=True)
            return self.reply(502)
        self.reply(201)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bind", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--cp1", default="cp1-print")
    modes = parser.add_mutually_exclusive_group()
    modes.add_argument("--printer", metavar="ADDRESS", help="enable live printing to this address")
    modes.add_argument("--preview", type=Path, default=Path("preview.cp1bits"))
    opts = parser.parse_args()
    if not shutil.which(opts.cp1):
        parser.error("Pass --cp1 /path/to/cp1-print")
    with HTTPServer((opts.bind, opts.port), ReviewHandler) as server:
        server.options = opts
        server.code = "%08d" % secrets.randbelow(100000000)
        print("CP1 host %s:%d" % server.server_address, flush=True)
        print("Pairing code", server.code, flush=True)
        print("Printing to" if opts.printer else "Saving to", opts.printer or opts.preview, flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass


if __name__ == "__main__":
    main()
