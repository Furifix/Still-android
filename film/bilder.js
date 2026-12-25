// node bilder.js film format sprache ende ziel from to samples [t,t,…]   writes the frames
const fs=require('fs'),http=require('http'),path=require('path'),{chromium}=require('playwright'),[,,film,format,sprache,ende,ziel,a,b,n,list]=process.argv,root=path.join(__dirname,'..')
const T={js:'text/javascript',html:'text/html',webp:'image/webp',ttf:'font/ttf'}
http.createServer((q,r)=>fs.readFile(path.join(root,decodeURIComponent(q.url.split('?')[0])),(e,d)=>{r.writeHead(e?404:200,{'content-type':T[q.url.split('?')[0].split('.').pop()]||'text/plain'});r.end(d)})).listen(0,async function(){
  const br=await chromium.launch({args:['--use-angle='+(process.env.ANGLE||'swiftshader'),'--enable-unsafe-swiftshader','--ignore-gpu-blocklist']}),p=await br.newPage({viewport:{width:640,height:360}});p.on('pageerror',e=>{console.log('FEHLER',e.stack);process.exit(1)});p.on('console',m=>m.type()=='error'&&console.log(m.text()))
  await p.goto(`http://localhost:${this.address().port}/film/komma.html?render&film=${film}&format=${format}&sprache=${sprache}&ende=${ende}`);await p.waitForFunction('window.film?.shot',null,{timeout:60000});const [len,fps]=await p.evaluate('[film.LEN,film.FPS]');fs.mkdirSync(ziel,{recursive:true});const t0=Date.now();let k=0
  const save=async(t,f)=>{const d=await p.evaluate(([t,n])=>film.shot(t,n),[t,+n]);fs.writeFileSync(f,Buffer.from(d.split(',')[1],'base64'));k++}
  if(list)for(const t of list.split(','))await save(+t,`${ziel}/s-${(+t).toFixed(2).padStart(5,'0')}.jpg`);else for(let i=+a;i<Math.min(+b,len*fps);i++){const f=`${ziel}/${String(i).padStart(5,'0')}.jpg`;if(!fs.existsSync(f))await save(i/fps,f)}
  console.log(film,format,sprache,ende,k,'Bilder',((Date.now()-t0)/k/1000).toFixed(2),'s je Bild');await br.close();process.exit()})
