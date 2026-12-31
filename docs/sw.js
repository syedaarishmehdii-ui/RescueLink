const CACHE='rescuelink-pwa-v1';
const ASSETS=['./','./index.html','./styles.css','./app.js','./map.js','./manifest.webmanifest','./icon-192.png','./icon-512.png','./world-land.json','./world-cities.json'];
self.addEventListener('install',e=>e.waitUntil(caches.open(CACHE).then(c=>c.addAll(ASSETS)).then(()=>self.skipWaiting())));
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(k=>k.startsWith('rescuelink-pwa-')&&k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim())));
self.addEventListener('fetch',event=>{
 const req=event.request,url=new URL(req.url);
 if(req.method!=='GET'||url.origin!==self.location.origin)return;
 const scope=new URL(self.registration.scope);if(!url.pathname.startsWith(scope.pathname))return;
 const allowed=new Set(ASSETS.map(path=>new URL(path,scope).pathname));
 if(req.mode!=='navigate'&&!allowed.has(url.pathname))return;
 if(req.mode==='navigate'){event.respondWith(fetch(req).catch(()=>caches.match('./index.html')));return}
 event.respondWith(caches.match(req).then(cached=>cached||fetch(req)))
});
