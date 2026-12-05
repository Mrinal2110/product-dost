"""Tiny inventory web app for testing the ESP32 board. No installs needed: python3 server.py"""
import json, os, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DATA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "inventory.json")
board = {"last_seen": None, "ip": None, "message": None}


def load():
    if not os.path.exists(DATA):
        return {"Tea": 10, "Sugar": 5}
    with open(DATA) as f:
        return json.load(f)


def save(items):
    with open(DATA, "w") as f:
        json.dump(items, f, indent=2)


PAGE = """<!doctype html><html><head><meta name=viewport content="width=device-width">
<title>Inventory test</title><style>body{font-family:sans-serif;max-width:520px;margin:2em auto}
td,th{padding:6px 10px;border-bottom:1px solid #ddd}button{margin:0 2px}</style></head><body>
<h2>Inventory</h2><p id=board>Board: waiting...</p>
<table id=t></table>
<p><input id=n placeholder="Item name"> <input id=q type=number value=1 style="width:60px">
<button onclick="add()">Add item</button></p>
<script>
async function refresh(){
 const r=await (await fetch('/api/items')).json();
 let h='<tr><th>Item</th><th>Qty</th><th></th></tr>';
 for(const [k,v] of Object.entries(r.items)) h+=`<tr><td>${k}</td><td>${v}</td><td>
 <button onclick="adj('${k}',1)">+1</button><button onclick="adj('${k}',-1)">-1</button></td></tr>`;
 t.innerHTML=h;
 const b=r.board; board.textContent=b.last_seen&&(Date.now()/1000-b.last_seen<30)
  ?`Board ONLINE (${b.ip}) ${b.message||''}`:'Board offline';
}
async function adj(name,delta){await fetch('/api/adjust',{method:'POST',body:JSON.stringify({name,delta})});refresh()}
function add(){adj(n.value.trim(),+q.value);n.value=''}
refresh();setInterval(refresh,3000);
</script></body></html>"""


class H(BaseHTTPRequestHandler):
    def send(self, code, body, ctype="application/json"):
        data = body.encode() if isinstance(body, str) else json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path == "/":
            return self.send(200, PAGE, "text/html")
        if self.path == "/api/items":
            return self.send(200, {"items": load(), "board": board})
        self.send(404, {"error": "not found"})

    def do_POST(self):
        n = int(self.headers.get("Content-Length", 0))
        try:
            body = json.loads(self.rfile.read(n) or "{}")
        except ValueError:
            return self.send(400, {"error": "bad json"})
        if self.path == "/api/adjust":
            name, delta = str(body.get("name", "")).strip(), int(body.get("delta", 0))
            if not name:
                return self.send(400, {"error": "name required"})
            items = load()
            items[name] = max(0, items.get(name, 0) + delta)
            save(items)
            return self.send(200, {"items": items})
        if self.path == "/api/board":
            board.update(last_seen=time.time(), ip=self.client_address[0], message=body.get("message"))
            return self.send(200, {"items": load()})
        self.send(404, {"error": "not found"})

    def log_message(self, *a):
        pass


if __name__ == "__main__":
    print("Open http://localhost:8000 (board uses http://<this-computer-IP>:8000)")
    ThreadingHTTPServer(("0.0.0.0", 8000), H).serve_forever()
