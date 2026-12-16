#!/usr/bin/env python3
"""Draw the twenty original DeepCommunity adaptive icons and a masked contact sheet.

Requires Python 3 and Pillow. All original graphics are generated locally and
deterministically. Output: icon_png/*.png (432px, equivalent to 108dp at 4×)
and a square-mask preview.jpg. Keep the C+dial logo inside Android's central 66dp safe zone.
"""
from pathlib import Path
import argparse
from math import pi, sin, cos, sqrt
from random import Random
from PIL import Image, ImageColor, ImageDraw, ImageFont, ImageFilter, ImageChops

ROOT = Path(__file__).resolve().parent
N, S = 432, 4
STYLES = {
    # upper background / lower background / diffuse light / logo / edge
    'pixel':      ('182044','342461','514680','97FFCE','30345C'),
    'felt':       ('814661','502D46','B27386','FFF0D8','AE6F73'),
    'clay':       ('B96349','7F3F45','DF936E','FFD7A3','AB5A55'),
    'glass':      ('131E38','204F54','4BA499','EDFFFE','69A9D2'),
    'acrylic':    ('17464F','2D2671','679EC6','D5FFF2','79BCE0'),
    'watercolor': ('EBE2CB','ADC8BB','F4FAE3','255979','79909B'),
    'kraft':      ('DDAD75','AB754C','F1D399','4B392F','976B51'),
    'dot':        ('D8CA9F','B4AF90','FFF4C7','3C5067','899183'),
    'cartoon':    ('635DB7','3A315F','9E8ED3','FFF0BB','252042'),
    'toy':        ('F99694','B45077','FFC3AA','FFF0D9','833851'),
    'depth':      ('233A72','371C52','6360A5','E4E9FF','737CD1'),
    'neon':       ('162318','10121F','29463C','B1FFF2','42FFD0'),
    'newyear':    ('163965','151C45','516FA9','E9FEFF','BCD8FF'),
    'spring':     ('9A3539','671E2D','D87156','FFF0AF','D9A16B'),
    'lantern':    ('684D94','34224F','946997','FFEBC8','ED9B76'),
    'dragonboat': ('236762','113F4C','4C9982','FFF2B6','79C7AD'),
    'midautumn':  ('234874','172340','607795','FFF1B5','DBAC77'),
    'national':   ('A94337','6D2929','CC6950','FFE5A4','D9A16B'),
    'halloween':  ('4B2860','261C37','875084','FFD1A1','F8995C'),
    'christmas':  ('315F5C','16383E','63968C','FFF3D4','D77670'),
}
def rgb(hexstr):
    return ImageColor.getrgb('#'+hexstr)

def rect(b):
    return tuple(round(i*S) for i in b)

def mix(a,b,t):
    return tuple(round(x+(y-x)*t) for x,y in zip(a,b))

def poly(dr, points, color):
    dr.polygon([(round(x*S),round(y*S)) for x,y in points], fill=color)

def ellipse(dr, x,y, rx,ry,color, outline=None, width=1):
    dr.ellipse(rect((x-rx,y-ry,x+rx,y+ry)),fill=color,outline=outline,width=round(width*S))

def line(dr, path, color, w, caps=True):
    dr.line([tuple(round(v*S) for v in k) for k in path],fill=color,width=round(w*S),joint='curve')
    if caps:
        for x,y in (path[0],path[-1]):
            ellipse(dr,x,y,w/2,w/2,color)

def spark(dr,x,y,r,c):
    poly(dr,[(x,y-r),(x+r*.22,y-r*.22),(x+r,y),(x+r*.22,y+r*.22),
             (x,y+r),(x-r*.22,y+r*.22),(x-r,y),(x-r*.22,y-r*.22)],c)

def bg(a,b,glow):
    # Colored canvas fully covers adaptive masks and their overscan.
    rows = []
    for y in range(108):
        n = mix(a,b,y/107)
        for x in range(108):
            g = max(0,1-sqrt(((x-35)/84)**2+((y-24)/76)**2))**1.6
            rows.append(mix(n,glow,.83*g))
    im=Image.new('RGB',(108,108))
    im.putdata(rows)
    return im.resize((N,N),Image.Resampling.BICUBIC)

def texture(im, name, a,b, rng):
    if name in ('pixel','dot'):
        dr=ImageDraw.Draw(im)
        for y in range(0,108,3 if name=='pixel' else 4):
            for x in range(0,108,3 if name=='pixel' else 4):
                if name=='pixel' and rng.random()<.6:
                    continue
                c=mix(im.getpixel((x*S,y*S)),rng.choice((a,b)),rng.random()*.38)
                if name=='pixel':
                    dr.rectangle(rect((x,y,x+2,y+2)),fill=c)
                else:
                    ellipse(dr,x,y,.33,.33,c)
        return im
    if name not in ('felt','kraft','watercolor','clay','toy'):
        return im
    if name=='watercolor':
        layer=Image.new('RGBA',im.size)
        d=ImageDraw.Draw(layer)
        for i in range(125):
            x,y=rng.uniform(2,106),rng.uniform(2,106)
            c=rng.choice((rgb('83B6B4'),rgb('F6D2BB'),rgb('EDEBE2')))
            ellipse(d,x,y,rng.uniform(3,17),rng.uniform(2,12),(*c,rng.randint(8,48)))
        im=Image.alpha_composite(im.convert('RGBA'),layer.filter(ImageFilter.GaussianBlur(9))).convert('RGB')
    dr=ImageDraw.Draw(im,'RGBA')
    for i in range({'felt':2100,'kraft':1500,'watercolor':1800,'clay':450,'toy':250}[name]):
        x,y=rng.uniform(0,108),rng.uniform(0,108)
        c=(*rng.choice((a,b,(255,244,215),(40,30,55))), rng.randint(10,42))
        if name in ('felt','kraft'):
            line(dr,[(x,y),(x+rng.uniform(-1.25,1.25),y+rng.uniform(-.85,.85))],c,.28,False)
        else:
            ellipse(dr,x,y,.17,.16,c)
    return im

def cpath(scale=1,dy=0):
    # Preserve the distinctive open C and single focus dot, not a font.
    return [(53+scale*16*cos(i*pi/180),53+scale*16*sin(i*pi/180)+dy)
            for i in range(44,317,3)]

def logo_mask(w=7, dy=0, dot=True):
    mask=Image.new('L',(N,N))
    d=ImageDraw.Draw(mask)
    line(d,cpath(dy=dy),255,w)
    if dot:
        ellipse(d,60,53+dy,3.8,3.8,255)
    return mask

def logo_fill(im, mask, top, bottom, edge, curved=False):
    fill=bg(top,bottom,top)
    if curved:
        bright=ImageChops.subtract(mask,ImageChops.offset(mask,0,5))
        sh=ImageChops.subtract(mask,ImageChops.offset(mask,0,-5))
        fill.paste(mix(top,(255,255,255),.54),(0,0,N,N),bright.filter(ImageFilter.GaussianBlur(1.4)))
        fill.paste(edge,(0,0,N,N),sh.filter(ImageFilter.GaussianBlur(1.8)))
    im.paste(fill,(0,0),mask)

def material(im,n,f,e,rng):
    d=ImageDraw.Draw(im,'RGBA')
    if n=='pixel':
        path=logo_mask(7.4).resize((24,24),Image.Resampling.BOX).point(lambda x:255 if x>=80 else 0).resize((N,N),Image.Resampling.NEAREST)
        im.paste(e,(0,0,N,N),ImageChops.offset(path,8,12))
        logo_fill(im,path,f,mix(f,rgb('51C7B7'),.66),e)
        for x,y in ((63,38),(72,43),(38,65)):
            d.rectangle(rect((x,y,x+2,y+2)),fill=(*f,110))
        return
    if n=='dot':
        mask=logo_mask(8)
        for y in range(34,75,3):
            for x in range(33,70,3):
                if mask.getpixel((x*S,y*S))>128:
                    ellipse(d,x,y,1.08,1.08,f)
        return
    if n=='neon':
        neon=logo_mask(6.3)
        for rad,alpha in [(27,.46),(8,.40)]:
            glow=neon.filter(ImageFilter.GaussianBlur(rad)).point(lambda p: round(p*alpha))
            im.paste(e,(0,0,N,N),glow)
        im.paste(e,(0,0,N,N),neon)
        im.paste(f,(0,0,N,N),logo_mask(2.8,dot=False))
        ellipse(d,60,53,1.8,1.8,f)
        spark(d,68,35,2.4,(*e,160))
        return
    if n in ('glass','acrylic'):
        rad=28 if n=='glass' else 26
        # Colorful refraction on the upper-facing cut edge, then a quieter body.
        for i in range(5,0,-1):
            ellipse(d,54,54+i*.45,rad+i*.48,rad+i*.48,(*e,6))
        ellipse(d,54,52,rad,rad,(*e,33),(*f,125),.45)
        d.arc(rect((54-rad,52-rad,54+rad,52+rad)),192,320,fill=(*f,208),width=4)
        d.arc(rect((54-rad+.7,52-rad+.7,54+rad-.7,52+rad-.7)),18,101,fill=(*e,185),width=3)
        d.arc(rect((53-rad+2,52-rad+2,55+rad-2,52+rad-2)),206,273,fill=(*f,77),width=3)
        if n=='acrylic':
            line(d,[(35,61),(64,32)],(*f,42),3,False)
            line(d,[(43,75),(75,41)],(*e,91),1.75,False)
        m=logo_mask(6.4)
        im.paste(e,(0,0,N,N),ImageChops.offset(m,0,7))
        logo_fill(im,m,f,mix(f,e,.30),e,True)
        spark(d,67,39,2.0,f)
        return
    if n in ('clay','toy','depth','cartoon','felt'):
        m=logo_mask(8 if n!='toy' else 9.6)
        shade=rgb('25203E') if n=='depth' else e
        shift=(11,18) if n=='depth' else (5,12)
        im.paste(shade,(0,0,N,N),ImageChops.offset(m,*shift).filter(ImageFilter.GaussianBlur(8)).point(lambda x:round(x*.70)))
        if n=='clay' or n=='depth':
            for step in range(5,0,-1):
                im.paste(mix(shade,f,.08*(5-step)),(0,0,N,N),ImageChops.offset(m,(2 if n=='depth' else 0)*step,3*step))
        if n in ('cartoon','toy'):
            border=logo_mask(11 if n=='cartoon' else 10.8)
            im.paste(e,(0,0,N,N),ImageChops.offset(border,0,2))
        logo_fill(im,m,f,mix(f,e,.21),e,n!='felt')
        if n=='felt':
            for i,(x,y) in enumerate(cpath()):
                if i%4==0:
                    theta=(44+i*3)*pi/180
                    line(d,[(x+cos(theta)*1.0,y+sin(theta)*1.0),(x+cos(theta)*2.5,y+sin(theta)*2.5)],(*e,160),.42)
        if n=='toy':
            ellipse(d,58.9,51.4,1.25,.63,(*rgb('FFFFFF'),225))
            d.arc(rect((38.3,38.7,66.5,66.9)),196,259,fill=(*rgb('FFFFFF'),160),width=3)
        if n=='cartoon':
            for x,y,r in ((65,36,2.2),(34,69,2.1),(70,64,1.4)):
                spark(d,x,y,r,f)
        return
    m=logo_mask(7)
    if n=='kraft':
        outer=logo_mask(8.4)
        im.paste(rgb('F2D1A0'),(0,0,N,N),ImageChops.offset(outer,0,6))
        im.paste(e,(0,0,N,N),outer)
        im.paste(f,(0,0,N,N),m)
    elif n=='watercolor':
        im.paste(e,(0,0,N,N),logo_mask(7.9).filter(ImageFilter.GaussianBlur(5)).point(lambda p:round(.60*p)))
        logo_fill(im,m,f,mix(f,rgb('276557'),.36),e)
        for i in range(230):
            x,y=rng.uniform(33,72),rng.uniform(33,74)
            if m.getpixel((int(x*S),int(y*S)))>128:
                ellipse(d,x,y,.24,.23,(*rgb('D2E3D0'),rng.randrange(10,61)))
        for x,y in ((40,68),(34,61),(48,35),(69,46),(38,72),(65,71)):
            ellipse(d,x,y,rng.uniform(.25,1),rng.uniform(.26,1),(*e,100))
    else:
        im.paste(e,(0,0,N,N),ImageChops.offset(m,0,6).filter(ImageFilter.GaussianBlur(2)).point(lambda p:round(.75*p)))
        logo_fill(im,m,f,mix(f,e,.23),e,True)

def festival(im,n,f,e,rng):
    d=ImageDraw.Draw(im,'RGBA')
    c=(*e,107)
    if n=='newyear':
        for x,y,r in ((35,39,5),(69,39,5),(69,61,3.3)):
            for i in range(11):
                a=i*2*pi/11
                line(d,[(x+cos(a)*1.7,y+sin(a)*1.7),(x+cos(a)*r,y+sin(a)*r)],c,.49)
        spark(d,65,66,2.5,f)
    elif n=='spring':
        x,y=68,50
        for i in range(5):
            angle=2*pi*i/5
            ellipse(d,x+cos(angle)*2.45,y+sin(angle)*2.45,1.87,1.74,(*rgb('F9AE83'),242))
        ellipse(d,x,y,.97,.97,f)
        for x,y in ((40,35),(37,67),(65,63)):
            spark(d,x,y,1.5,(*e,200))
    elif n=='lantern':
        for x,y in ((66,39),(70,48)):
            line(d,[(x,y-4),(x,y+4.1)],c,.6)
            ellipse(d,x,y,2.3,2.45,(*e,195))
            ellipse(d,x,y,1,2.4,(*f,152))
    elif n=='dragonboat':
        poly(d,[(47,69),(66,68),(72,65),(68,72),(51,73)],(*e,218))
        line(d,[(54,69),(62,63)],f,.37)
        for y in (73.5,75):
            line(d,[(45+i*.9,y+.56*sin(i/1.1)) for i in range(29)],c,.42)
    elif n=='midautumn':
        ellipse(d,66,40,5.2,5.2,(*e,200))
        ellipse(d,68,39.1,4.0,4.0,(*rgb('334F72'),250))
        spark(d,73,46,1.3,f)
        for x,y in ((42,70),(54,74)):
            line(d,[(x,y),(x+5,y),(x+6,y-1),(x+9,y-1)],c,.6)
    elif n=='national':
        spark(d,68,39,4.75,f)
        for x,y in ((74,35),(74,42),(64,47)):
            spark(d,x,y,1.4,(*e,235))
        d.arc(rect((32,39,76,76)),30,123,fill=(*e,84),width=3)
    elif n=='halloween':
        for x in (65.4,68.5,71.6):
            ellipse(d,x,52,3,3.8,(*e,223))
        line(d,[(67.8,48.1),(69.2,46.1)],(*rgb('9FD798'),240),.6)
        for x in (66.2,70.5):
            poly(d,[(x-1.1,52.7),(x+.95,52.7),(x+.2,50.8)],rgb('53354E'))
        line(d,[(67.7,54.2),(69.4,54.2)],(*rgb('53354E'),240),.55)
    elif n=='christmas':
        for x,y,r in ((67,40,4.1),(72,48,2.4),(37,63,2.55)):
            for j in range(3):
                a=j*pi/3
                vx,vy=cos(a)*r,sin(a)*r
                line(d,[(x-vx,y-vy),(x+vx,y+vy)],(*f,212),.55)
        for x,y in ((42,35),(70,62),(66,68)):
            ellipse(d,x,y,.65,.65,(*e,250))

def render(name):
    a,b,g,f,e=map(rgb,STYLES[name])
    rng=Random('DeepCommunity '+name)
    im=texture(bg(a,b,g),name,a,b,rng)
    material(im,name,f,e,rng)
    if list(STYLES).index(name)>=12:
        festival(im,name,f,e,rng)
    return im

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, default=ROOT / 'icon_png')
    parser.add_argument('--size', type=int, choices=(432, 1080), default=432)
    args = parser.parse_args()
    global N, S
    N = args.size
    S = N // 108
    target = args.output
    target.mkdir(parents=True, exist_ok=True)
    sheet=Image.new('RGB',(1000,820),'#141A24')
    font=ImageFont.truetype('DejaVuSans.ttf',17)
    dr=ImageDraw.Draw(sheet)
    dr.text((35,25),'DEEPCOMMUNITY    /    LAUNCHER ICON COLLECTION',fill='#D1DFEE',font=font)
    for i,name in enumerate(STYLES):
        im=render(name)
        assert im.mode=='RGB' and im.size==(N,N)
        im.save(target/f'ic_dc_{name}.png',optimize=True)
        # Preview central 72dp in a representative rounded-square launcher mask.
        sample=im.crop((18*S,18*S,90*S,90*S)).resize((136,136),Image.Resampling.LANCZOS)
        m0=Image.new('L',(408,408))
        ImageDraw.Draw(m0).rounded_rectangle((0,0,407,407),radius=92,fill=255)
        mask=m0.resize(sample.size,Image.Resampling.LANCZOS)
        x,y=32+(i%5)*194,68+(i//5)*183
        sheet.paste(sample,(x+20,y),mask)
        dr.text((x+88,y+151),name.upper(),fill='#D1DFEE',font=font,anchor='mt')
    sheet.save(target.parent/'preview.jpg',quality=95,optimize=True)

if __name__=='__main__':
    main()
