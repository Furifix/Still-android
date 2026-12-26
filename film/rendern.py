#!/usr/bin/env python3
"""Rendert den Kommafilm. Einmal vorbereiten: npm i playwright && npx playwright install chromium, dazu ffmpeg und numpy.
python3 rendern.py                 alles nach film/fertig/
python3 rendern.py ganz-quer-de    nur einen Film: <film>-<format>-<sprache>
                                   Film: ganz sprechen monat traum privat satz android preis, Format: quer hoch, Sprache: de en
Mit Grafikkarte schneller: ANGLE=d3d11 (Windows), metal (Mac), gl (Linux)"""
import json, os, pathlib, subprocess, sys, wave
H=pathlib.Path(__file__).resolve().parent; Z=H/'fertig'; Z.mkdir(exist_ok=True); FPS=30
ALLE=['ganz-quer-de','ganz-quer-en','ganz-hoch-de','ganz-hoch-en']+[f'{f}-hoch-{s}' for f in ('sprechen','monat','traum','privat','satz','android','preis') for s in ('de','en')]
kerne=max(1,min(4,(os.cpu_count() or 2)-1)); proben=os.environ.get('PROBEN','16'); tempo=json.loads((H/'tempo.json').read_text())
for name in sys.argv[1:] or ALLE:
    film,format,sprache=name.split('-'); b=H/'bilder'/f'{name}-x{tempo.get(film,1)}'; b.mkdir(parents=True,exist_ok=True); ton=b/'ton.wav'
    subprocess.run([sys.executable,H/'ton.py',ton,film],check=True)
    with wave.open(str(ton)) as w: n=round(w.getnframes()/w.getframerate()*FPS)
    teil=[n*i//kerne for i in range(kerne+1)]
    laufe=[subprocess.Popen(['node',str(H/'bilder.js'),film,format,sprache,'laden' if format=='quer' else 'werbung',str(b),str(teil[i]),str(teil[i+1]),proben],stdout=subprocess.DEVNULL) for i in range(kerne)]
    if any([p.wait() for p in laufe]): sys.exit(f'{name}: ein Bild ist nicht fertig geworden. Einfach noch einmal starten, fertige Bilder bleiben.')
    fehlt=[i for i in range(n) if not (b/f'{i:05d}.jpg').exists()]
    if fehlt: sys.exit(f'{name}: {len(fehlt)} Bilder fehlen. Einfach noch einmal starten, fertige Bilder bleiben.')
    ziel=Z/f'still-{name}.mp4'
    subprocess.run(['ffmpeg','-y','-loglevel','error','-framerate',str(FPS),'-i',str(b/'%05d.jpg'),'-i',str(ton),'-vf','scale=out_color_matrix=bt709:out_range=tv,format=yuv420p','-c:v','libx264','-preset','slow','-crf','15','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-c:a','aac','-b:a','256k','-shortest','-movflags','+faststart',str(ziel)],check=True)
    print('fertig',ziel,flush=True)
