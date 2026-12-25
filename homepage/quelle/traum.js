// The sky of dreams. The shader is the one from the app: bauen.py takes it out of Nebula.kt, so page and app always show the same smoke.
const PAL={ruhig:[0x040818,0x16245C,0x3E3E8C,0x8F63A8,0xE8A6BC],leicht:[0x170A10,0x5A2A48,0xB5546A,0xEE8F68,0xFFC79B],wach:[0x03110F,0x0C4038,0x2C7A62,0xA9B050,0xFFE48A],schwer:[0x05070F,0x141C3A,0x2A2F5C,0x4E4F80,0x8C88B0],unruhig:[0x14030C,0x4A0C3A,0x9A1440,0xE0452E,0xFFA24F],gemischt:[0x0C0618,0x33225C,0x7A3A78,0xD26A78,0xFFB59A]}
const lab=h=>{const c=s=>Math.pow(((h>>s)&255)/255,2.2),r=c(16),g=c(8),b=c(0),l=Math.cbrt(.4122*r+.5363*g+.0514*b),m=Math.cbrt(.2119*r+.6807*g+.1074*b),s=Math.cbrt(.0883*r+.2817*g+.6299*b);return [.2105*l+.7936*m-.0041*s,1.978*l-2.4286*m+.4506*s,.0259*l+.7828*m-.8087*s]}
const cl=(x,a=0,b=1)=>Math.min(b,Math.max(a,x)),eo=x=>1-Math.pow(1-cl(x),4)
// motif: colour, place on a wide and on a tall screen, size
const M=[['leicht',.33,.27,.30,.17,1.0],['unruhig',.58,.40,.70,.30,.94],['ruhig',.86,.22,.84,.10,.58],['schwer',.30,.74,.20,.64,.66],['wach',.56,.80,.62,.74,.76],['gemischt',.82,.66,.86,.55,.62],['leicht',.12,.46,.12,.38,.52]]
// night: place on a wide and on a tall screen, the motifs in it
const N=[[.46,.15,.55,.12,[0,1,2]],[.42,.56,.42,.42,[0,3,4]],[.71,.55,.80,.42,[1,5]],[.20,.62,.13,.52,[0,6,3]],[.70,.80,.80,.70,[4,5]],[.94,.44,.94,.33,[2,5]]]

export function himmel(box,shader,{calm,time}){
  const canvas=box.querySelector('canvas'),names=[...box.querySelectorAll('button')],say=document.querySelector('#traum-text')
  const G=canvas.getContext('webgl2',{antialias:false,alpha:false});if(!G)return null
  const p=G.createProgram()
  for(const [t,s] of [[G.VERTEX_SHADER,'#version 300 es\nvoid main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(p*2.-1.,0.,1.);}'],[G.FRAGMENT_SHADER,shader]]){
    const o=G.createShader(t);G.shaderSource(o,s);G.compileShader(o);if(!G.getShaderParameter(o,G.COMPILE_STATUS))console.warn(G.getShaderInfoLog(o));G.attachShader(p,o)}
  G.linkProgram(p);if(!G.getProgramParameter(p,G.LINK_STATUS))return null
  G.useProgram(p);G.bindVertexArray(G.createVertexArray())
  const at={},u=n=>at[n]??(at[n]=G.getUniformLocation(p,n))
  const lights=M.map(()=>({lit:1,x:0,y:0,r:0,w:0}));let pick=-1,born=null,slow=0,scale=1,W=0,H=0
  names.forEach((b,i)=>b.addEventListener('click',()=>{pick=pick==i?-1:i;names.forEach((n,k)=>n.setAttribute('aria-pressed',k==pick));say.textContent=pick<0?say.dataset.all:b.dataset.say}))
  const L=M.map(m=>PAL[m[0]].map(lab)),pack=k=>new Float32Array(L.flatMap(l=>l[k]))
  const draw=(now,dt)=>{
    const w=box.clientWidth,h=box.clientHeight,tall=h>w*1.05,d=Math.min(devicePixelRatio||1,1.6)*scale
    if(W!=Math.round(w*d)||H!=Math.round(h*d)){W=canvas.width=Math.round(w*d);H=canvas.height=Math.round(h*d);lights.forEach((o,i)=>o.w=names[i].offsetWidth/2)}
    if(born==null)born=now
    const age=calm||time!=null?9:now-born,q=Math.min(w*(tall?.17:.098),h*(tall?.10:.145)),unit=d*cl(q/42,.8,3.2)
    M.forEach((m,i)=>{const o=lights[i],near=pick<0||i==pick||N.some(n=>n[4].includes(pick)&&n[4].includes(i))
      o.lit+=((near?1:0)-o.lit)*(calm?1:cl(dt*5));o.x=(tall?m[3]:m[1])*w+(calm?0:Math.sin(now*.35+i*1.7)*5);o.y=(tall?m[4]:m[2])*h+(calm?0:Math.cos(now*.28+i*2.3)*4);o.r=q*m[5]*(i==pick?1.1:1)
      names[i].style.transform=`translate(${o.x}px,${o.y+o.r+4}px) translate(-50%,0)`;names[i].style.opacity=eo(age/1.2-i*.12)*(.4+.6*o.lit)})
    const way=new Float32Array(112),end=new Float32Array(112),A=new Float32Array(84),B=new Float32Array(84);let n=0
    N.forEach((s,k)=>{const x=(tall?s[2]:s[0])*w+(calm?0:Math.sin(now*.3+k*2)*4),y=(tall?s[3]:s[1])*h+(calm?0:Math.cos(now*.26+k*3)*4)
      s[4].forEach((i,j)=>{const o=lights[i],l=Math.hypot(x-o.x,y-o.y),c=Math.min(.9,o.r*.86/l),fx=o.x+(x-o.x)*c,fy=o.y+(y-o.y)*c,side=(k+i)%2?-.16:.16,on=pick<0?.86:s[4].includes(pick)?(i==pick?1.15:.75):.06
        way.set([fx*d,fy*d,((fx+x)/2-(y-fy)*side)*d,((fy+y)/2+(x-fx)*side)*d],n*4);end.set([x*d,y*d,on,cl((age-.5-k*.12)/2.2)*1.14],n*4)
        A.set(L[i][3],n*3);B.set(L[s[4][(j+1)%s[4].length]][3],n*3);n++})})
    G.viewport(0,0,W,H);G.uniform2f(u('ext'),W,H);G.uniform1f(u('density'),unit);G.uniform1f(u('T'),calm?4:time??now%4000);G.uniform1f(u('grain'),.2);G.uniform1f(u('day'),0);G.uniform3f(u('paper'),0,0,0)
    G.uniform4fv(u('orb'),new Float32Array(lights.flatMap((o,i)=>[o.x*d,o.y*d,o.r*d,eo(age/1.4-i*.1)])));G.uniform1fv(u('lit'),new Float32Array(lights.map(o=>o.lit)));G.uniform1fv(u('name'),new Float32Array(lights.map(o=>o.w*d)))
    G.uniform3fv(u('deep'),pack(1));G.uniform3fv(u('mid'),pack(2));G.uniform3fv(u('warm'),pack(3));G.uniform3fv(u('high'),pack(4))
    G.uniform4fv(u('way'),way);G.uniform4fv(u('end'),end);G.uniform3fv(u('dyeA'),A);G.uniform3fv(u('dyeB'),B);G.drawArrays(G.TRIANGLES,0,3)
    // a device that cannot keep up gets fewer pixels, not fewer pictures
    if(!calm){slow=dt>.026?slow+1:Math.max(0,slow-.5);if(slow>40&&scale>.5){slow=-120;scale*=.8}}
  }
  draw.lights=lights;return draw
}
