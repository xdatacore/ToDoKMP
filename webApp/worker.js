/* global self, caches */
const cacheName = 'todokmp-__VERSION__';
const urls = new Set(__ASSETS__.map(path => new URL(path,self.registration.scope).href));
self.addEventListener('install', event => {
  event.waitUntil(caches.open(cacheName).then(cache => cache.addAll([...urls])));
});
self.addEventListener('activate',event => {
  event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(key => key.startsWith('todokmp-') && key!==cacheName).map(key=>caches.delete(key)))));
});
self.addEventListener('fetch',event=>{
  const req=event.request;
  if(req.method!=='GET') return;
  const scope = new URL(self.registration.scope);
  const url = new URL(req.url);
  if(url.origin!==scope.origin) return;
  if(req.mode==='navigate' && url.pathname===scope.pathname){
    event.respondWith(fetch(req).catch(()=>caches.open(cacheName).then(cache=>cache.match(new URL('index.html',scope).href))));
  } else if(urls.has(req.url)){
    event.respondWith(caches.open(cacheName).then(async cache=>(await cache.match(req)) || fetch(req)));
  }
});
