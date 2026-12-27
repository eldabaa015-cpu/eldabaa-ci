#!/usr/bin/env python3
"""Local stand-in for the company dashboard, for automated app tests.

Routes:
  /ok     200 · heavy page (~300 KB) that looks like the real dashboard
  /fail   500 · error page
  /broken 200 · HTML cut mid-tag
  /slow   200 · same as /ok after a 10 s delay
  /hits   JSON count of requests per path (proof the device really called the server)
Run: python3 server.py [port]   (default 8080)
"""
import json, random, sys, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

random.seed(7)

TEAMS = ["الباني", "فريق السيرفر", "المراجع", "وكيل صلاحيات الطباعة", "الاختبار الافتراضي",
         "ميوز", "أنتي جرافيتي", "شات جي بي تي", "Grok", "الطباعة", "الكاشير", "بوسطه"]
STATUS = ["working", "waiting", "done", "blocked"]

def rows(n):
    out = []
    for i in range(n):
        out.append({
            "t": "2026-12-27T%02d:%02d:00+02:00" % (i % 24, i % 60),
            "team": random.choice(TEAMS),
            "text": "تحديث رقم %d — قياس مستقل على البناء %08x، صفر فشل، والحالة متطابقة مع آخر نبضة." % (i, random.getrandbits(32)),
            "num": "%d من %d" % (random.randint(0, 900), 900),
            "src": random.choice(["main", "الباني", "المراجع", "السيرفر", "الاختبار"]),
        })
    return out

DATA = {"teams": [], "log": rows(900), "stats": {"working": 5, "waiting": 4, "closed": 12, "total": 15}}

def page():
    blob = json.dumps(DATA, ensure_ascii=False)
    cards = []
    for i, t in enumerate(TEAMS * 4):
        st = STATUS[i % 4]
        cards.append(
            '<section class="card"><div class="row"><div class="av">%s</div>'
            '<div><div class="nm">%s</div><div class="rl">فريق رقم %d — وصف الدور في سطر</div></div>'
            '<div class="tag %s">%s</div></div>'
            '<div class="acts"><button class="b gold">شغل الفريق</button>'
            '<button class="b ghost">التفاصيل</button></div></section>'
            % (t[:1], t, i, st, st))
    feed = []
    for r in DATA["log"][:120]:
        feed.append('<article class="fc"><div class="fh"><span class="av s">%s</span>'
                    '<b>%s</b><span class="tag">%s</span></div><p>%s</p>'
                    '<div class="acts"><button class="b ghost">نسخ</button>'
                    '<button class="b gold">افتح</button></div></article>'
                    % (r["src"][:1], r["team"], r["num"], r["text"]))
    return """<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>غرفة العمليات — اختبار</title>
<style>
:root{--bg:#060606;--card:#121212;--line:#262626;--gold:#d8b26a;--txt:#f4f4f4;--dim:#8d8d8d}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--txt);font-family:system-ui,"Segoe UI",Arial}
.top{position:sticky;top:0;background:#000;border-bottom:1px solid var(--line);padding:12px 14px;
display:flex;justify-content:space-between;align-items:center}
main{padding:14px;max-width:760px;margin:0 auto}
.card{background:var(--card);border:1px solid var(--line);border-radius:20px;padding:12px;margin-bottom:8px}
.row{display:flex;gap:10px;align-items:center}
.av{width:40px;height:40px;border-radius:50%;background:#1b1b1b;border:1px solid var(--line);
display:grid;place-items:center;font-weight:700;color:var(--gold);flex:0 0 auto}
.av.s{width:26px;height:26px;font-size:12px}
.nm{font-weight:700;font-size:13px}.rl{color:var(--dim);font-size:11px}
.tag{margin-inline-start:auto;font-size:10px;border:1px solid var(--line);border-radius:999px;padding:3px 9px;color:var(--dim)}
.tag.working{color:#2ecc8f;border-color:#1f6b52}.tag.waiting{color:#e5b567;border-color:#6b552a}
.tag.done{color:#6aa9ff;border-color:#26456b}.tag.blocked{color:#ef6b6b;border-color:#6b2a2a}
.acts{display:flex;gap:8px;margin-top:10px}
.b{border:0;border-radius:999px;padding:11px 18px;font-size:12px;font-weight:700}
.b.gold{background:rgba(216,178,106,.14);color:var(--gold);border:1px solid rgba(216,178,106,.4)}
.b.ghost{background:transparent;color:var(--txt);border:1px solid var(--line)}
.fc{background:var(--card);border:1px solid var(--line);border-radius:18px;padding:12px;margin:8px 0}
.fh{display:flex;gap:8px;align-items:center;font-size:12px;margin-bottom:6px}
.fc p{margin:0;color:#b9c2cf;font-size:12px;line-height:1.7}
.stats{display:grid;grid-template-columns:repeat(2,1fr);gap:8px;margin:10px 0}
.st{background:var(--card);border:1px solid var(--line);border-radius:18px;padding:14px;text-align:center}
.st b{display:block;font-size:30px;color:var(--gold)}
.st i{font-style:normal;color:var(--dim);font-size:10px}
.hero{background:linear-gradient(180deg,#12161c,#0a0d12);border:1px solid var(--line);border-radius:22px;padding:18px}
</style></head><body>
<div class="top"><b>غرفة العمليات — اختبار</b><span id="live">بيتحدث</span></div>
<main>
<div class="hero"><h2 style="margin:0 0 8px">صفحة اختبار محلية</h2>
<p style="color:var(--dim);margin:0">نفس شكل اللوحة، بيانات وهمية، حجم كبير وموارد كتير.</p>
<canvas id="c" width="600" height="120" style="width:100%;height:120px;margin-top:12px"></canvas></div>
<div class="stats" id="stats"></div>
""" + "".join(cards) + """<h3 style="margin:18px 4px 6px;font-size:14px">شغل الفريق النهارده</h3>
""" + "".join(feed) + """
</main>
<script>
var DATA = %s;
var n = 0;
function paint(){
  var s = DATA.stats;
  document.getElementById('stats').innerHTML =
    '<div class="st"><b>'+(s.working)+'</b><i>فرق شغالة</i></div>'+
    '<div class="st"><b>'+(s.waiting)+'</b><i>مستنية قرار</i></div>'+
    '<div class="st"><b>'+(s.closed)+'</b><i>بنود مقفولة من '+s.total+'</i></div>'+
    '<div class="st"><b>'+(n++)+'</b><i>تحديثات</i></div>';
  var c = document.getElementById('c'), x = c.getContext('2d');
  x.clearRect(0,0,c.width,c.height);
  for (var i=0;i<60;i++){ x.fillStyle='rgba(216,178,106,'+(0.15+0.5*Math.abs(Math.sin((i+n)/9)))+')';
    x.fillRect(i*10, 120-Math.abs(Math.sin((i+n)/7))*110, 6, 110); }
  document.getElementById('live').textContent = 'تحديث ' + n;
}
paint(); setInterval(paint, 1000);
</script></body></html>""" % blob

PAGE = page().encode("utf-8")

HITS = {}

class H(BaseHTTPRequestHandler):
    def do_GET(self):
        p = self.path.split("?")[0]
        HITS[p] = HITS.get(p, 0) + 1
        if p == "/hits":
            body = json.dumps(HITS, ensure_ascii=False).encode("utf-8")
            self.send_response(200); self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body); return
        if p == "/fail":
            body = b"<html><body><h1>500 - \xd8\xae\xd8\xb7\xd8\xa3 \xd9\x81\xd9\x8a \xd8\xa7\xd9\x84\xd8\xb3\xd9\x8a\xd8\xb1\xd9\x81\xd8\xb1</h1></body></html>"
            self.send_response(500); self.send_header("Content-Type","text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body); return
        if p == "/broken":
            body = PAGE[: len(PAGE)//2]
            self.send_response(200); self.send_header("Content-Type","text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body); return
        if p == "/slow":
            time.sleep(10)
        self.send_response(200); self.send_header("Content-Type","text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(PAGE))); self.end_headers(); self.wfile.write(PAGE)
    def log_message(self, fmt, *args):
        # keep the access log: it is the proof that the emulator really hit this server
        sys.stderr.write("%s %s %s\n" % (time.strftime("%H:%M:%S"), self.address_string(), fmt % args))
        sys.stderr.flush()

if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8080
    print("serving on 0.0.0.0:%d  page=%d bytes" % (port, len(PAGE)), flush=True)
    ThreadingHTTPServer(("0.0.0.0", port), H).serve_forever()
