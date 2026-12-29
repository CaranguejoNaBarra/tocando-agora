// Sempre busca a versão nova; usa a guardada só quando está sem internet.
const N='tocando-1';
self.addEventListener('install',()=>self.skipWaiting());
self.addEventListener('activate',e=>e.waitUntil(self.clients.claim()));
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!='GET'||u.origin!=location.origin)return;
 const chave=u.origin+u.pathname; // sem ?code= do login
 e.respondWith(fetch(chave,{cache:'no-cache'}).then(r=>{if(r.ok){const c=r.clone();e.waitUntil(caches.open(N).then(k=>k.put(chave,c)))}return r}).catch(async()=>(await caches.match(chave))||Response.error()))});
