#!/usr/bin/env python3
"""Der Ton zum Film, ganz aus Zahlen: keine Samples, keine fremde Musik, also auch keine Rechte zu klären.
python3 ton.py ziel.wav [ganz|sprechen|monat|traum|privat|satz|android|preis]"""
import json, pathlib, sys, wave
import numpy as np
SR=48000; FILM=sys.argv[2] if len(sys.argv)>2 else 'ganz'
TEMPO=json.loads((pathlib.Path(__file__).parent/'tempo.json').read_text()).get(FILM,1)   # all times below are as written, the film plays faster
START=[0,6.05,9.35,12.35,15.5,18.9,22.35,25.0,29.1]   # where the scenes begin in the whole film; 2 is writing, 7 is the end
FOLGE={'sprechen':[3,7],'monat':[4,7],'traum':[5,6,7],'privat':[6,7],'satz':[2,4,7],'android':[6,7],'preis':[8,7]}.get(FILM); MEHR=.55 if FILM=='sprechen' else 0; HAKEN=2.75
LANG=lambda i:START[i]-START[i-1]+(MEHR if i==3 else 0)
LEN=25.0 if not FOLGE else HAKEN+sum(LANG(i) for i in FOLGE); N=int(SR*LEN/TEMPO); L=np.zeros(N); R=np.zeros(N); rng=np.random.default_rng(7)
def wo(t):  # the moment of the whole film, in this film. None: that scene is not in it
    if not FOLGE or t<0: return abs(t)
    i=next(k for k in range(1,9) if t<START[k]); z=HAKEN
    for k in FOLGE:
        if k==i: return z+t-START[i-1]
        z+=LANG(k)
def put(s,t,g=1.0,pan=0.0):  # a negative time is meant for this film as it is
    t=wo(t)
    if t is None: return
    i=int(t/TEMPO*SR); s=s[:max(0,N-i)]*g; L[i:i+len(s)]+=s*np.cos((pan+1)*np.pi/4)*1.414; R[i:i+len(s)]+=s*np.sin((pan+1)*np.pi/4)*1.414
T=lambda d:np.arange(int(d*SR))/SR
def low(x,f):  # one pole, twice
    a=1-np.exp(-2*np.pi*np.asarray(f)/SR); a=np.broadcast_to(a,x.shape)
    for _ in range(2):
        y=np.empty_like(x); v=0.0
        for i,(q,k) in enumerate(zip(x,a)): v+=k*(q-v); y[i]=v
        x=y
    return x
def note(f,d,soft=.004,bright=.35,fall=3.0):  # a struck, wooden, warm tone
    t=T(d); e=(1-np.exp(-t/soft))*np.exp(-t*fall); return e*(np.sin(2*np.pi*f*t)+bright*np.exp(-t*7)*np.sin(2*np.pi*f*2.01*t)+bright*.5*np.exp(-t*16)*np.sin(2*np.pi*f*4.02*t))*np.minimum(1,(d-t)*30)
def thud(f=52,d=.8,drop=95): t=T(d); return np.sin(2*np.pi*(f*t+drop/28*(1-np.exp(-28*t))))*np.exp(-t*6.5)*(1-np.exp(-t/.0015))
def tick(f=2600,d=.05): t=T(d); return low(rng.standard_normal(len(t)),f)*np.exp(-t*110)*3
def swell(d,a=300,b=2600,peak=.8):  # air that comes and goes
    d=d/TEMPO; t=T(d)/d; e=np.where(t<peak,(t/peak)**2.4,np.maximum(0,(1-t)/(1-peak))**1.6); return low(rng.standard_normal(len(t)),a+(b-a)*e)*e*2.2
def pad(fs,d,up=.6,out=.9):
    d=d/TEMPO; up=up/TEMPO; out=out/TEMPO; t=T(d); s=sum(np.sin(2*np.pi*f*(1+q*.0016)*t+p) for f in fs for q,p in ((-1,0),(1,1.7)))/len(fs); return s*np.minimum(1,t/up)*np.minimum(1,(d-t)/out)
def hz(m): return 440*2**((m-69)/12)
# 1  the day: a pulse that gets faster and thicker, cut off by the comma
t=0.0; k=0
while t<2.50:
    put(thud(62,.22,60),t,.34); put(tick(1500+500*(k%4)),t,.30,(-.5,.5)[k%2])
    if t>.8: put(note(hz((62,65,69,65)[k%4]),.18,fall=14),t,.10+.05*t,.3*(-1)**k)
    t+=max(.095,.30-.088*t); k+=1
put(swell(2.4,200,5200,.97),.14,.17)
put(thud(44,1.3,140),2.55,1.0); put(note(hz(50),2.6,fall=1.5),2.55,.22)
put(swell(.6,300,3200,.5),3.38,.16)
# the bed from here on: D major with an added ninth, one chord a scene
bed=[(4.05,5.4,(38,50,57,62,66)),(9.2,3.5,(43,55,59,62,69)),(12.3,3.5,(35,54,57,62,66)),(15.4,3.9,(40,52,59,64,67,71)),(18.8,3.9,(43,50,59,62,66)),(22.4,2.6,(38,50,57,64,66))]
for a,d,c in bed: put(pad([hz(m) for m in c],d),a,.085,-.12); put(pad([hz(m)*1.002 for m in c],d),a+.01,.085,.12)
put(note(hz(74),1.5,fall=2.6),4.6,.20); put(note(hz(66),1.5,fall=2.6),4.62,.13)       # the comma lands behind the word
def wipe(t): put(swell(.8,220,2600,.8),t,.16); put(thud(48,.6,50),t+.66,.42)
for w in (5.35,8.62,11.95,14.85,18.2,21.65): wipe(w)
# 3  keys
n=30
for i in range(n): put(tick(1900+rng.integers(0,900),.04),6.55+i*1.75/n+rng.uniform(-.008,.008),.34*rng.uniform(.6,1),rng.uniform(-.25,.25))
# 4  a voice without words: small tones that follow the bars
for i in range(26): put(note(hz((59,62,64,66,69,71)[int(rng.integers(0,6))]),.16,.012,.15,16),9.66+i*.076,.085,rng.uniform(-.4,.4))
# 5  the month: every ring of days one step up
for i,m in enumerate((62,66,69,71,74,78)): put(note(hz(m),.9,fall=5),12.92+i*.10,.13,-.5+i*.2)
put(thud(70,.3,50),13.96,.34); put(note(hz(74),1.2,fall=3),13.96,.12)
# 6  the dreams: long, high, wide
for i,m in enumerate((76,79,83,86,83,79,88)): put(note(hz(m),2.4,.02,.1,1.7),16.15+i*.24,.055,(-.7,.7)[i%2]*.8)
# 7  the phone: four pages
for i in range(4): put(swell(.22,500,2600,.5),20.0+i*.52-.05,.10); put(thud(80,.16,40),20.0+i*.52+.13,.22)
# 8  two commas, two notes, and then nothing
put(thud(50,.7,80),22.66,.62); put(note(hz(62),2.3,fall=1.8),22.66,.26,-.3); put(thud(56,.7,80),22.91,.62); put(note(hz(69),2.2,fall=1.7),22.91,.26,.3); put(note(hz(78),1.8,.02,.1,1.9),23.35,.08)
# the hook of a short film: a word, a comma, one breath
if FOLGE:
    put(thud(60,.3,60),-.001,.4); put(note(hz(62),1.6,fall=2.2),-.001,.18,-.2); put(thud(46,.8,110),-.60,.8); put(note(hz(69),1.8,fall=2),-.60,.20,.2)
    for c in (50,57,62,66): put(pad([hz(c)],3.2),-.05,.045)
    put(swell(.8,220,2600,.8),-1.95,.16); put(thud(48,.6,50),-2.6,.42)
    if FILM=='sprechen': e=HAKEN+LANG(3); put(thud(56,.6,90),-(e-.85),.6); put(swell(.7,220,2600,.8),-(e-.7),.15)
    for i,m in enumerate((62,64,66,69)): put(thud(60+i*4,.3,70),25.47+i*.42,.5); put(note(hz(m),1.5,fall=2.2),25.47+i*.42,.2,-.4+i*.27)
    for c in (55,62,66,71): put(pad([hz(c)],2.2),26.75,.05)
    put(thud(46,.6,90),26.8,.6); put(swell(.8,220,2600,.8),28.35,.16)
# one small room around everything
def room(x):
    y=x.copy()
    for d,g in ((.0297,.22),(.0411,.19),(.0673,.15),(.1130,.11),(.1810,.07),(.2710,.045)): i=int(d*SR); y[i:]+=x[:-i]*g
    return y
o=np.stack([room(L),room(R)],1); o*=.80/np.abs(np.tanh(o*1.1)).max()*1.0; o=np.tanh(o*1.1); f=int(.35*SR); o[-f:]*=np.linspace(1,0,f)[:,None]
with wave.open(sys.argv[1],'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((o*32000).astype('<i2').tobytes())
