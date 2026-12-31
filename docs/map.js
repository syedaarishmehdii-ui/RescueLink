'use strict';
(()=>{
const $=id=>document.getElementById(id), r=window.rescue, esc=r.escape;
const view=$('map-viewport'),landCanvas=$('world-map'),overlay=$('map-overlay'),tilesEl=$('tile-layer');
const MAX_LAT=85.05112878,clamp=(n,a,b)=>Math.min(b,Math.max(a,n)),wrap=n=>((n%1)+1)%1,delta=n=>wrap(n+.5)-.5;
const lonX=lon=>(lon+180)/360,latY=lat=>clamp(.5-Math.log(Math.tan(Math.PI/4+clamp(lat,-MAX_LAT,MAX_LAT)*Math.PI/360))/(2*Math.PI),0,1);
const point=(x,y)=>({lon:wrap(x)*360-180,lat:Math.atan(Math.sinh(Math.PI*(1-2*clamp(y,0,1))))*180/Math.PI});
let camera={x:.5,y:.5,z:1.2},initialized=false,land=[],cities=[],dataPromise=null,onlineWanted=true,network=navigator.onLine,onlineSearchConsent=false,gpsMapConsent=false;
try{onlineWanted=localStorage.getItem('rescuelink-map-mode')!=='offline'}catch{}
let selected=null,start=null,pickingStart=false,route=null,gps=null,raf=0,w=0,h=0,scale=256,queryVersion=0,routeVersion=0,searchController=null,routeController=null,lastSearchAt=0;
const tileNodes=new Map(),cache=new Map(),tileState={loaded:0,failed:0};
const online=()=>onlineWanted&&network;
const worldScale=()=>256*2**camera.z;
function schedule(){if(!raf)raf=requestAnimationFrame(render)}
function projectXY(x,y){const s=worldScale();return [w/2+delta(x-camera.x)*s,h/2+(y-camera.y)*s]}
function project(lat,lon){return projectXY(lonX(lon),latY(lat))}
function unproject(x,y){const s=worldScale();return point(camera.x+(x-w/2)/s,camera.y+(y-h/2)/s)}
function focus(p,z=13){camera={x:wrap(lonX(p.lon)),y:latY(p.lat),z:clamp(z,0,online()?19:8)};schedule()}
function fitWorld(){camera={x:.5,y:.5,z:clamp(Math.log2(Math.max(256,view.clientWidth)/256),0,3)};schedule()}
async function loadData(){
 if(dataPromise)return dataPromise;
 dataPromise=Promise.all([fetch('./world-land.json').then(x=>{if(!x.ok)throw Error();return x.json()}),fetch('./world-cities.json').then(x=>{if(!x.ok)throw Error();return x.json()})]).then(([rings,places])=>{
  land=rings.map(ring=>{let prev=null;const coords=ring.map(([lon,lat])=>{let x=lonX(lon);if(prev!==null)x=prev+delta(x-prev);prev=x;return [x,latY(lat)]});return {coords,minX:Math.min(...coords.map(p=>p[0])),maxX:Math.max(...coords.map(p=>p[0])),minY:Math.min(...coords.map(p=>p[1])),maxY:Math.max(...coords.map(p=>p[1]))}});
  cities=places.map(c=>({name:c[0],country:c[1],region:c[2],lat:c[3],lon:c[4],ascii:c[5],x:lonX(c[4]),y:latY(c[3])}));schedule()
 }).catch(()=>{dataPromise=null;r.toast('Offline map data unavailable. Reconnect to load it.');schedule()});return dataPromise;
}
function resizeCanvas(canvas){
 const d=Math.min(2,devicePixelRatio||1),cw=Math.round(w*d),ch=Math.round(h*d);
 if(canvas.width!==cw||canvas.height!==ch){canvas.width=cw;canvas.height=ch}
 const c=canvas.getContext('2d');c.setTransform(d,0,0,d,0,0);return c
}
function drawLand(){
 const ctx=resizeCanvas(landCanvas),s=worldScale();ctx.fillStyle='#d8e7ef';ctx.fillRect(0,0,w,h);
 ctx.fillStyle='#e3e7dc';ctx.strokeStyle='#c5cec2';ctx.lineWidth=.7;
 const xmin=camera.x-w/2/s,xmax=camera.x+w/2/s,ymin=camera.y-h/2/s,ymax=camera.y+h/2/s;
 for(const ring of land){
  if(ring.maxY<ymin||ring.minY>ymax)continue;
  for(let shift=-1;shift<=1;shift++){
   if(ring.maxX+shift<xmin||ring.minX+shift>xmax)continue;
   ctx.beginPath();for(let i=0;i<ring.coords.length;i++){const [x,y]=ring.coords[i],px=w/2+(x+shift-camera.x)*s,py=h/2+(y-camera.y)*s;i?ctx.lineTo(px,py):ctx.moveTo(px,py)}ctx.closePath();ctx.fill();ctx.stroke();
  }
 }
 if(!online()&&camera.z>=2){
  ctx.fillStyle='#41535d';ctx.font='11px system-ui';const occupied=new Set();
  let count=0;for(const c of cities){const [x,y]=projectXY(c.x,c.y);if(x<4||y<4||x>w-5||y>h-5)continue;const k=Math.floor(x/83)+':'+Math.floor(y/23);if(occupied.has(k))continue;occupied.add(k);ctx.beginPath();ctx.arc(x,y,2.2,0,Math.PI*2);ctx.fill();ctx.fillText(c.name,x+5,y-4);if(++count>=100)break}
 }
}
function updateTiles(){
 if(!online()){for(const node of tileNodes.values())node.img.remove();tileNodes.clear();$('map-status').textContent='Offline world';$('map-toggle').textContent=onlineWanted?'Offline':'Go online';return}
 const z=clamp(Math.floor(camera.z),0,19),n=2**z,s=worldScale(),extent=s/n;
 const left=camera.x*s-w/2,top=camera.y*s-h/2;
 const x0=Math.floor(left/extent),x1=Math.floor((left+w)/extent),y0=Math.max(0,Math.floor(top/extent)),y1=Math.min(n-1,Math.floor((top+h)/extent));
 const desired=new Set();
 if((x1-x0+1)*(y1-y0+1)>60)return;
 for(let x=x0;x<=x1;x++)for(let y=y0;y<=y1;y++){
  const key=z+':'+x+':'+y;desired.add(key);let node=tileNodes.get(key);
  if(!node){const img=document.createElement('img');img.alt='';img.draggable=false;img.decoding='async';img.referrerPolicy='strict-origin-when-cross-origin';node={img,loaded:false,failed:false};tileNodes.set(key,node);img.onload=()=>{node.loaded=true;node.failed=false;schedule()};img.onerror=()=>{node.failed=true;schedule()};img.src='https://tile.openstreetmap.org/'+z+'/'+((x%n+n)%n)+'/'+y+'.png';tilesEl.append(img)}
  const px=x*extent-left,py=y*extent-top;node.img.style.transform='translate3d('+px.toFixed(2)+'px,'+py.toFixed(2)+'px,0) scale('+(extent/256)+')';
 }
 for(const [key,node] of tileNodes)if(!desired.has(key)){node.img.remove();tileNodes.delete(key)}
 let loaded=0,failed=0;for(const node of tileNodes.values()){if(node.loaded)loaded++;if(node.failed)failed++}
 if(loaded)$('map-status').textContent='Online street map';else if(failed&&failed===tileNodes.size)$('map-status').textContent='Tiles unavailable · Overview';else $('map-status').textContent='Loading streets…';
 $('map-toggle').textContent='Go offline';
}
function drawOverlay(){
 const ctx=resizeCanvas(overlay);ctx.clearRect(0,0,w,h);
 function dot(p,color,radius){if(!p)return;const [x,y]=project(p.lat,p.lon);if(x<-20||x>w+20||y<-20||y>h+20)return;ctx.beginPath();ctx.arc(x,y,radius+3,0,Math.PI*2);ctx.fillStyle='#fff';ctx.fill();ctx.beginPath();ctx.arc(x,y,radius,0,Math.PI*2);ctx.fillStyle=color;ctx.fill()}
 if(route?.points?.length>1){ctx.lineJoin='round';ctx.lineCap='round';ctx.beginPath();route.points.forEach((p,i)=>{const [x,y]=project(p[1],p[0]);i?ctx.lineTo(x,y):ctx.moveTo(x,y)});ctx.strokeStyle='#fff';ctx.lineWidth=8;ctx.stroke();ctx.strokeStyle='#367cef';ctx.lineWidth=4.5;ctx.stroke()}
 if(gps&&Date.now()-gps.time<120000){const [x,y]=project(gps.lat,gps.lon);ctx.beginPath();ctx.arc(x,y,17,0,Math.PI*2);ctx.fillStyle='#367cef33';ctx.fill();dot(gps,'#3179ed',6)}
 dot(start,'#3179ed',5);dot(selected,'#e82c42',7)
}
function render(){
 raf=0;if($('explore').hidden)return;
 w=view.clientWidth;h=view.clientHeight;if(w<1||h<1)return;if(!online()&&camera.z>8)camera.z=8;
 drawLand();updateTiles();drawOverlay();
}
function show(){loadData();if(!initialized&&view.clientWidth){initialized=true;fitWorld()}schedule()}
function setMode(mode){onlineWanted=mode;try{localStorage.setItem('rescuelink-map-mode',mode?'online':'offline')}catch{};searchController?.abort();routeController?.abort();queryVersion++;routeVersion++;if(!mode){route=null;$('map-route-status').textContent='';$('map-results').hidden=true;camera.z=Math.min(camera.z,8)}else if(selected)focus(selected,12);schedule()}
function selectPlace(p){
 selected={name:p.name||'Dropped pin',detail:p.detail||[p.region,p.country].filter(Boolean).join(', '),lat:p.lat,lon:p.lon};
 routeVersion++;routeController?.abort();route=null;$('map-route-status').textContent='';pickingStart=false;$('map-destination').hidden=false;$('map-place').textContent=selected.name;$('map-place-detail').textContent=selected.detail||selected.lat.toFixed(5)+', '+selected.lon.toFixed(5);$('map-results').hidden=true;$('map-query').value=selected.name;focus(selected,online()?(p.city?11.5:14):6.6)
}
function tapMap(x,y){
 const p=unproject(x,y);if(pickingStart){start=p;pickingStart=false;$('map-route-status').textContent='Start point selected. Tap Directions.';schedule();return}
 $('map-results').hidden=true;selected={...p,name:'Dropped pin',detail:p.lat.toFixed(5)+', '+p.lon.toFixed(5)};routeVersion++;routeController?.abort();route=null;$('map-route-status').textContent='';$('map-destination').hidden=false;$('map-place').textContent=selected.name;$('map-place-detail').textContent=selected.detail;schedule()
}
function clearPin(){selected=null;route=null;start=null;pickingStart=false;routeVersion++;routeController?.abort();$('map-destination').hidden=true;$('map-route-status').textContent='';schedule()}
function zoomAround(z,x=w/2,y=h/2){
 const old=worldScale(),nextZ=clamp(z,0,online()?19:8),next=256*2**nextZ,ax=camera.x+(x-w/2)/old,ay=camera.y+(y-h/2)/old;
 camera={x:wrap(ax-(x-w/2)/next),y:clamp(ay-(y-h/2)/next,0,1),z:nextZ};schedule()
}
const pointers=new Map();let gestureMoved=false,down=null,lastMid=null;
const coords=e=>{const box=view.getBoundingClientRect();return [e.clientX-box.left,e.clientY-box.top]};
const midpoint=()=>{const a=[...pointers.values()];return a.length>=2?{x:(a[0][0]+a[1][0])/2,y:(a[0][1]+a[1][1])/2,d:Math.hypot(a[0][0]-a[1][0],a[0][1]-a[1][1])}:{x:a[0]?.[0]||0,y:a[0]?.[1]||0,d:0}};
view.addEventListener('pointerdown',e=>{view.setPointerCapture(e.pointerId);const p=coords(e);pointers.set(e.pointerId,p);if(pointers.size===1){down=p;gestureMoved=false}else gestureMoved=true;lastMid=midpoint()});
view.addEventListener('pointermove',e=>{
 if(!pointers.has(e.pointerId))return;const p=coords(e);pointers.set(e.pointerId,p);const mid=midpoint();if(!lastMid){lastMid=mid;return}
 if(pointers.size>=2){gestureMoved=true;if(lastMid.d>0&&mid.d>0)zoomAround(camera.z+Math.log2(mid.d/lastMid.d),lastMid.x,lastMid.y)}else if(down&&Math.hypot(p[0]-down[0],p[1]-down[1])>6)gestureMoved=true;
 if(gestureMoved){const s=worldScale();camera.x=wrap(camera.x-(mid.x-lastMid.x)/s);camera.y=clamp(camera.y-(mid.y-lastMid.y)/s,0,1);$('map-results').hidden=true;schedule()}lastMid=mid
});
function up(e,cancel=false){if(!pointers.has(e.pointerId))return;const p=coords(e),tap=!cancel&&!gestureMoved&&pointers.size===1&&down&&Math.hypot(p[0]-down[0],p[1]-down[1])<7;pointers.delete(e.pointerId);lastMid=pointers.size?midpoint():null;if(tap)tapMap(...p)}
view.addEventListener('pointerup',e=>up(e));view.addEventListener('pointercancel',e=>up(e,true));view.addEventListener('wheel',e=>{e.preventDefault();const [x,y]=coords(e);zoomAround(camera.z-e.deltaY/350,x,y)},{passive:false});
const ro=new ResizeObserver(schedule);ro.observe(view);
function localMatches(q){const normalized=q.toLowerCase();return cities.filter(c=>[c.name,c.ascii,c.country,c.region].some(v=>String(v||'').toLowerCase().includes(normalized))).sort((a,b)=>Number(b.name.toLowerCase()===normalized)-Number(a.name.toLowerCase()===normalized)).slice(0,10).map(c=>({...c,city:true,detail:[c.region,c.country].filter(Boolean).join(', ')}))}
function showResults(status,items,query){
 const box=$('map-results');box.replaceChildren();const statusEl=document.createElement('div');statusEl.className='result-status';statusEl.textContent=status;box.append(statusEl);
 for(const item of items){const btn=document.createElement('button');btn.type='button';const title=document.createElement('strong'),sub=document.createElement('small');title.textContent=item.name;sub.textContent=item.detail;btn.append(title,sub);btn.onclick=()=>selectPlace(item);box.append(btn)}
 if(!items.length&&query&&online()){const a=document.createElement('a');a.className='text-link';a.style.display='block';a.style.padding='11px 12px';a.textContent='Try full OpenStreetMap search';a.href='https://www.openstreetmap.org/search?query='+encodeURIComponent(query);a.target='_blank';a.rel='noopener';box.append(a)}
 const close=document.createElement('button');close.type='button';close.className='tiny';close.textContent='Close results';close.onclick=()=>{box.hidden=true;searchController?.abort();queryVersion++};box.append(close);box.hidden=false
}
async function runSearch(query,near=null){
 const input=query.trim().slice(0,120);if(input.length<2){showResults('Enter at least two characters.',[],null);return}
 const version=++queryVersion;searchController?.abort();const controller=new AbortController();searchController=controller;
 await loadData();if(version!==queryVersion)return;
 const local=localMatches(input);
 if(!online()){showResults(local.length?'Offline city results':'No saved city match. Go online for streets and places.',local,input);return}
 if(!onlineSearchConsent){r.confirmAction('Online place search','Your typed search and the viewed map centre (for category searches) go to Photon, an occasional-use demo map search service. Do not enter private or sensitive addresses.','Search',()=>{onlineSearchConsent=true;runSearch(input,near)});showResults(local.length?'Offline city results':'Enable online search to find roads and places.',local,input);return}
 const cacheKey=input.toLowerCase()+(near?'|'+near.lat.toFixed(2)+','+near.lon.toFixed(2):'');
 if(cache.has(cacheKey)){showResults('Search results',cache.get(cacheKey),input);return}
 showResults('Searching worldwide…',local,input);
 try{
  const delay=Math.max(0,1200-(Date.now()-lastSearchAt));if(delay)await new Promise(resolve=>setTimeout(resolve,delay));
  if(version!==queryVersion)return;
  lastSearchAt=Date.now();
  const params=new URLSearchParams({q:input,limit:'8'});if(near){params.set('lat',near.lat.toFixed(5));params.set('lon',near.lon.toFixed(5))}
  const timeout=setTimeout(()=>controller.abort(),10000);
  let json;try{const res=await fetch('https://photon.komoot.io/api/?'+params,{signal:controller.signal});if(!res.ok)throw Error('Search unavailable');json=await res.json()}finally{clearTimeout(timeout)}
  if(version!==queryVersion)return;
  const remote=(json.features||[]).flatMap(f=>{const p=f.properties||{},xy=f.geometry?.coordinates||[];if(xy.length<2||!Number.isFinite(xy[0])||!Number.isFinite(xy[1])||Math.abs(xy[0])>180||Math.abs(xy[1])>90)return [];const name=p.name||[p.housenumber,p.street].filter(Boolean).join(' ')||p.city||input;return [{name,detail:[p.street,p.city,p.state,p.country].filter((x,i,a)=>x&&a.indexOf(x)===i&&x!==name).join(', '),lat:xy[1],lon:xy[0],city:p.osm_value==='city'||p.osm_value==='town'}]});
  const items=[...remote,...local].filter((x,i,a)=>a.findIndex(z=>z.name===x.name&&Math.abs(z.lat-x.lat)<.005&&Math.abs(z.lon-x.lon)<.005)===i).slice(0,12);
  if(remote.length){if(cache.size>=50)cache.delete(cache.keys().next().value);cache.set(cacheKey,items)}
  showResults(items.length?'Search results':'No matches. Try a city and country.',items,input)
 }catch(e){if(version===queryVersion)showResults(local.length?'Online search unavailable · Offline city results':'Online search unavailable. Try again or open map search.',local,input)}
}
$('search-form').addEventListener('submit',e=>{e.preventDefault();$('map-query').blur();runSearch($('map-query').value)});
$('map-query').addEventListener('input',()=>{if(searchController){searchController.abort();queryVersion++}$('map-results').hidden=true});
$('map-categories').addEventListener('click',e=>{const btn=e.target.closest('[data-category]');if(!btn)return;$('map-query').value=btn.dataset.category;const centre=point(camera.x,camera.y);runSearch(btn.dataset.category,centre)});
function centerGps(){
 const fix=r.getFix();if(!fix){r.requestGps();r.toast('Allow GPS, then tap the location button again.');return}
 const use=()=>{gpsMapConsent=true;gps=fix;focus(fix,14);};
 if(online()&&!gpsMapConsent)r.confirmAction('View your location on online map?','Viewing this area shares approximate viewed map tile coordinates with OpenStreetMap. Your raw GPS fix stays on your device unless you request directions or include it in a message.','Show location',use);else use()
}
async function directions(){
 if(!selected)return;
 const origin=start||r.getFix(),destination=selected;
 if(!origin){$('map-route-status').textContent='Enable GPS or tap Set start and choose a point.';return}
 if(!online()){$('map-route-status').textContent='Offline overview has no route database. Go online for walking directions.';return}
 r.confirmAction('Find walking directions?','This sends the chosen start and destination coordinates to the public FOSSGIS routing demo. Results are approximate and not guaranteed safe or accessible.','Find route',()=>fetchRoute(origin,destination));
}
async function fetchRoute(origin,destination){
 const version=++routeVersion;routeController?.abort();routeController=new AbortController();const controller=routeController;route=null;$('map-route-status').textContent='Finding walking directions…';
 const coords=[origin,destination].map(p=>p.lon.toFixed(6)+','+p.lat.toFixed(6)).join(';');
 const timeout=setTimeout(()=>controller.abort(),13000);
 try{const res=await fetch('https://routing.openstreetmap.de/routed-foot/route/v1/driving/'+coords+'?overview=full&geometries=geojson&steps=false&generate_hints=false',{signal:controller.signal});if(!res.ok)throw Error();const j=await res.json();const a=j.routes?.[0];if(j.code!=='Ok'||!a||!Array.isArray(a.geometry?.coordinates)||a.geometry.coordinates.length<2||a.geometry.coordinates.length>50000||!a.geometry.coordinates.every(p=>p.length>=2&&Number.isFinite(p[0])&&Number.isFinite(p[1])&&Math.abs(p[0])<=180&&Math.abs(p[1])<=90)||!Number.isFinite(a.distance))throw Error();
  if(version!==routeVersion)return;
  route={points:a.geometry.coordinates};start=origin;
  const xs=route.points.map(p=>lonX(p[0])),ys=route.points.map(p=>latY(p[1]));const minX=Math.min(...xs),maxX=Math.max(...xs),minY=Math.min(...ys),maxY=Math.max(...ys),span=Math.max(maxX-minX,maxY-minY,1e-7);
  camera={x:(minX+maxX)/2,y:(minY+maxY)/2,z:clamp(Math.log2(Math.min(w,h)*.55/(256*span)),0,16.8)};const km=a.distance/1000;
  $('map-route-status').textContent=(km>=1?km.toFixed(2)+' km':Math.round(a.distance)+' m')+' · Approximate walking route. Check access and safety.';schedule()
 }catch{if(version===routeVersion){$('map-route-status').textContent='Route unavailable. Verify your destination and try again.';const a=document.createElement('a');a.className='text-link';a.textContent=' Open directions on OpenStreetMap';a.target='_blank';a.rel='noopener';a.href='https://www.openstreetmap.org/directions?engine=fossgis_osrm_foot&route='+encodeURIComponent(origin.lat+','+origin.lon+';'+destination.lat+','+destination.lon);$('map-route-status').append(a)}}finally{clearTimeout(timeout)}
}
document.addEventListener('click',e=>{
 const b=e.target.closest('[data-map]');if(!b)return;
 switch(b.dataset.map){
 case 'zoom-in':zoomAround(camera.z+1);break;case 'zoom-out':zoomAround(camera.z-1);break;
 case 'world':fitWorld();break;case 'gps':centerGps();break;
 case 'toggle':if(onlineWanted){setMode(false)}else if(!network)r.toast('Internet is unavailable');else setMode(true);break;
 case 'clear-pin':clearPin();break;
 case 'set-start':if(!selected){r.toast('Select a destination first.');break}pickingStart=true;$('map-route-status').textContent='Tap the map to choose a starting point.';break;
 case 'directions':directions();break;
 }
});
window.rescueMap={show,centerGps,updateGps(f){gps=f;schedule()},network(on){network=on;schedule()}};
})();
