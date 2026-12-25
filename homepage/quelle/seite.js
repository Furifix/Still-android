import {himmel} from './traum.js'
const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)],cl=(x,a=0,b=1)=>Math.min(b,Math.max(a,x))
const Q=new URLSearchParams(location.search),calm=matchMedia('(prefers-reduced-motion: reduce)').matches,root=document.documentElement,D=JSON.parse($('#daten').textContent)
root.classList.add('js');if(calm)root.classList.add('calm')

// The opening: the sentence goes on, and the page takes the colour of the day.
const field=$('#satz'),hero=$('#auftakt'),say=$('#stimmung');let own=false,shown=''
const paint=m=>{if(m==shown)return;shown=m;hero.dataset.mood=m;say.textContent=D.moods[m];$('meta[name=theme-color]').content=getComputedStyle(hero).backgroundColor}
const read=t=>{t=' '+t.toLowerCase()+' ';const hit={}
  for(const [m,l] of Object.entries(D.words))for(const w of l){const i=t.indexOf(w);if(i>=0&&/[^a-zäöüß]/.test(t[i-1])&&!/(nicht|kein|keine|nie|not|no|never)\s+(so\s+|sehr\s+|very\s+)?$/.test(t.slice(0,i)))hit[m]=(hit[m]||0)+1}
  const a=Object.entries(hit).sort((x,y)=>y[1]-x[1]);if(!a.length)return null
  const up=['leicht','wach','ruhig'];return a.some(x=>up.includes(x[0]))&&a.some(x=>!up.includes(x[0]))?'gemischt':a[0][0]}
const grow=()=>{field.style.height='auto';field.style.height=field.scrollHeight+'px'}
field.addEventListener('focus',()=>{if(!own){own=true;field.value='';grow()}})
field.addEventListener('input',()=>{own=true;grow();const m=read(field.value);if(m)paint(m)})
field.addEventListener('keydown',e=>{if(e.key=='Enter'){e.preventDefault();field.blur()}})
const wait=t=>new Promise(r=>setTimeout(r,t))
const talk=async()=>{
  if(calm||Q.has('day')){const k=D.days[+Q.get('day')||0];field.value=k[1];grow();paint(k[0]);return}
  for(let i=0;!own;i=(i+1)%D.days.length){const [m,t]=D.days[i]
    for(let k=1;k<=t.length&&!own;k++){field.value=t.slice(0,k);grow();if(k==Math.ceil(t.length*.7))paint(m);await wait(/[,. ]/.test(t[k-1])?120:44+Math.random()*50)}
    await wait(2300);for(let k=t.length;k>=0&&!own;k-=2){field.value=t.slice(0,k);grow();await wait(16)}await wait(260)}}
document.fonts.ready.then(()=>{grow();talk()});addEventListener('resize',grow)

// The comma of every heading grows into the colour that comes next.
const parts=$$('[data-next]').map(e=>({e,comma:$('.k',e),wipe:$('.wipe',e)})),lands=$$('.k')
// A part taller than the screen stops at its lower edge, so everything in it is seen first.
const tall=new ResizeObserver(l=>{for(const e of l)e.target.style.setProperty('--h',e.target.offsetHeight+'px');scroll()});parts.forEach(p=>tall.observe($('.in',p.e)))
const voice=$('#stimme'),letters=voice?$$('i',voice):[]
const scroll=()=>{const h=innerHeight,w=innerWidth
  if(!calm)for(const p of parts){const r=p.e.getBoundingClientRect(),k=cl((1-(r.bottom-h)/h)/.56)
    if(k<=0||r.bottom<0){p.wipe.style.clipPath='circle(0)';continue}
    const c=p.comma.firstElementChild.getBoundingClientRect(),s=p.wipe.getBoundingClientRect(),x=c.left+c.width*.5,y=c.top+c.height*.3-s.top,far=Math.hypot(Math.max(x,w-x),Math.max(y,h-y))
    p.wipe.style.clipPath=`circle(${c.width*.38*cl(k*6)+k*k*k*far*1.02}px at ${x}px ${y}px)`}
  if(voice){const r=voice.getBoundingClientRect(),k=calm?2:cl((h*.86-r.top)/(h*.62))*1.25;letters.forEach((e,i)=>e.classList.toggle('w',i/letters.length<k-.08))}}
addEventListener('scroll',scroll,{passive:true});addEventListener('resize',scroll);scroll()
if(calm)lands.forEach(e=>e.classList.add('da'))
else{const eye=new IntersectionObserver(l=>l.forEach(e=>{if(e.isIntersecting){e.target.classList.add('da');eye.unobserve(e.target)}}),{rootMargin:'0px 0px -14% 0px'});lands.forEach(e=>eye.observe(e))}

// The month: a day opens its sentence.
const days=$$('#monat button'),line=$('#tag-text')
days.forEach(b=>b.addEventListener('click',()=>{const on=b.getAttribute('aria-pressed')=='true';days.forEach(d=>d.setAttribute('aria-pressed',false));b.setAttribute('aria-pressed',!on);line.textContent=on?line.dataset.all:b.dataset.say}))

// Dreams are only drawn while they can be seen.
const box=$('#himmel'),sky=box&&himmel(box,$('#rauch').textContent,{calm,time:Q.has('s')?+Q.get('s'):undefined})
if(!sky)root.classList.add('flach')
else{let seen=false,last=0,run=false
  const go=n=>{if(!seen||document.hidden){run=false;return}const dt=Math.min(.1,(n-last)/1000);last=n;sky(n/1000,dt);if(calm)run=false;else requestAnimationFrame(go)}
  const begin=()=>{if(seen&&!run){run=true;last=performance.now();requestAnimationFrame(go)}}
  new IntersectionObserver(([e])=>{seen=e.isIntersecting;begin()}).observe(box);document.addEventListener('visibilitychange',begin);if(calm)box.addEventListener('click',begin)}
