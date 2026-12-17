# Regenerates web/index.html (and web/sw.js) from the single-file game source.
# Usage: python3 tools/build-web.py path/to/poop-game.html
import sys,os,glob,json
src=open(sys.argv[1],encoding='utf-8').read()
assert '__t=' not in src, 'debug hook left in source'
head='''<link rel="manifest" href="manifest.webmanifest">
<meta name="theme-color" content="#1a1030">
<script src="rb-config.js"></script>
<script src="https://www.gstatic.com/firebasejs/10.12.2/firebase-app-compat.js"></script>
<script src="https://www.gstatic.com/firebasejs/10.12.2/firebase-auth-compat.js"></script>
<script src="https://www.gstatic.com/firebasejs/10.12.2/firebase-firestore-compat.js"></script>
<script src="https://www.gstatic.com/firebasejs/10.12.2/firebase-database-compat.js"></script>
<script src="rb-net.js"></script>
<script>if('serviceWorker' in navigator&&location.protocol==='https:'&&!/androidplatform\\.net$/.test(location.hostname))addEventListener('load',()=>navigator.serviceWorker.register('sw.js').catch(()=>{}))</script>'''
old='<link rel="artifact-thumbnail" href="thumb.jpg">'
assert src.count(old)==1
out=src.replace(old,head)
root=os.path.join(os.path.dirname(__file__),'..','web')
open(os.path.join(root,'index.html'),'w',encoding='utf-8').write(out)
files=['./','index.html','rb-config.js','rb-net.js','manifest.webmanifest','icon.png','icon-192.png','icon-512.png','lib/three.min.js']+sorted('vox/'+os.path.basename(f) for f in glob.glob(os.path.join(root,'vox','*.mp3')))
import hashlib
ver=hashlib.sha1(out.encode()).hexdigest()[:8]
sw=f"""const C='roofbomber-{ver}',F={json.dumps(files)};
self.addEventListener('install',e=>{{e.waitUntil(caches.open(C).then(c=>c.addAll(F)).then(()=>self.skipWaiting()))}});
self.addEventListener('activate',e=>{{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C).map(x=>caches.delete(x)))).then(()=>self.clients.claim()))}});
self.addEventListener('fetch',e=>{{const u=new URL(e.request.url);if(e.request.method!=='GET'||u.origin!==location.origin)return;
  e.respondWith(fetch(e.request).then(r=>{{const cp=r.clone();caches.open(C).then(c=>c.put(e.request,cp));return r}}).catch(()=>caches.match(e.request)))}});
"""
open(os.path.join(root,'sw.js'),'w').write(sw)
print('web/ built, sw', ver)
