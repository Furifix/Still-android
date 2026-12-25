// node docs/store/bau/bauen.js   baut alle Bilder nach docs/store/bilder/  (braucht playwright und Chromium)
const fs=require('fs'),http=require('http'),path=require('path'),{chromium}=require('playwright'),root=path.join(__dirname,'../../..'),aus=path.join(__dirname,'../bilder')
const M={js:'text/javascript',html:'text/html',webp:'image/webp',ttf:'font/ttf',json:'application/json'}
http.createServer((q,r)=>fs.readFile(path.join(root,decodeURIComponent(q.url.split('?')[0])),(e,d)=>{r.writeHead(e?404:200,{'content-type':M[q.url.split('?')[0].split('.').pop()]||'text/plain'});r.end(d)})).listen(0,async function(){
 const br=await chromium.launch(),los=[]
 for(const l of ['de','en']){los.push([l,'feature',0,1024,500,`google/${l}/feature.jpg`]);for(let n=0;n<6;n++){los.push([l,'telefon',n,1080,1920,`google/${l}/telefon-${n+1}.jpg`]);los.push([l,'telefon',n,1320,2868,`apple-entwurf/${l}/iphone-${n+1}.jpg`])}for(let n=0;n<4;n++)los.push([l,'tablet',n,1920,1080,`google/${l}/tablet-${n+1}.jpg`])}
 await Promise.all([0,1,2].map(async()=>{let o;while(o=los.pop()){const [l,art,n,w,h,f]=o,p=await br.newPage({viewport:{width:w,height:h}});p.on('pageerror',e=>{console.log(f,e.message);process.exitCode=1});await p.goto(`http://localhost:${this.address().port}/docs/store/bau/seite.html?l=${l}&art=${art}&n=${n}`);await p.waitForFunction('window.fertig',null,{timeout:20000});fs.mkdirSync(path.dirname(path.join(aus,f)),{recursive:true});await p.screenshot({path:path.join(aus,f),type:'jpeg',quality:93});await p.close()}}))
 await br.close();process.exit()})
