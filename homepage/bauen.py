#!/usr/bin/env python3
"""Baut die Homepage nach homepage/web/. Braucht Python mit fonttools, brotli, pillow und einmalig `npm i esbuild`.
Aufruf: python3 bauen.py   (der Ordner web/ kann danach auf jeden Webspace)"""
import html, json, pathlib, re, shutil, subprocess, sys
from PIL import Image
HIER=pathlib.Path(__file__).parent; REPO=HIER.parent; ZIEL=HIER/'web'
NAME='Still'                                            # ein neuer Name wird nur hier geändert
ADRESSE='https://furifix.github.io/Still-android/'      # die spätere Webadresse, wichtig für Google
LADEN='https://github.com/Furifix/Still-android/releases' # später der Link in den Play Store
CODE='https://github.com/Furifix/Still-android'
ANBIETER=dict(l.split('=',1) for l in (REPO/'legal/anbieter.properties').read_text().splitlines() if '=' in l and l[0]!='#')
KONTAKT=ANBIETER['email']                               # E-Mail für das Impressum und die Frage nach dem iPhone
def gefuellt(s): return s.replace('[NAME]',ANBIETER['name'] or '[NAME]').replace('[ANSCHRIFT]',ANBIETER['anschrift'] or '[ANSCHRIFT]').replace('[ADDRESS]',ANBIETER['anschrift'] or '[ADDRESS]').replace('[E-MAIL]',KONTAKT or '[E-MAIL]')
def recht(n): return (REPO/'legal'/n).read_text()

DE=dict(lang='de',other='en',otherName='English',home='',otherHome='en/',datum='Dezember',
 title=f'{NAME}: Tagebuch, das auf deinem Handy bleibt',desc=f'{NAME} ist ein kostenloses, privates Tagebuch für Android. Schreiben oder sprechen, Stimmung als Farbe, Traumtagebuch, verschlüsselt und ohne Konto.',
 h1='Heute war,',field='Wie war dein Tag? Ein Satz genügt',get='Für Android laden',nav=[('monat','Tagebuch'),('traeume','Träume'),('privat','Privatsphäre')],
 lead=f'{NAME} ist ein Tagebuch für dein Handy. Du schreibst oder sprichst einen Satz, und der Tag bekommt die Farbe seiner Stimmung. Probier es: Tippe oben hinein.',free='Kostenlos, ohne Konto, ohne Werbung.',
 days=[('leicht','leicht wie lange nicht.'),('unruhig','zu laut und zu viel.'),('ruhig','ruhig. Tee und Regen.'),('schwer','schwer. Ich war müde.'),('wach','neu. Ich habe es geschafft.')],
 moods=dict(ruhig='Ruhig',leicht='Leicht',wach='Wach',schwer='Schwer',unruhig='Unruhig',gemischt='Gemischt'),
 reden='Erst reden,|dann lesen.',stimme='Also, der Tag fing blöd an. Der Bus war weg, und es hat geregnet. Aber dann hat Mia angerufen, und wir haben eine Stunde lang nur gelacht.',redenP=['Wenn Tippen zu viel ist, erzähl einfach. Dein Handy schreibt mit und setzt die Kommas selbst.','Dafür lädt es einmal ein kleines Sprachpaket. Danach geht es ohne Internet, in neun Sprachen.'],
 monat='30 Tage,|ein Bild.',monatAll='Tippe einen Tag an. Jeder hat einen Satz.',monatP='Jeder Eintrag bekommt eine Farbe. So siehst du, wie die Wochen waren. Leere Tage dürfen leer sein: Es gibt keine Punkte und keine Serie, die reißt.',
 sag=['Den ganzen Tag im Bett gelesen.','Kuchen für Papa, viel zu süß.','Prüfung. Danach nur noch schlafen.','Der erste Schnee.','Streit wegen nichts.','Lange telefoniert, bis der Akku leer war.','Neue Schuhe, neue Runde um den See.','Alles war mir zu laut.','Tee, Regen, Decke.','Ich habe das Regal endlich gebaut.','Müde aufgewacht, müde geblieben.','Mit Oma Karten gespielt und verloren.','Gelacht, dann geweint, dann gegessen.','Eine Stunde nichts getan. Gut.','Der Zug fiel aus, der Abend nicht.','Ich habe Nein gesagt.','Pfannkuchen zum Abendessen.','Nicht gut geschlafen.','Weihnachtsmarkt mit kalten Händen.','Alle Mails beantwortet!','Nur Musik gehört.','Alle waren da.'],
 traeume='Nachts geträumt,|morgens notiert.',motifs=[('Garten','Ich lief durch einen Garten, und das Gras stand unter Wasser.'),('Wasser','Der Fluss war warm, und ich konnte darin atmen.'),('Treppe','Eine Treppe führte mitten im Garten nach unten.'),('Zug','Der Zug fuhr los, und mein Koffer stand noch am Gleis.'),('Haus','Unser altes Haus hatte ein Zimmer mehr als früher.'),('Schule','Ich saß in der Prüfung und kannte keine Frage.'),('Oma','Oma hat Tee gekocht und nichts gesagt. Es war schön.')],traumAll='Tippe ein Motiv an, das wiederkommt.',traumP='Morgens fragt dich die App nach deinem Traum. Was öfter vorkommt, wird größer, und der Rauch zeigt, was zusammen auftaucht.',
 privat='Dein Handy,|sonst niemand.',bleibt='Das bleibt auf dem Handy',bl=['Einträge','Träume','Stimme','Stimmung','Suche','Rückblick'],raus='Das geht von allein hinaus',nichts='Nichts.',rausP=['Alles liegt verschlüsselt auf deinem Handy, mit AES-256. Es gibt kein Konto, keine Cloud, kein Tracking. Auch wir können nichts lesen.','Ins Internet geht es nur, wenn du es willst: einmal für das Sprachpaket, und für die KI, falls du sie einschaltest. Dann siehst du vorher, was gesendet wird.'],code='Den Code kannst du lesen.',codeL='Er liegt auf GitHub',
 preis='Kostenlos,|wirklich.',preisL='Schreiben, sprechen, Kalender, Träume, Suche, Sperre mit Fingerabdruck, Export und neun Sprachen kosten nichts und bleiben so.',preisP=['Später kommt Pro als Abo dazu, für alle, die mehr wollen: eine KI, die nachfragt, zusammenfasst und über deine Träume nachdenkt. Jede Anfrage an eine KI kostet Geld, deshalb ist es ein Abo und kein Einmalkauf.'],
 sc=[('heute','Eine Frage am Tag. Du musst sie nicht beantworten.'),('schreiben','Schreiben, sonst nichts.'),('lesen','Ein Tag, den du wieder liest.'),('kalender','Der Monat.'),('traeume','Die Träume.'),('hell-heute','Auch in Hell.')],
 ende='Android zuerst,|dann iPhone.',faq=[('Wann kommt das iPhone?','Wenn genug Leute danach fragen. Für Android gibt es kaum schöne private Tagebücher, deshalb fangen wir dort an.'),('Geht das ohne Internet?','Ja. Nur das Sprachpaket wird einmal geladen, und die freiwillige KI braucht eine Verbindung.'),('Was, wenn mein Handy weg ist?','Dann kann niemand deine Einträge lesen. Es gibt aber auch keine Kopie. Speichere ab und zu eine Datei über den Export.'),('Kann ich alte Tage nachtragen?','Ja. Tippe den Tag im Kalender an und schreib.'),('Ist das eine Therapie?','Nein. Es ist ein Tagebuch und ersetzt keine Hilfe. Die Telefonseelsorge ist in Deutschland Tag und Nacht da: 0800 111 0 111.'),('Was brauche ich?','Ein Handy oder Tablet mit Android 10 oder neuer.')],
 priv='Datenschutz',imp='Impressum',privF='datenschutz.html',impF='impressum.html',
 words=dict(leicht=['schön','glücklich','froh','gelacht','lachen','leicht','toll','super','freu','sonne','liebe','stolz','dankbar','lustig','spaß','gut'],ruhig=['ruhig','still','entspann','gemütlich','langsam','see','spazier','ausgeruht','friedlich','tee','gelesen','geschlafen'],wach=['wach','energie','geschafft','motiviert','gelaufen','sport','trainiert','neu ','idee','aufgeregt','gespannt','los'],schwer=['schwer','traurig','müde','allein','einsam','geweint','leer','vermiss','erschöpft','schlecht','krank','weh'],unruhig=['unruhig','stress','wütend','angst','sorge','nervös','streit','genervt','hektisch','zu viel','druck','sauer'],gemischt=['gemischt','einerseits','hin und her','komisch','durcheinander']))
EN=dict(lang='en',other='de',otherName='Deutsch',home='en/',otherHome='../',datum='December',
 title=f'{NAME}: a journal that stays on your phone',desc=f'{NAME} is a free, private journal for Android. Write or speak, see your mood as a colour, keep a dream diary. Encrypted, no account.',
 h1='Today, I felt',field='How was your day? One sentence is enough',get='Get it for Android',nav=[('monat','Journal'),('traeume','Dreams'),('privat','Privacy')],
 lead=f'{NAME} is a journal for your phone. You write or say one sentence, and the day takes the colour of its mood. Try it: type in the line above.',free='Free, no account, no ads.',
 days=[('leicht','light for the first time in weeks.'),('unruhig','stressed. Too loud, too much.'),('ruhig','calm. Tea and rain.'),('schwer','heavy. And tired.'),('wach','awake. I got it done.')],
 moods=dict(ruhig='Calm',leicht='Light',wach='Awake',schwer='Heavy',unruhig='Restless',gemischt='Mixed'),
 reden='Talk first,|read later.',stimme='So, the day started badly. I missed the bus, and it was raining. But then Mia called, and we just laughed for an hour.',redenP=['When typing is too much, just tell it. Your phone writes along and sets the commas by itself.','It downloads one small speech pack for that. After that it works offline, in nine languages.'],
 monat='30 days,|one picture.',monatAll='Tap a day. Each one has a sentence.',monatP='Every entry gets a colour, so you can see how the weeks were. Empty days may stay empty: there are no points and no streak to break.',
 sag=['Read in bed all day.','Cake for dad, far too sweet.','Exam. Then only sleep.','The first snow.','A fight about nothing.','Long call, until the battery died.','New shoes, new lap around the lake.','Everything was too loud.','Tea, rain, blanket.','I finally built the shelf.','Woke up tired, stayed tired.','Played cards with grandma and lost.','Laughed, then cried, then ate.','Did nothing for an hour. Good.','The train was cancelled, the evening was not.','I said no.','Pancakes for dinner.','Did not sleep well.','Christmas market with cold hands.','Answered every email!','Only listened to music.','Everyone was there.'],
 traeume='Dreamt at night,|kept by morning.',motifs=[('Garden','I walked through a garden and the grass was under water.'),('Water','The river was warm and I could breathe in it.'),('Stairs','A staircase led down in the middle of the garden.'),('Train','The train left and my suitcase was still on the platform.'),('House','Our old house had one more room than before.'),('School','I sat in the exam and did not know a single question.'),('Grandma','Grandma made tea and said nothing. It was lovely.')],traumAll='Tap a motif that keeps coming back.',traumP='In the morning the app asks for your dream. What returns grows bigger, and the smoke shows what appears together.',
 privat='Your phone,|nobody else.',bleibt='This stays on the phone',bl=['Entries','Dreams','Voice','Mood','Search','Reviews'],raus='This leaves on its own',nichts='Nothing.',rausP=['Everything is encrypted on your phone with AES-256. There is no account, no cloud, no tracking. We cannot read it either.','It only goes online when you want it to: once for the speech pack, and for the AI if you turn it on. Then you see what is sent before it is sent.'],code='You can read the code.',codeL='It is on GitHub',
 preis='Free,|really.',preisL='Writing, speaking, calendar, dreams, search, fingerprint lock, export and nine languages cost nothing and stay that way.',preisP=['Later there will be Pro, a subscription for people who want more: an AI that asks back, sums up and thinks about your dreams. Every request to an AI costs money, which is why it is a subscription and not a one-time purchase.'],
 sc=[('heute','One question a day. You do not have to answer it.'),('schreiben','Writing, nothing else.'),('lesen','A day you read again.'),('kalender','The month.'),('traeume','The dreams.'),('hell-heute','Also in light mode.')],
 ende='Android first,|then iPhone.',faq=[('When is the iPhone coming?','When enough people ask. Android has hardly any beautiful private journals, so that is where we start.'),('Does it work offline?','Yes. Only the speech pack is downloaded once, and the optional AI needs a connection.'),('What if I lose my phone?','Then nobody can read your entries. But there is no copy either. Save a file with the export from time to time.'),('Can I fill in past days?','Yes. Tap the day in the calendar and write.'),('Is this therapy?','No. It is a journal and does not replace help. findahelpline.com lists free helplines in your country.'),('What do I need?','A phone or tablet with Android 10 or newer.')],
 priv='Privacy',imp='Legal notice',privF='privacy.html',impF='legal.html',
 words=dict(leicht=['happy','glad','laugh','light','great','lovely','sun','love','proud','grateful','fun','good','nice'],ruhig=['calm','quiet','relax','cosy','cozy','slow','lake','walk','rested','peaceful','tea','slept'],wach=['awake','energy','motivated','ran ','sport','workout','new ','idea','excited','finished'],schwer=['heavy','sad','tired','alone','lonely','cried','empty','miss','exhausted','bad','sick','hurt'],unruhig=['restless','stress','angry','afraid','anxious','worr','nervous','fight','annoyed','hectic','too much','pressure'],gemischt=['mixed','both','strange','weird','confus']))
e=html.escape
KOMMA='M52.4,47.2A12,12 0 1 0 39.4,59.16C39.4,64.7 37,69.2 33,72.8C44.9,69.4 52.4,59.2 52.4,47.2Z'
K=f'<span class="k"><svg viewBox="27.6 34.4 25.6 39.2" aria-hidden="true"><path d="{KOMMA}" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"/></svg><span class="nur">,</span></span>'
MASKE="url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='27.6 34.4 25.6 39.2'%3E%3Cpath d='"+KOMMA+"'/%3E%3C/svg%3E\")"

def rauch():
    """Der Shader der App in der Sprache des Browsers."""
    k=(REPO/'app/src/main/java/shop/realitaetcheck/still/Nebula.kt').read_text(); s=k.split('NEBULA_SHADER = """')[1].split('"""')[0]
    s=re.sub(r'\bfloat([234])\b',r'vec\1',s); s=s.replace('half4 main(vec2 xy) {','void main() {\n    vec2 xy = vec2(gl_FragCoord.x,ext.y-gl_FragCoord.y);').replace('half3(','vec3(')
    s=re.sub(r'return half4\((.*)\);\n\}',r'farbe = vec4(\1);\n}',s)
    return '#version 300 es\nprecision highp float;precision highp int;out vec4 farbe;\n'+s
def kopf(t,up,titel,desc,datei,mehr=''):
    lang=t['lang']; pair={'de':'','en':'en/'}
    return f'''<!DOCTYPE html>
<html lang="{lang}"><head><meta charset="utf-8"><title>{e(titel)}</title>
<meta name="viewport" content="width=device-width,initial-scale=1"><meta name="description" content="{e(desc)}"><meta name="theme-color" content="#FF9C66">
<link rel="canonical" href="{ADRESSE+pair[lang]+datei}">{mehr}
<link rel="icon" href="{up}bild/icon.webp" type="image/webp"><link rel="preload" href="{up}schrift/newsreader.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="{up}stil.css"></head>'''
def fuss(t): return f'<footer class="unten"><span>{NAME}, 2026</span><a href="{t["privF"]}">{t["priv"]}</a><a href="{t["impF"]}">{t["imp"]}</a><a href="{CODE}">GitHub</a><a href="{t["otherHome"]}index.html" hreflang="{t["other"]}">{t["otherName"]}</a></footer>'
def titel(s):
    """Das eine Komma jeder Überschrift wird die Form aus dem Icon."""
    a,b=s.split(',',1); a=a.split('|'); w=a[-1].rsplit(' ',1); w[-1]=f'<span style="white-space:nowrap">{e(w[-1])}{K}</span>'
    return ' '.join([e(x) for x in w[:-1]]+[w[-1]])+(f'<br>{e(b[1:])}' if b.startswith('|') else e(b))
def hoch(text):
    import random; r=random.Random(7); out=[]
    for w in text.split(' '):
        n=len(w); out.append('<b>'+''.join(f'<i style="--a:{(.14 if c in ",.!" else .22+r.random()*.75*(1-abs(k/max(1,n-1)-.4)*.7)):.2f}">{e(c)}</i>' for k,c in enumerate(w))+'</b>')
    return ' '.join(out)
def seite(t):
    up='' if t['lang']=='de' else '../'
    ld=[{"@context":"https://schema.org","@type":"SoftwareApplication","name":NAME,"operatingSystem":"Android 10+","applicationCategory":"LifestyleApplication","description":t['desc'],"offers":{"@type":"Offer","price":"0","priceCurrency":"EUR"},"url":ADRESSE+t['home']},
        {"@context":"https://schema.org","@type":"FAQPage","mainEntity":[{"@type":"Question","name":q,"acceptedAnswer":{"@type":"Answer","text":a}} for q,a in t['faq']]}]
    mehr=f'''<link rel="alternate" hreflang="de" href="{ADRESSE}"><link rel="alternate" hreflang="en" href="{ADRESSE}en/"><link rel="alternate" hreflang="x-default" href="{ADRESSE}en/">
<meta property="og:type" content="website"><meta property="og:title" content="{e(t['title'])}"><meta property="og:description" content="{e(t['desc'])}"><meta property="og:image" content="{ADRESSE}bild/teilen.jpg"><meta name="twitter:card" content="summary_large_image">
<script type="application/ld+json">{json.dumps(ld,ensure_ascii=False)}</script>'''
    # Dezember 2026 beginnt an einem Dienstag. Erfundene Tage, 1 bis 31, None heißt leer.
    farbe=[0,1,3,None,0,4,1,None,2,4,0,None,2,3,1,5,None,0,1,2,None,1,3,None,1,2,None,0,None,1,None]; sag=iter(t['sag']); kal='<span aria-hidden="true"></span>'
    for d,c in enumerate(farbe,1): kal+=f'<span>{d}</span>' if c is None else f'<button type="button" class="c{c}" aria-pressed="false" data-say="{e(next(sag))}" aria-label="{d}. {t["datum"]}">{d}</button>'
    p=lambda x,c='':''.join(f'<p{c}>{e(i)}</p>' for i in x)
    wipe='<div class="wipe" aria-hidden="true"></div>'
    h1=titel(t['h1']+('|' if False else '')) if t['h1'].endswith(',') else titel(t['h1'])
    return kopf(t,up,t['title'],t['desc'],'',mehr)+f'''
<body style="{e('--maske:'+MASKE)}"><main>
<section class="teil" id="auftakt" data-next data-mood="leicht"><div class="in"><nav class="oben"><a href="#auftakt">{NAME}</a>{''.join(f'<a class="weg" href="#{i}">{e(n)}</a>' for i,n in t['nav'])}<a href="{t['otherHome']}index.html" hreflang="{t['other']}">{t['otherName']}</a></nav>
<h1>{h1}</h1><textarea id="satz" rows="1" maxlength="90" aria-label="{e(t['field'])}" autocomplete="off" spellcheck="false">{e(t['days'][0][1])}</textarea><output id="stimmung" for="satz" class="nur"></output>
<div class="reihe fuss"><p>{e(t['lead'])}</p><p>{e(t['free'])}</p><p><a class="laden" href="{LADEN}">{e(t['get'])}</a></p></div></div>{wipe}</section>
<section class="teil" id="reden" data-next><div class="in"><h2>{titel(t['reden'])}</h2><div class="reihe"><p id="stimme" aria-label="{e(t['stimme'])}"><span aria-hidden="true">{hoch(t['stimme'])}</span></p>{p(t['redenP'],' class="neben"')}</div></div>{wipe}</section>
<section class="teil" id="monat" data-next><div class="in"><h2>{titel(t['monat'])}</h2><div class="kal">{kal}</div><div class="reihe"><p id="tag-text" aria-live="polite" data-all="{e(t['monatAll'])}">{e(t['monatAll'])}</p><p class="neben">{e(t['monatP'])}</p></div>
<div class="schau" tabindex="0" role="group" aria-label="{NAME}">{''.join(f'<figure><img src="{up}bild/{n}.webp" alt="{e(c)}" width="1080" height="2337" loading="lazy"><figcaption>{e(c)}</figcaption></figure>' for n,c in t['sc'])}</div></div>{wipe}</section>
<section class="teil" id="traeume" data-next><div class="in"><h2>{titel(t['traeume'])}</h2><div id="himmel"><canvas aria-hidden="true"></canvas>{''.join(f'<button type="button" aria-pressed="false" data-say="{e(s)}">{e(n)}</button>' for n,s in t['motifs'])}</div><div class="reihe"><p id="traum-text" aria-live="polite" data-all="{e(t['traumAll'])}">{e(t['traumAll'])}</p><p class="neben">{e(t['traumP'])}</p></div></div>{wipe}</section>
<section class="teil" id="privat" data-next><div class="in"><h2>{titel(t['privat'])}</h2><div class="reihe waage"><div><h3>{e(t['bleibt'])}</h3><ul>{''.join(f'<li>{e(x)}</li>' for x in t['bl'])}</ul></div><div><h3>{e(t['raus'])}</h3><p class="nichts">{e(t['nichts'])}</p>{p(t['rausP'])}<p>{e(t['code'])} <a href="{CODE}">{e(t['codeL'])}</a>.</p></div></div></div>{wipe}</section>
<section class="teil" id="preis" data-next><div class="in"><h2>{titel(t['preis'])}</h2><div class="reihe"><p class="lang">{e(t['preisL'])}</p>{p(t['preisP'],' class="neben"')}</div></div>{wipe}</section>
<section class="teil" id="ende"><div class="in"><h2>{titel(t['ende'])}</h2><div class="reihe fragen">{''.join(f'<div><h3>{e(q)}</h3><p>{e(a)}</p></div>' for q,a in t['faq'])}</div><p><a class="laden" href="{LADEN}">{e(t['get'])}</a></p>{fuss(t)}</div></section>
</main>
<script type="application/json" id="daten">{json.dumps(dict(words=t['words'],moods=t['moods'],days=t['days']),ensure_ascii=False)}</script><script type="x-shader" id="rauch">{rauch()}</script><script type="module" src="{up}seite.js"></script></body></html>'''
def text(md):
    """Das wenige Markdown, das die Rechtstexte brauchen. Leere Angaben werden gelb."""
    out=[];liste=False;tab=[]
    def z(s):
        s=e(s,quote=False); s=re.sub(r'\*\*(.+?)\*\*',r'<strong>\1</strong>',s); s=re.sub(r'`(.+?)`',r'\1',s); s=re.sub(r'\[([^\]]+)\]\((https?://[^)]+)\)',r'<a href="\2">\1</a>',s); s=re.sub(r'(?<!["=>])(https?://[^\s<)]+[^\s<).,;])',r'<a href="\1">\1</a>',s)
        return re.sub(r'(\[[A-ZÄÖÜ][A-ZÄÖÜ :/\-]{2,}[^\]]*\])',r'<mark>\1</mark>',s)
    def zu():
        nonlocal liste,tab
        if liste: out.append('</ul>'); liste=False
        if tab:
            r=[[c.strip() for c in l.strip().strip('|').split('|')] for l in tab if not re.match(r'^\s*\|?[\s:|-]+$',l)]
            out.append('<table>'+''.join('<tr>'+''.join(f'<{"th" if i==0 else "td"}>{z(c)}</{"th" if i==0 else "td"}>' for c in l)+'</tr>' for i,l in enumerate(r))+'</table>'); tab=[]
    for l in md.splitlines():
        if l.startswith('|'): tab.append(l); continue
        if m:=re.match(r'^(#+) (.*)',l): zu(); n=min(3,len(m[1])); out.append(f'<h{n}>{z(m[2])}</h{n}>')
        elif m:=re.match(r'^\s*[-*] (.*)',l):
            if tab: zu()
            if not liste: out.append('<ul>'); liste=True
            out.append(f'<li>{z(m[1])}</li>')
        elif l.strip(): zu(); out.append(f'<p>{z(l)}</p>')
        else: zu()
    zu(); return '\n'.join(out)
def brief(t,titel,datei,md):
    up='' if t['lang']=='de' else '../'
    return kopf(t,up,f'{titel} | {NAME}',f'{titel}, {NAME}',datei)+f'<body><main class="brief"><nav class="oben"><a href="index.html">{NAME}</a></nav><article>{text(gefuellt(md))}</article>{fuss(t)}</main></body></html>'

for d in ('bild','schrift','en'): (ZIEL/d).mkdir(parents=True,exist_ok=True)
shutil.copy(HIER/'quelle/stil.css',ZIEL/'stil.css')
subprocess.run([str(HIER/'node_modules/.bin/esbuild'),str(HIER/'quelle/seite.js'),'--bundle','--minify','--format=esm','--target=es2021','--external:none','--log-level=warning',f'--outfile={ZIEL/"seite.js"}'],check=True)
zeichen='U+20-7E,U+A0-FF,U+131,U+2018-201E,U+2026,U+20AC'
for a,b in (('newsreader','newsreader'),('instrument_sans','instrument')):
    subprocess.run([sys.executable,'-m','fontTools.subset',str(REPO/f'app/src/main/res/font/{a}.ttf'),f'--unicodes={zeichen}','--flavor=woff2','--layout-features=kern,liga,calt',f'--output-file={ZIEL/"schrift"/(b+".woff2")}'],check=True)
for n in [n for n,_ in DE['sc']]+['icon']: shutil.copy(next(p for p in (HIER/f'quelle/bild/{n}.webp',REPO/f'docs/screenshots/{n}.webp') if p.exists()),ZIEL/'bild'/f'{n}.webp')
if (HIER/'quelle/teilen.jpg').exists(): shutil.copy(HIER/'quelle/teilen.jpg',ZIEL/'bild/teilen.jpg')
(ZIEL/'index.html').write_text(seite(DE)); (ZIEL/'en/index.html').write_text(seite(EN))
RECHT=REPO/'docs/store'
(ZIEL/'datenschutz.html').write_text(brief(DE,'Datenschutz','datenschutz.html',recht('datenschutz.de.md')))
(ZIEL/'en/privacy.html').write_text(brief(EN,'Privacy','privacy.html',recht('datenschutz.en.md')))
(ZIEL/'impressum.html').write_text(brief(DE,'Impressum','impressum.html','# Impressum\n\nAngaben nach § 5 DDG\n\n[NAME]\n\n[ANSCHRIFT]\n\n## Kontakt\n\nE-Mail: '+(KONTAKT or '[E-MAIL]')+'\n\n## Verantwortlich für den Inhalt\n\n[NAME], Anschrift wie oben'))
(ZIEL/'en/legal.html').write_text(brief(EN,'Legal notice','legal.html','# Legal notice\n\nInformation under section 5 of the German Digital Services Act (DDG)\n\n[NAME]\n\n[ADDRESS]\n\n## Contact\n\nEmail: '+(KONTAKT or '[EMAIL]')))
(ZIEL/'robots.txt').write_text(f'User-agent: *\nAllow: /\nSitemap: {ADRESSE}sitemap.xml\n')
(ZIEL/'sitemap.xml').write_text('<?xml version="1.0" encoding="UTF-8"?><urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">'+''.join(f'<url><loc>{ADRESSE}{p}</loc></url>' for p in ('','en/','datenschutz.html','en/privacy.html'))+'</urlset>')
(ZIEL/'.nojekyll').write_text('')
print('fertig:',sum(f.stat().st_size for f in ZIEL.rglob('*') if f.is_file())//1024,'KB')
