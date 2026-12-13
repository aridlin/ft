"""Run after build.sh with a CP1 executable that supports --review --out."""
from http.client import HTTPConnection
from http.server import HTTPServer
from pathlib import Path
import subprocess
import sys
import tempfile
import threading
from types import SimpleNamespace
import zipfile

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / "demo"))
from relay import ReviewHandler

build = root / "build"
jar = build / "FT-CP1.jar"
jad = dict(line.split(": ", 1) for line in jar.with_suffix(".jad").read_text().splitlines())
assert int(jad["MIDlet-Jar-Size"]) == jar.stat().st_size
assert jad["MIDlet-Jar-URL"] == jar.name
with zipfile.ZipFile(jar) as app, zipfile.ZipFile(build / "ft-j2me.jar") as lib:
    assert app.read("ft.png") == (root / "demo/ft.png").read_bytes()
    assert jad["MIDlet-1"] in app.read("META-INF/MANIFEST.MF").decode()
    for name in lib.namelist():
        if name.endswith(".class"):
            assert name.startswith("dev/ft/")
            assert lib.read(name) == app.read(name)
    assert b"StackMap" in lib.read("dev/ft/FtScreen.class")

with tempfile.TemporaryDirectory() as tmp, HTTPServer(("127.0.0.1", 0), ReviewHandler) as server:
    preview = Path(tmp) / "preview.cp1bits"
    server.code = "00001234"
    server.options = SimpleNamespace(cp1=sys.argv[1], printer=None, preview=preview)
    def post(text, stars="4", code=server.code):
        connection = HTTPConnection(*server.server_address, timeout=20)
        connection.request("POST", "/review", text.encode(), {"X-FT-Code": code, "X-FT-Stars": stars})
        response = connection.getresponse()
        connection.close()
        return response.status

    worker = threading.Thread(target=server.serve_forever)
    worker.start()
    try:
        assert post("hello", code="12345678") == 403
        assert post("hello", stars="6") == 400
        assert post(" ") == post("x"*161) == post("a\0b") == 400
        assert not preview.exists()
        text = "Hello from FT!"
        assert post(text) == 201
        direct = Path(tmp) / "direct.cp1bits"
        subprocess.run([sys.argv[1], "--review", "--stars", "4", "--headline", "FT",
                        "--text", text, "--footer", "JAVA ME", "--out", str(direct)], check=True)
        assert preview.read_bytes() == direct.read_bytes() != b""
        assert post("Another review", "1") == 201
        assert preview.read_bytes() != direct.read_bytes()
    finally:
        server.shutdown()
        worker.join()
print("FT-J2ME packaging and CP1 preview checks passed")
