// The film of the comma. Every picture depends only on the time, so it can be rendered frame by frame.
// komma.html?format=quer|hoch&sprache=de|en&ende=laden|werbung&film=ganz|sprechen|monat|traum|privat|satz|android|preis   plays it in the browser
import {himmel} from '../homepage/quelle/traum.js'
const Q=new URLSearchParams(location.search),HOCH=Q.get('format')=='hoch',W=HOCH?1080:1920,H=HOCH?1920:1080,EN=Q.get('sprache')=='en',WERBUNG=Q.get('ende')=='werbung',FILM=Q.get('film')||'ganz'
// how much faster than written it plays, for each film; the sound reads the same file
const TEMPO=+Q.get('tempo')||(await (await fetch('tempo.json')).json())[FILM]||1
export const FPS=30;let LEN=25
const C={apricot:'#FF9C66',blau:'#23287A',weiss:'#FFFFFF',schwarz:'#000000',zitrone:'#E3EA5C',rosa:'#F7B9CB',rot:'#D43520',tinte:'#1C0A05',stein:'#6E7196',tag:'#2E3A9B',beere:'#E79AB4',creme:'#FFD9C6'}
const TX=EN?{lauf:['get up go go train emails meeting','emails lunch emails call meeting bus','shopping cooking laundry emails sleep','alarm again coffee train go go go','call back later emails meeting bus','dentist rent birthday gift emails','cooking dishes laundry tomorrow again'],setz:['Add a','comma'],schreib:'Write it',satz:['Today felt light','for the first time','in weeks'],sprich:'Or say it',rede:'Then Mia called, and we just laughed for an hour.',tage:['30 days','one picture.'],traum:['Dreamt at night','kept by morning.'],namen:['Garden','Water','Stairs','Train','House','School','Grandma'],handy:['Your phone','nobody else.'],schluss:WERBUNG?'Free. For Android.':'The journal for your phone'}
 :{lauf:['aufstehen los los bahn mails termin','mails essen mails anruf termin bus','einkaufen kochen wäsche mails schlaf','wecker schon wieder kaffee bahn los','später zurückrufen mails termin bus','zahnarzt miete geschenk mails essen','kochen abwasch wäsche morgen wieder'],setz:['Setz ein','Komma'],schreib:'Schreib',satz:['Heute war leicht','wie lange nicht'],sprich:'Oder sprich',rede:'Dann hat Mia angerufen, und wir haben eine Stunde lang nur gelacht.',tage:['30 Tage','ein Bild.'],traum:['Nachts geträumt','morgens notiert.'],namen:['Garten','Wasser','Treppe','Zug','Haus','Schule','Oma'],handy:['Dein Handy','sonst niemand.'],schluss:WERBUNG?'Kostenlos. Für Android.':'Das Tagebuch für dein Handy'}
// ---------- time
const cl=(x,a=0,b=1)=>Math.min(b,Math.max(a,x)),mix=(a,b,k)=>a+(b-a)*k,at=(t,a,b)=>cl((t-a)/(b-a))
const eo=x=>1-Math.pow(1-cl(x),4),ei=x=>Math.pow(cl(x),3),io=x=>{x=cl(x);return x<.5?8*x*x*x*x:1-Math.pow(-2*x+2,4)/2}
const spring=(t,f=2.4,d=5)=>t<=0?0:1-Math.exp(-d*t)*(Math.cos(f*2*Math.PI*t)+d/(f*2*Math.PI)*Math.sin(f*2*Math.PI*t))
const rnd=i=>{const x=Math.sin(i*127.1+311.7)*43758.5453;return x-Math.floor(x)}
// ---------- drawing
const out=document.querySelector('#film');out.width=W;out.height=H;const sub=document.createElement('canvas');sub.width=W;sub.height=H
const X=out.getContext('2d',{alpha:false}),c=sub.getContext('2d',{alpha:false,willReadFrequently:false})
const KOMMA=new Path2D('M52.4,47.2A12,12 0 1 0 39.4,59.16C39.4,64.7 37,69.2 33,72.8C44.9,69.4 52.4,59.2 52.4,47.2Z')
/** The hero. x and y are the middle of its head, r is the radius of the head. */
const komma=(x,y,r,color,turn=0,sx=1,sy=1)=>{c.save();c.translate(x,y);c.rotate(turn);c.scale(r/12*sx,r/12*sy);c.translate(-40.4,-47.2);c.fillStyle=c.strokeStyle=color;c.lineWidth=1.5;c.lineJoin='round';c.fill(KOMMA);c.stroke(KOMMA);c.restore()}
const kreis=(x,y,r,color)=>{if(r<=0)return;c.fillStyle=color;c.beginPath();c.arc(x,y,r,0,7);c.fill()}
const grund=f=>{c.fillStyle=f;c.fillRect(0,0,W,H)}
const serif=(s,w=360)=>{c.font=`${w} ${s}px News`;c.fontStretch='normal';c.letterSpacing=`${-s*.045}px`}
const eng=(s,w=640)=>{c.font=`${w} ${s}px Inst`;c.fontStretch='condensed';c.letterSpacing=`${-s*.03}px`}
const klar=(s,w=560)=>{c.font=`${w} ${s}px Inst`;c.fontStretch='normal';c.letterSpacing=`${-s*.01}px`}
const text=(s,x,y,color,align='left')=>{c.textAlign=align;c.fillStyle=color;c.fillText(s,x,y)}
/** Letters that come up from below their line one after the other, and leave upwards. */
const zeile=(s,x,y,size,color,t,gone=99,font=serif,align='left')=>{font(size);const w=c.measureText(s).width;let px=align=='center'?x-w/2:align=='right'?x-w:x
  c.save();c.beginPath();c.rect(px-size,y-size*1.02,w+size*2,size*1.36);c.clip()
  ;[...s].forEach((g,i)=>{const a=eo((t-i*.022)/.62),b=ei((t-gone-i*.012)/.34),k=c.measureText(s.slice(0,i)).width;if(a>0&&b<1)text(g,px+k,y+size*1.25*(1-a)-size*1.4*b,color)});c.restore();return {x:px,w}}
const fern=(x,y)=>Math.hypot(Math.max(x,W-x),Math.max(y,H-y))*1.03
const U=HOCH?1:1,MX=W/2,MY=H/2,RAND=HOCH?70:110
// ---------- pictures of the app
const BILD={};const lade=n=>new Promise(r=>{const i=new Image();i.onload=i.onerror=()=>r();i.src=`../docs/store/app/${EN?'en':'de'}/${n}.webp`;BILD[n]=i})
// ---------- 1  the day runs
const LT=[];{ // every letter of the running lines, measured once
}
const bau=()=>{const n=HOCH?7:4,size=HOCH?300:300,step=H/n;eng(size);for(let l=0;l<n;l++){const s=TX.lauf[l%7]+'  ',w=c.measureText(s).width;let k=0;for(const g of s){LT.push({g,l,x:c.measureText(s.slice(0,k)).width,b:c.measureText(g).width,w,y:step*(l+.5)+size*.27});k++}}LT.size=size;LT.n=n}
const STOP=2.55
const lauf=(t)=>{const run=x=>120*x+430*x*x+250*x*x*x,x=t<STOP?run(t):run(STOP)+(HOCH?70:110)*(1-Math.exp(-14*(t-STOP)))
  // the comma hits: everything near it is pushed aside, later it blows the page free
  const hit=spring(t-STOP,2.2,6),weg=ei(at(t,3.35,3.95)),kx=MX,ky=MY,R=HOCH?250:235
  eng(LT.size);LT.forEach((q,i)=>{const dir=q.l%2?1:-1,v=.72+.17*((q.l*3)%4);let p=q.x+dir*x*v;p=((p%q.w)+q.w)%q.w;for(let px=p-q.w;px<W+400;px+=q.w){if(px<-400)continue
    let gx=px+q.b/2,gy=q.y-LT.size*.27;const dx=gx-kx,dy=gy-ky,d=Math.hypot(dx,dy)||1,push=hit*R*1.25*Math.exp(-Math.pow(d/(R*1.35),2))+weg*(W+H)*.85*(1+rnd(i)*.5),turn=hit*.9*Math.exp(-Math.pow(d/(R*1.3),2))*(rnd(i)-.5)+weg*(rnd(i+9)-.5)*3
    gx+=dx/d*push;gy+=dy/d*push;if(gx<-300||gx>W+300||gy<-300||gy>H+300)continue;c.save();c.translate(gx,gy);c.rotate(turn);text(q.g,0,LT.size*.27,C.tinte,'center');c.restore()}})}
// where the comma stands behind a word
const hinter=(z,y,size)=>({x:z.x+z.w+size*.115,y:y-size*.045,r:size*.098})
// ---------- the film
let sky,last=-1
const KL=EN?.72:.60
const SETZ=HOCH?250:EN?290:246,SATZ=HOCH?150:220
const teile=[
 // 1 and 2: running, stop, "Setz ein Komma,"
 [0,6.05,t=>{grund(C.apricot);if(t<4.1)lauf(t)
   const y0=HOCH?MY-40:MY+90;serif(SETZ);let Z;
   if(HOCH){zeile(TX.setz[0],RAND,y0,SETZ,C.tinte,t-4.0);serif(SETZ);Z={x:RAND,w:c.measureText(TX.setz[1]).width};zeile(TX.setz[1],RAND,y0+SETZ*.95,SETZ,C.tinte,t-4.15)}
   else{const s=TX.setz.join(' ');const w=c.measureText(s).width+SETZ*.2;Z={x:MX-w/2,w:w-SETZ*.2};zeile(s,Z.x,y0,SETZ,C.tinte,t-4.0)}
   const ziel=hinter(Z,HOCH?y0+SETZ*.95:y0,SETZ),R=HOCH?185:175
   if(t>STOP-.28){const f=at(t,STOP-.28,STOP),go=io(at(t,3.85,4.65)),wipe=ei(at(t,5.35,6.05)),sq=t>STOP?Math.exp(-9*(t-STOP))*Math.cos(26*(t-STOP)):0
     const x=mix(MX,ziel.x,go),y=mix(mix(-R*3,MY,f*f),ziel.y,go)-Math.sin(go*Math.PI)*120,r=mix(R,ziel.r,go)
     komma(x,y,r,C.blau,(1-f)*-1.1+Math.sin(go*Math.PI)*-.5,1+sq*.28,1-sq*.28);if(wipe>0)kreis(x,y,mix(r,fern(x,y),wipe),C.blau)}}],
 // 3: write. The comma is the cursor.
 [6.05,9.35,t=>{t-=6.05;grund(C.blau);const lines=TX.satz,n=lines.join('').length,size=EN?(HOCH?132:190):SATZ,typed=Math.floor(cl((t-.5)/1.75)*n+.0001),y0=MY-(lines.length-1)*size*.5+size*.18+(HOCH?0:lines.length*22)
   zeile(TX.schreib,RAND,HOCH?330:190,HOCH?78:72,C.apricot,t-.05,2.75,klar)
   let left=typed,cx=RAND,cy=y0;serif(size);lines.forEach((s,i)=>{const k=Math.max(0,Math.min(s.length,left));left-=s.length;if(k>0||i==0){const u=s.slice(0,k);text(u,RAND,y0+i*size*1.02,C.creme);cx=RAND+c.measureText(u).width+size*.10;cy=y0+i*size*1.02}})
   const born=spring(t-.12,2,6),end=at(t,2.55,3.3),blink=typed==0||typed==n?(Math.floor(t*3.2)%2&&t<2.4?.0:1):1,r=size*.115*born;const hop=Math.abs(Math.sin(typed*1.9))*size*.02
   if(blink||end>0){komma(cx+size*.05,cy-size*.06-hop,r,C.apricot,-.12*Math.sin(typed*2.1));if(end>0)kreis(cx+size*.05,cy-size*.06,mix(r*.9,fern(cx,cy),ei(end)),C.apricot)}}],
 // 4: or say it. Bars become letters.
 [9.35,12.35,t=>{t-=9.35;grund(C.apricot);if(FILM=='ganz')zeile(TX.sprich,RAND,HOCH?330:190,HOCH?78:72,C.blau,t-.02,9,klar)
   const size=HOCH?118:150;serif(size);const words=TX.rede.split(' '),rows=[[]];let w=0;for(const o of words){const b=c.measureText(o+' ').width;if(w+b>W-RAND*2+size*.2){rows.push([]);w=0}rows.at(-1).push([o,w]);w+=b}
   const y0=MY-(rows.length-1)*size*.56+size*.35,total=TX.rede.length;let i=0;rows.forEach((row,l)=>row.forEach(([o,x])=>{[...o].forEach((g,k)=>{const px=RAND+x+c.measureText(o.slice(0,k)).width,b=c.measureText(g).width,on=t-.28-i/total*1.95,up=eo((t-.05-i*.005)/.4),open=eo(on/.3)
      const loud=(.25+.95*rnd(i*3+1))*(.62+.38*Math.sin(t*13+i*.9)),h=Math.max(size*.05,size*loud*up*(1-open));if(open<1){c.fillStyle=C.blau;c.beginPath();c.roundRect(px+b/2-size*.037,y0+l*size*1.12-size*.26-h/2,size*.075,h,size*.04);c.fill()}
      if(open>0){c.save();c.beginPath();c.rect(px-size*.2,y0+l*size*1.12-size*.26-size*.65*open,b+size*.4,size*1.3*open);c.clip();text(g,px,y0+l*size*1.12,C.tinte);c.restore()};i++});i++}))}],
 // 5: thirty days. The page was one of them all along.
 [12.35,15.5,t=>{t-=12.35;grund(C.weiss);const z=io(at(t,0,1.15)),gw=HOCH?W:W*.62,cw=gw/7,ch=HOCH?cw*1.12:H/5,gx=HOCH?0:W-gw,gy=HOCH?H-ch*5:0,home=[3,2]
   const f=[0,1,3,-1,0,4,1,-1,2,4,0,-1,2,3,1,5,-1,1,1,2,-1,1,3,-1,1,2,-1,0,-1,1,-1],col=[C.tag,C.apricot,C.zitrone,C.stein,C.rot,C.beere]
   // the camera starts inside one day
   const s0=Math.max(W/cw,H/ch)*1.02,s=Math.exp(mix(Math.log(s0),0,z)),hx=gx+(home[0]+.5)*cw,hy=gy+(home[1]+.5)*ch,cx=mix(MX,hx,z),cy=mix(MY,hy,z);c.save();c.translate(cx,cy);c.scale(s,s);c.translate(-hx,-hy)
   const weg=at(t,2.55,3.15);for(let d=0;d<31;d++){const k=d+1,q=k%7,r=Math.floor(k/7),x=gx+q*cw,y=gy+r*ch,isHome=q==home[0]&&r==home[1];if(f[d]<0&&!isHome){if(z>.5){eng(ch*.2);c.globalAlpha=at(z,.7,1);text(String(k),x+ch*.09,y+ch*.24,'#8b8482');c.globalAlpha=1}continue}
     const far=Math.hypot(q-home[0],r-home[1]),p=isHome?1:eo((t-.55-far*.10)/.42),a=isHome?C.apricot:col[f[d]];if(p<=0)continue;const m=(1-p)/2;c.fillStyle=a
     // at the end every day shrinks to a light
     const e=io(cl(weg*1.6-far*.10)),bw=mix(cw*p,ch*.42,e),bh=mix(ch*p,ch*.42,e);c.beginPath();c.roundRect(x+cw/2-bw/2-.4,y+ch/2-bh/2-.4,bw+.8,bh+.8,e*bh/2);c.fill();if(e<.2&&p>.9&&z>.6){eng(ch*.2);c.globalAlpha=at(z,.7,1)*(1-e*5);text(String(k),x+ch*.09,y+ch*.24,[0,3,4].includes(isHome?1:f[d])?'#fff':C.tinte);c.globalAlpha=1}}
   c.restore();const size=HOCH?(EN?186:200):EN?132:168,y=HOCH?430:MY-10,Z=zeile(TX.tage[0],RAND*(HOCH?1:.8),y,size,C.schwarz,t-.85);zeile(TX.tage[1],RAND*(HOCH?1:.8),y+size*.98,size,C.schwarz,t-1.0);const p=hinter(Z,y,size),k=t-1.35
   if(k>0){const g=ei(at(t,2.5,3.15)),b=k<.25?-(1-k/.25)*(1-k/.25)*0:0;komma(p.x,mix(-300,p.y,cl(k/.24)*cl(k/.24))-Math.abs(Math.sin(cl((k-.24)/.3)*Math.PI))*size*.16*(k>.24?1:0),p.r,C.schwarz,-1*(1-cl(k/.24)));if(g>0)kreis(p.x,p.y,mix(p.r,fern(p.x,p.y),g),C.schwarz)}}],
 // 6: the dreams, drawn by the same smoke as in the app
 [15.5,18.9,(t,first)=>{t-=15.5;grund(C.schwarz);const top=HOCH?500:0,bh=H-top;if(first&&sky){sky(t+3,1/30)}
   if(sky){c.save();const s=mix(1.12,1,eo(t/2.4));c.translate(MX,H*.55);c.scale(s,s);c.translate(-MX,-H*.55);c.drawImage(document.querySelector('#himmel canvas'),HOCH?0:W*.38,top,HOCH?W:W*.62,bh);klar(HOCH?38:34,600);sky.lights.forEach((o,i)=>{c.globalAlpha=at(t,.7+i*.08,1.1+i*.08);text(TX.namen[i],(HOCH?0:W*.38)+o.x,top+o.y+o.r+(HOCH?48:44),'#FFF4EB','center');c.globalAlpha=1});c.restore()}
   const size=HOCH?142:94,x=HOCH?RAND:RAND*.8,y=HOCH?310:MY-size*.2,Z=zeile(TX.traum[0],x,y,size,'#FFF4EB',t-.25);zeile(TX.traum[1],x,y+size*1.02,size,'#FFF4EB',t-.4);const p=hinter(Z,y,size),k=spring(t-.8,2.2,6),g=ei(at(t,2.7,3.4));komma(p.x,p.y,p.r*k,C.zitrone,(1-k)*-1);if(g>0)kreis(p.x,p.y,mix(p.r,fern(p.x,p.y),g),C.zitrone)}],
 // 7: the phone, with the real app in it
 [18.9,22.35,t=>{t-=18.9;grund(C.zitrone);const ph=HOCH?1130:930,pw=ph*1080/2337,in_=spring(t-.05,1.6,5.5),names=['heute','schreiben','kalender','traeume','lesen'],turn=(1-in_)*.5+Math.sin(t*1.1)*.022
   c.save();c.translate(MX,HOCH?H*.53:MY+mix(H,0,in_));if(HOCH)c.translate(0,mix(H,0,in_));c.rotate(turn);c.fillStyle='#000';c.beginPath();c.roundRect(-pw/2-13,-ph/2-13,pw+26,ph+26,74);c.fill();c.beginPath();c.roundRect(-pw/2,-ph/2,pw,ph,62);c.clip()
   const s=cl((t-.75)/.52,0,names.length-1),i=Math.floor(s),k=io((s-i-.42)/.58);[i,i+1].forEach((j,q)=>{const b=BILD[names[j]];if(b?.width)c.drawImage(b,-pw/2,-ph/2+(q-k)*ph,pw,ph)});c.restore()
   const size=HOCH?176:172;if(HOCH){const Z=zeile(TX.handy[0],MX-size*.1,300,size,'#10150A',t-.35,99,serif,'center');zeile(TX.handy[1],MX,H-130,size*.94,'#10150A',t-.6,99,serif,'center');schluss(Z,300)}
   else{const y=MY+50,Z=zeile(TX.handy[0],MX-pw/2-100,y,size*KL,'#10150A',t-.35,99,serif,'right');zeile(TX.handy[1],MX+pw/2+70,y,size*KL,'#10150A',t-.6);schluss(Z,y,KL)}
   function schluss(Z,y,f=1){const p=hinter(Z,y,size*f),k=spring(t-.75,2.2,6),g=ei(at(t,2.75,3.45));komma(p.x,p.y,p.r*k,C.schwarz,(1-k)*-1);if(g>0)kreis(p.x,p.y,mix(p.r,fern(p.x,p.y),g),C.schwarz)}}],
 // 8: two commas, the sign of the app
 [22.35,LEN,t=>{t-=22.35;grund(C.schwarz);const R=HOCH?120:105,go=io(at(t,.75,1.35)),size=HOCH?300:290;serif(size);const w=c.measureText('Still').width,gap=R*2.35,all=gap+R*2+R*.9+w,x0=HOCH?MX-gap/2:mix(MX-gap/2,MX-all/2+R,go),y=HOCH?mix(MY-R*.4,MY-330,go):MY-R*.35
   ;[[0,'#8F8BFF',.05],[1,C.apricot,.3]].forEach(([i,f,b])=>{const k=t-b;if(k<0)return;const d=cl(k/.26),hop=k>.26?Math.abs(Math.sin(cl((k-.26)/.32)*Math.PI))*R*.5:0,sq=k>.26?Math.exp(-11*(k-.26))*Math.cos(28*(k-.26)):0;komma(x0+i*gap,mix(-R*3,y,d*d)-hop,R,f,(1-d)*-1.2,1+sq*.25,1-sq*.25)})
   if(HOCH){zeile('Still',MX,MY+190,size,'#FFF4EB',t-.95,99,serif,'center');zeile(TX.schluss,MX,MY+340,62,'#FFF4EB',t-1.25,99,klar,'center')}
   else{zeile('Still',x0+gap+R*1.9,MY+size*.27,size,'#FFF4EB',t-.95);zeile(TX.schluss,MX,H-150,52,'#FFF4EB',t-1.25,99,klar,'center')}}]]
// ---------- short films: a line that hooks, one scene, the sign. [ground, ink, comma, words, scenes]
const HAKEN=EN?{sprechen:['Too tired|to type','just talk.'],monat:['How was|November','do you|remember?'],traum:['Dreamt|at seven','gone|by eight.'],privat:['No account','no ads.'],satz:['Not a novel','one|sentence.'],android:['Nice apps|come to|iPhone first','not this|time.'],preis:['Zero cost','so what|do I get?']}:{sprechen:['Zu müde|zum Tippen','dann sprich.'],monat:['Wie war dein|November','weißt du|es noch?'],traum:['Um sieben|geträumt','um acht|vergessen.'],privat:['Kein Konto','keine|Werbung.'],satz:['Kein Roman','ein Satz.'],android:['Schönes|kommt zuerst|fürs iPhone','diesmal|nicht.'],preis:['Null Euro','und was|kriege ich?']}
const KURZ={sprechen:['blau','creme','apricot',[2,6]],monat:['blau','creme','apricot',[3,6]],traum:['weiss','schwarz','schwarz',[4,5,6]],privat:['apricot','tinte','zitrone',[5,6]],satz:['weiss','schwarz','blau',[1,3,6]],android:['schwarz','creme','zitrone',[5,6]],preis:['zitrone','tinte','blau',[7,6]]}[FILM]
if(KURZ){const [g,ink,k,folge]=KURZ,[a,b]=HAKEN[FILM],D=2.75
  const teil=x=>HOCH?x.split('|'):[x.replace('|',' ')],A=teil(a),B=teil(b),alle=[...A,...B]
  const haken=t=>{grund(C[g]);let size=HOCH?230:210;serif(size);const w=Math.max(...alle.map((x,i)=>c.measureText(x).width+(i==A.length-1?size*.25:0)));size*=Math.min(1,(W-RAND*2)/w);const y0=MY-(alle.length-1)*size*.51+size*.25,yk=y0+(A.length-1)*size*1.02
    // the first words are there from the first picture on
    let Z;alle.forEach((x,i)=>{const q=zeile(x,RAND,y0+i*size*1.02,size,C[ink],i<A.length?t+.9-i*.08:t-.62-(i-A.length)*.1);if(i==A.length-1)Z=q});const p=hinter(Z,yk,size),q=at(t,.34,.6),e=ei(at(t,2.05,D));if(q>0)komma(p.x,mix(-300,p.y,q*q)-(q==1?Math.abs(Math.sin(at(t,.6,.92)*Math.PI))*size*.16:0),p.r,C[k],-1*(1-q));if(e>0)kreis(p.x,p.y,mix(p.r,fern(p.x,p.y),e),C[k])}
  // speaking ends without a comma of its own, so one falls in and takes the picture
  const zu=(f,len)=>u=>{f(u);const t=u-len;const q=at(t,-1.15,-.85),e=ei(at(t,-.62,0)),x=MX,y=H*(HOCH?.74:.82),r=HOCH?90:76;if(q>0)komma(x,mix(-300,y,q*q),r,C.schwarz,-1*(1-q));if(e>0)kreis(x,y,mix(r,fern(x,y),e),C.schwarz)}
  // what is free, one comma after the other, and what will not be
  teile[7]=[25,29.1,t=>{t-=25;grund(C.blau);const L=EN?['Writing','Speaking','Calendar','Dreams']:['Schreiben','Sprechen','Kalender','Träume'],size=HOCH?208:158,y0=HOCH?MY-size*1.75:MY-size*1.2,e=ei(at(t,3.45,4.1));let q
    L.forEach((x,i)=>{const b=.05+i*.42,y=y0+i*size*1.06,Z=zeile(x,RAND,y,size,C.creme,t-b);q=hinter(Z,y,size);const k=at(t,b+.22,b+.42);if(k>0&&(i<3||e==0))komma(q.x,mix(q.y-size*1.5,q.y,k*k)-(k==1?Math.abs(Math.sin(at(t,b+.42,b+.68)*Math.PI))*size*.13:0),q.r,C.apricot,-(1-k))})
    zeile(EN?'all free.':'alles frei.',RAND,y0+4*size*1.06,size,C.apricot,t-1.75)
    const K=EN?['Only AI will be a subscription','later: Still Pro.']:['Nur KI kommt später','als Abo: Still Pro.'];K.forEach((x,i)=>zeile(x,RAND,y0+4*size*1.06+(HOCH?170:110)+i*(HOCH?72:56),HOCH?56:44,C.creme,t-2.2-i*.08,99,klar))
    if(e>0)kreis(q.x,q.y,mix(q.r,fern(q.x,q.y),e),C.schwarz)}]
  let z=D;const neu=[[0,D,haken]];for(const i of folge){const [a0,b0,f]=teile[i],d=b0-a0+(FILM=='sprechen'&&i==2?.55:0),o=z,h=FILM=='sprechen'&&i==2?zu(f,b0+.55):f;neu.push([o,o+d,(t,first)=>h(t-o+a0,first)]);z+=d}teile.splice(0,teile.length,...neu);LEN=z}
/** One picture: n moments of an open shutter laid over each other. */
export const bild=(t,n=8,open=.5)=>{t*=TEMPO;const first=teile.findIndex(([a,b])=>t>=a&&t<b);for(let i=0;i<n;i++){const u=Math.min(LEN-.0001,t+(i+.5)/n*open/FPS*TEMPO),k=teile.findIndex(([a,b])=>u>=a&&u<b);c.save();c.textBaseline='alphabetic';teile[k][2](u,i==0||k!=first);c.restore();X.globalAlpha=1/(i+1);X.drawImage(sub,0,0)}X.globalAlpha=1}
const start=async()=>{await Promise.all([...document.fonts].map(f=>f.load()));c.textBaseline='alphabetic';bau();await Promise.all(['heute','schreiben','kalender','traeume','lesen'].map(lade))
  const box=document.querySelector('#himmel');box.style.width=(HOCH?W:W*.62)+'px';box.style.height=(HOCH?H-500:H)+'px'
  const k=await (await fetch('../app/src/main/java/shop/realitaetcheck/still/Nebula.kt')).text();let s=k.split('NEBULA_SHADER = """')[1].split('"""')[0].replace(/\bfloat([234])\b/g,'vec$1').replace('half4 main(','vec4 rauch(').replace(/\bhalf([234])\b/g,'vec$1')+'\nvoid main() { farbe = rauch(vec2(gl_FragCoord.x,ext.y-gl_FragCoord.y)); }'
  sky=himmel(box,'#version 300 es\nprecision highp float;precision highp int;out vec4 farbe;\n'+s,{calm:false,time:undefined});if(!sky)throw new Error('Der Rauch aus Nebula.kt lässt sich hier nicht zeichnen');sky(0,.001)
  window.film={bild,LEN:LEN/TEMPO,FPS,shot:(t,n)=>{bild(t,n);return out.toDataURL('image/jpeg',.95)}};if(!Q.has('render')){const t0=performance.now(),go=n=>{bild(((n-t0)/1000)%(LEN/TEMPO),1);requestAnimationFrame(go)};requestAnimationFrame(go)}}
start()
