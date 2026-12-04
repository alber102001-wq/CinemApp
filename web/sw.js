const C='cinemapp-v8',X='cinemapp-ext-v1';
const SHELL=['./','index.html','manifest.json','icon-192.png','icon-512.png'];
const EXT=['fonts.googleapis.com','fonts.gstatic.com','image.tmdb.org'];
self.addEventListener('install',e=>{self.skipWaiting();e.waitUntil(caches.open(C).then(c=>c.addAll(SHELL)).catch(()=>{}))});
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C&&x!==X).map(x=>caches.delete(x)))).then(()=>clients.claim())));
self.addEventListener('fetch',e=>{const r=e.request;if(r.method!=='GET')return;const u=new URL(r.url);
 if(u.origin===location.origin)e.respondWith(netFirst(r));
 else if(EXT.includes(u.host))e.respondWith(extFetch(r,u.host==='fonts.googleapis.com'))});
async function netFirst(r){try{const res=await Promise.race([fetch(r),new Promise((_,j)=>setTimeout(j,3000))]);if(res&&res.ok){const cp=res.clone();caches.open(C).then(c=>c.put(r,cp))}return res}catch(e){return(await caches.match(r))||(await caches.match('index.html'))||Response.error()}}
async function extFetch(r,revalidate){const c=await caches.open(X),m=await c.match(r);
 const net=fetch(r).then(res=>{if(res&&(res.ok||res.type==='opaque'))c.put(r,res.clone());return res}).catch(()=>null);
 if(m)return m;const res=await net;return res||Response.error()}
