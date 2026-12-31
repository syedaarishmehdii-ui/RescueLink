"""RescueLink local emulator demonstration; no third party dispatch."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json, math, secrets, threading, time
from urllib.parse import urlsplit
from pathlib import Path

TOKEN = secrets.token_urlsafe(24)
DATA = {}
LOCK = threading.Lock()
HTML = r"""<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>RescueLink Command Center</title>
<style>
*{box-sizing:border-box}body{margin:0;background:#080808;color:#f9f9f9;font:15px system-ui,sans-serif}header{border-bottom:1px solid #282828;padding:24px 5vw;display:flex;align-items:center;justify-content:space-between;gap:20px;flex-wrap:wrap}.brand{display:flex;align-items:center;gap:13px;font-size:22px;font-weight:700;letter-spacing:-.8px}.logo{display:grid;place-items:center;background:white;color:black;border-radius:13px;width:42px;height:42px}main{max-width:1200px;margin:0 auto;padding:30px 20px}h1{font-size:38px;letter-spacing:-1.8px;margin:8px 0}h2{font-size:20px;letter-spacing:-.4px}p,.muted{color:#aaa;line-height:1.55}.grid{display:grid;grid-template-columns:repeat(3,1fr);gap:12px}.card{background:#131313;border:1px solid #292929;border-radius:21px;padding:20px;margin-bottom:15px}.stats{font-size:33px;font-weight:700;letter-spacing:-.8px}.red{color:#ff4658}.green{color:#4dd998}.tag{padding:7px 12px;background:#202020;border-radius:99px;font-size:12px;white-space:nowrap}input,button,a.btn{padding:12px 15px;border:1px solid #404040;border-radius:12px;font:inherit}input{background:#0a0a0a;color:white;width:min(310px,100%)}button,a.btn{background:white;color:black;cursor:pointer;font-weight:650;text-decoration:none;display:inline-block}button.secondary{background:#252525;color:white}.split{display:grid;grid-template-columns:1.15fr 1fr;gap:15px}.rows{display:grid;grid-template-columns:1fr 1fr;gap:12px;margin:15px 0}.row{display:flex;justify-content:space-between;gap:10px;border-top:1px solid #272727;padding:12px 0}.alert{border-left:3px solid #ff4658}.mono{font-variant-numeric:tabular-nums;overflow-wrap:anywhere}svg{width:100%;border-radius:12px;background:#0a0a0a}.mini{font-size:12px}.list{max-height:500px;overflow:auto}.record{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:14px 0;border-bottom:1px solid #282828}.record button{padding:8px 10px}.notice{color:#ffb7be}footer{padding:20px;text-align:center;color:#888;font-size:12px}@media(max-width:760px){.split,.grid{grid-template-columns:1fr}.rows{grid-template-columns:1fr}h1{font-size:30px}}
</style></head><body><header><div class="brand"><div class="logo">✚</div>RescueLink Command Center</div><span class="tag" id="status">Not connected</span></header><main>
<p style="margin:0">LOCAL COLLEGE DEMONSTRATION</p><h1>Emergency overview</h1><p>Monitor SOS reports from the Android emulator or a USB-connected physical phone. This is not an emergency dispatch service.</p><p><a class="btn" href="/showcase">Open health and app showcase</a></p>
<div class="card" id="auth"><label for="token">Dashboard token (shown in terminal)</label><p><input id="token" type="password" autocomplete="off" placeholder="Paste token"> <button id="connect">Connect</button></p><div id="err" class="notice"></div></div>
<div class="grid"><div class="card"><div class="muted">Active SOS</div><div class="stats red" id="active">0</div></div><div class="card"><div class="muted">Resolved</div><div class="stats green" id="resolved">0</div></div><div class="card"><div class="muted">Reports received</div><div class="stats" id="total">0</div></div></div>
<div class="split"><section class="card"><h2>Latest incident</h2><div id="detail" class="muted">Waiting for an alert.</div><h2>Location</h2><svg viewBox="0 0 520 230" aria-label="Coordinate plot, not street map"><defs><pattern id="grid" width="32" height="32" patternUnits="userSpaceOnUse"><path d="M32 0H0V32" stroke="#292929" fill="none"/></pattern></defs><rect width="520" height="230" fill="url(#grid)"/><g id="mark" visibility="hidden"><circle cx="260" cy="110" r="40" fill="none" stroke="#ff4658" opacity=".35"/><circle cx="260" cy="110" r="12" fill="#ef253d"/><circle cx="260" cy="110" r="4" fill="white"/></g><text id="coords" x="260" y="185" text-anchor="middle" font-size="13" fill="#aaa">No GPS fix</text><text x="260" y="215" text-anchor="middle" font-size="11" fill="#777">Coordinate marker · not a street map</text></svg><p><a class="btn" id="map" target="_blank" rel="noopener noreferrer" hidden>Open actual location on OpenStreetMap</a></p><p class="mini muted">The external map opens only when clicked and requires internet. Last GPS may be stale.</p></section><section class="card"><h2>Incident feed</h2><div id="feed" class="list muted">No reports yet.</div></section></div></main><footer>Private loopback-only demo · Reports are kept in memory until the server stops.</footer>
<script>
let token='', selection='', records=[], polling=false;
const $=id=>document.getElementById(id);
const make=(tag,text,classes)=>{const e=document.createElement(tag);e.textContent=text;if(classes)e.className=classes;return e;};
const time=v=>v?new Date(v).toLocaleString():'Unavailable';
const headers=()=>({'Authorization':'Bearer '+token,'Content-Type':'application/json'});
function row(parent,label,value){const r=make('div','','row');r.append(make('span',label,'muted'),make('span',String(value),'mono'));parent.append(r);}
function display(){
 $('active').textContent=records.filter(r=>!r.ended).length;
 $('resolved').textContent=records.filter(r=>r.ended).length;$('total').textContent=records.length;
 const feed=$('feed');feed.replaceChildren();
 if(!records.length)feed.append(make('p','No reports yet.'));
 for(const r of records){let el=make('div','','record');let info=make('div','');info.append(make('strong',r.kind),make('div',time(r.created),'mini muted'),make('div',r.ended?'Resolved':r.ack?'Acknowledged · active':'Active',r.ended?'green mini':'red mini'));const b=make('button','View','secondary');b.onclick=()=>{selection=r.id;display();};el.append(info,b);feed.append(el);}
 const d=$('detail');d.replaceChildren();const r=records.find(x=>x.id===selection)||records[0];
 $('map').hidden=true;$('mark').setAttribute('visibility','hidden');$('coords').textContent='No GPS fix';
 if(!r){d.append(make('p','Waiting for an alert.'));return;}
 d.append(make('strong',r.ended?'Resolved SOS':'ACTIVE SOS',r.ended?'green':'red'));
 row(d,'Trigger',r.kind);row(d,'Started',time(r.created));row(d,'Received',time(r.received));row(d,'Battery',r.battery>=0?r.battery+'%':'Unavailable');row(d,'GPS fix',time(r.fixTime));row(d,'Accuracy',Number.isFinite(r.accuracy)?'± '+Math.round(r.accuracy)+' m':'Unavailable');
 if(!r.ended&&!r.ack){let b=make('button','Acknowledge locally');b.onclick=async()=>{try{await fetch('/api/ack',{method:'POST',headers:headers(),body:JSON.stringify({id:r.id})});await poll();}catch(e){$('status').textContent='Acknowledgement failed';}};d.append(b);}
 else if(r.ack)row(d,'Acknowledged',time(r.ack));
 if(Number.isFinite(r.lat)&&Number.isFinite(r.lon)){
  $('mark').setAttribute('visibility','visible');$('coords').textContent=r.lat.toFixed(5)+', '+r.lon.toFixed(5);
  $('map').href='https://www.openstreetmap.org/?mlat='+r.lat+'&mlon='+r.lon+'#map=17/'+r.lat+'/'+r.lon;$('map').hidden=false;
 }
}
async function poll(){if(polling||!token)return;polling=true;try{let response=await fetch('/api/incidents',{headers:headers(),cache:'no-store'});if(!response.ok)throw Error(response.status===401?'Wrong token':'Server unavailable');records=await response.json();display();$('status').textContent='Connected · local';$('err').textContent='';}catch(e){$('status').textContent='Not connected';$('err').textContent=e.message;}finally{polling=false;}}
$('connect').onclick=()=>{token=$('token').value.trim();poll();};setInterval(poll,2000);
</script></body></html>"""

class Handler(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        # Do not log phone location, tokens or request bodies.
        pass
    def send_bytes(self, code, body, typ):
        self.send_response(code)
        self.send_header("Content-Type",typ)
        self.send_header("Cache-Control","no-store")
        self.send_header("X-Content-Type-Options","nosniff")
        self.send_header("Referrer-Policy","no-referrer")
        self.send_header("Content-Length",str(len(body)))
        self.end_headers()
        self.wfile.write(body)
    def js(self, code, obj):
        self.send_bytes(code, json.dumps(obj, allow_nan=False).encode(), "application/json")
    def authorized(self):
        return secrets.compare_digest(self.headers.get("Authorization",""),"Bearer "+TOKEN)
    def do_GET(self):
        path=urlsplit(self.path).path
        if path=="/":
            return self.send_bytes(200,HTML.encode(), "text/html; charset=utf-8")
        if path=="/showcase":
            file=Path(__file__).with_name("showcase.html")
            if file.is_file(): return self.send_bytes(200,file.read_bytes(),"text/html; charset=utf-8")
            return self.js(404,{"error":"Showcase not installed"})
        if path=="/api/incidents":
            if not self.authorized(): return self.js(401,{"error":"Unauthorized"})
            with LOCK: result=sorted(DATA.values(),key=lambda d:d["created"],reverse=True)
            return self.js(200,result)
        return self.js(404,{"error":"Not found"})
    def do_POST(self):
        if not self.authorized(): return self.js(401,{"error":"Unauthorized"})
        try:
            n=int(self.headers.get("Content-Length","0"))
            if not 1<=n<=8192: raise ValueError("Invalid body length")
            data=json.loads(self.rfile.read(n))
            if not isinstance(data,dict): raise ValueError("Invalid body")
            ident=str(data.get("id",""))
            import uuid
            uuid.UUID(ident)
            path=urlsplit(self.path).path
            with LOCK:
                if path=="/api/ack":
                    if ident not in DATA: return self.js(404,{"error":"Not found"})
                    DATA[ident]["ack"]=int(time.time()*1000)
                elif path=="/api/incident":
                    kind=str(data["kind"])[:80];created=int(data["created"]);ended=int(data["ended"]);battery=int(data["battery"])
                    def num(key, lo, hi):
                        v=data.get(key)
                        if v is None:return None
                        v=float(v)
                        if not math.isfinite(v) or not lo<=v<=hi:raise ValueError("Invalid field")
                        return v
                    entry={"id":ident,"kind":kind,"created":created,"ended":ended,"battery":battery,"lat":num("lat",-90,90),"lon":num("lon",-180,180),"accuracy":num("accuracy",0,1000000),"fixTime":num("fixTime",0,10**14),"received":int(time.time()*1000),"ack":DATA.get(ident,{}).get("ack",0)}
                    if len(DATA)>=200 and ident not in DATA: DATA.pop(min(DATA,key=lambda k:DATA[k]["received"]))
                    DATA[ident]=entry
                else: return self.js(404,{"error":"Not found"})
            return self.js(200,{"ok":True})
        except (ValueError,TypeError,KeyError,OverflowError):return self.js(400,{"error":"Invalid request"})
if __name__=="__main__":
    print("\nRescueLink Command Center")
    print("Open: http://127.0.0.1:8765")
    print("Dashboard token:",TOKEN)
    print("Paste this token into the browser and RescueLink > Profile > App settings.")
    print("USB Android: adb reverse tcp:8765 tcp:8765; on phone, open http://127.0.0.1:8765/")
    print("Keep this terminal open. Ctrl+C stops and clears reports.\n",flush=True)
    try: ThreadingHTTPServer(("127.0.0.1",8765),Handler).serve_forever()
    except KeyboardInterrupt: print("\nStopped.")
