#!/usr/bin/env python3
"""Misst das eine Vorbild, nach dem ein Film gebaut wird, bevor man ihn baut.
python3 vorbild.py <Link oder Datei> [Name]     braucht ffmpeg und numpy, für Links dazu: pip install yt-dlp
Legt in film/vorbild/ einen Bogen mit drei Bildern je Sekunde ab und schreibt den Rhythmus hin.
Nur zum Anschauen und Messen: Bilder, Ton und Text des Vorbilds kommen nie in den eigenen Film."""
import pathlib, subprocess, sys
import numpy as np
Z=pathlib.Path(__file__).resolve().parent/'vorbild'; Z.mkdir(exist_ok=True); q=sys.argv[1]; name=sys.argv[2] if len(sys.argv)>2 else 'vorbild'
if q.startswith('http'):
    subprocess.run([sys.executable,'-m','yt_dlp','-q','--force-overwrites','-f','mp4/bestvideo+bestaudio/best','--merge-output-format','mp4','-o',str(Z/f'{name}.mp4'),q],check=True); q=str(Z/f'{name}.mp4')
roh=subprocess.run(['ffmpeg','-v','error','-i',q,'-vf','fps=30,scale=64:64','-pix_fmt','gray','-f','rawvideo','-'],capture_output=True,check=True).stdout
b=np.frombuffer(roh,np.uint8).reshape(-1,4096).astype(float); n=len(b)/30; d=np.abs(np.diff(b,axis=0)).mean(1)
w=[i for i in range(1,len(d)-1) if d[i]>8 and d[i]==d[max(0,i-6):i+7].max()]; ruhe=(d<.35); lang=k=0
for r in ruhe: k=k+1 if r else 0; lang=max(lang,k)
subprocess.run(['ffmpeg','-y','-v','error','-i',q,'-vf',f'fps=3,scale=200:-2,tile=10x{int(n*3//10)+1}','-frames:v','1',str(Z/f'{name}.jpg')],check=True)
print(f'{name}: {n:.1f} s, {len(w)} große Wechsel, im Schnitt alle {n/max(1,len(w)):.1f} s\nWechsel bei: '+' '.join(f'{i/30:.1f}' for i in w)+f'\nStillstand: {100*ruhe.mean():.0f} %, längste Pause {lang/30:.1f} s\nBogen: {Z/name}.jpg')
