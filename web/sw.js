const CACHE='strobinski-v16';
const FILES=['./','./index.html','./style.css','./app.js','./dsp.js','./instruments.js','./fingerings.js','./manifest.webmanifest','./build-info.js'];

self.addEventListener('install',event=>event.waitUntil((async()=>{
  const cache=await caches.open(CACHE);
  await cache.addAll(FILES);
  await self.skipWaiting();
})()));

self.addEventListener('activate',event=>event.waitUntil((async()=>{
  const keys=await caches.keys();
  await Promise.all(keys.filter(key=>key.startsWith('strobinski-')&&key!==CACHE).map(key=>caches.delete(key)));
  await self.clients.claim();
  const clients=await self.clients.matchAll({type:'window',includeUncontrolled:true});
  await Promise.all(clients.map(client=>client.navigate(client.url)));
})()));

self.addEventListener('fetch',event=>{
  const request=event.request;
  if(request.method!=='GET')return;

  // Always check the network for the document and build stamp so users can
  // identify the deployed release instead of being trapped on cached HTML.
  const url=new URL(request.url);
  const isBuildStamp=url.pathname.endsWith('/build-info.js');
  if(request.mode==='navigate'||isBuildStamp){
    event.respondWith(fetch(request).then(response=>{
      if(response.ok){
        const copy=response.clone();
        caches.open(CACHE).then(cache=>cache.put(request,copy));
      }
      return response;
    }).catch(async()=>{
      const cached=await caches.match(request);
      if(cached)return cached;
      return caches.match('./index.html');
    }));
    return;
  }

  event.respondWith(caches.open(CACHE).then(async cache=>{
    const cached=await cache.match(request);
    if(cached)return cached;
    const response=await fetch(request);
    if(response.ok)cache.put(request,response.clone());
    return response;
  }));
});
