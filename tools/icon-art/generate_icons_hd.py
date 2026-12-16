#!/usr/bin/env python3
"""Draw twelve original native 1024px DeepCommunity launcher icon masters.

Requires Python 3, Pillow and NumPy. Low-frequency background pigment/gradients
are composed with true 1024px material grain/geometry, then a 432px Android copy
is downsampled from each master. All patterns are deterministic original assets.
"""
from math import cos, pi, sin
from pathlib import Path
from random import Random
import hashlib
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageChops, ImageFont

OUT=Path(__file__).resolve().parent
N=1024
D=N/108
STYLES={
    'enamel':     ('BF3448','651936','F1737A','FFF0C9','87283F'),
    'chrome':     ('3D4361','14182A','647793','E7F4FC','1C263D'),
    'obsidian':   ('31364C','141420','53566C','DAE4F5','7385B1'),
    'jade':       ('27665C','113F41','71AA8C','E3F3BE','52796D'),
    'denim':      ('2F5276','1A304D','4E7591','F7E1B3','8A735E'),
    'origami':    ('AC4272','561F57','E07792','FFF2D8','D391AC'),
    'hologram':   ('3D356B','23213E','785090','C2FDF8','AF88E4'),
    'porcelain':  ('DDE5EE','8AA3BB','FCF9EC','234C94','6288B2'),
    'carbon':     ('293536','101B20','455858','DAF974','83954E'),
    'amber':      ('AA4C26','69301E','F39144','FFE1A2','D09549'),
    'blueprint':  ('23568D','1B355D','4F7AA5','C7ECF7','729ABA'),
    'terracotta': ('B45C45','703E38','D88D67','FFE7C0','8C4A32'),
}
TITLE={
    'enamel':'ENAMEL', 'chrome':'CHROME', 'obsidian':'OBSIDIAN',
    'jade':'JADE', 'denim':'DENIM', 'origami':'ORIGAMI',
    'hologram':'HOLOGRAM', 'porcelain':'PORCELAIN', 'carbon':'CARBON',
    'amber':'AMBER', 'blueprint':'BLUEPRINT', 'terracotta':'TERRACOTTA',
}
def clr(v):
    return tuple(bytes.fromhex(v))
def xy(box):
    return [round(x*D) for x in box]
def ellipse(d,x,y,r,s,color,outline=None,width=1):
    d.ellipse(xy((x-r,y-s,x+r,y+s)), fill=color,outline=outline,width=max(1,round(width*D)))
def poly(d,pts,c):
    d.polygon([tuple(xy(p)) for p in pts],fill=c)
def line(d,pts,c,w=1,caps=False):
    d.line([tuple(xy(p)) for p in pts],fill=c,width=max(1,round(w*D)),joint='curve')
    if caps:
        for x,y in (pts[0],pts[-1]):
            ellipse(d,x,y,w/2,w/2,c)
def arc(d,x,y,r,a,b,c,w):
    d.arc(xy((x-r,y-r,x+r,y+r)),a,b,fill=c,width=max(1,round(w*D)))
def star(d,x,y,r,c):
    poly(d,[(x,y-r),(x+r*.18,y-r*.17),(x+r,y),(x+r*.18,y+r*.17),
            (x,y+r),(x-r*.18,y+r*.17),(x-r,y),(x-r*.18,y-r*.17)],c)
def path(r=16, a=46, b=315, dx=0,dy=0):
    return [(53+dx+r*cos(i*pi/180),53+dy+r*sin(i*pi/180)) for i in range(a,b+1)]
def mark(w=7.7, delta=0):
    m=Image.new('L',(N,N)); d=ImageDraw.Draw(m)
    line(d,path(dy=delta),255,w,True); ellipse(d,60,53+delta,3.7,3.7,255)
    return m
def fx(m,blur,alpha=1):
    return m.filter(ImageFilter.GaussianBlur(blur*D)).point(lambda p: round(p*alpha))
def paste(im,c,m):
    im.paste(c,(0,0,N,N),m)
def shift(m,x,y):
    return ImageChops.offset(m,round(x*D),round(y*D))
def grad(im,m,stops,y0=30,y1=76):
    c=Image.new('RGB',(1,N)); colors=list(map(clr,stops)); values=[]
    for yy in range(N):
        t=max(0,min(len(colors)-1,(yy/D-y0)*(len(colors)-1)/(y1-y0)))
        i=min(len(colors)-2,int(t)); u=t-i
        values.append(tuple(round(a+(b-a)*u) for a,b in zip(colors[i],colors[i+1])))
    c.putdata(values); im.paste(c.resize((N,N)),(0,0),m)

Y,X=np.mgrid[0:N,0:N].astype(np.float32)/D
def background(name,seed,a,b,g):
    # Analytic material fields plus independent native-resolution noise.
    rng=np.random.default_rng(seed)
    spot=np.maximum(0, 1-np.hypot((X-43)/72,(Y-34)/75))**1.55
    grain=rng.normal(0, {'denim':2.6,'terracotta':1.75,'jade':1.2,'porcelain':.7}.get(name,.62),size=(N,N))
    tint=np.zeros_like(X)
    if name=='denim':
        tint+=(np.sin((X+Y)*9.0)*2.6+np.sin((X-Y)*18.0)*1.45)
        tint+=np.sin((X*.96+Y*.12)*52)*1.7
    if name=='carbon':
        k=np.floor(X/2.35)+np.floor(Y/2.35)
        tint+=np.where(k%2==0,np.sin(X*26),np.sin(Y*26))*1.55
        tint+=np.where(k%2==0,1.8,-1.8)
    if name in ('jade','porcelain'):
        tint+=np.sin(X*.155+Y*.21+2*np.sin(Y*.09))*2.55
        tint+=np.cos((X-Y)*.18+1.2*np.sin(X*.19))*1.2
    if name=='chrome':
        tint+=(np.maximum(0,1-np.abs((X*.34+Y)-59)/8)**2)*8.0
    if name=='hologram':
        tint+=(np.sin((X-Y)*.16+np.sin(Y*.21))*2.2)
    if name=='terracotta':
        tint+=(np.sin(Y*.12+np.sin(X*.10))*2.05)
    a,b,g=map(lambda c:np.array(c,dtype=np.float32),(a,b,g))
    base=a+(b-a)*Y[:,:,None]/108
    base=(base+(g-base)*spot[:,:,None]*.67)
    return Image.fromarray((base+(grain+tint)[:,:,None]).clip(0,255).astype('uint8'),'RGB')

def draw(name):
    a,b,g,f,e=map(clr,STYLES[name])
    seed=int.from_bytes(name.encode(),'little')%2**32
    r=Random(seed)
    im=background(name,seed,a,b,g)
    d=ImageDraw.Draw(im,'RGBA')
    m=mark()
    paste(im,clr('181624'),fx(shift(m,0,2.4),1.6,.42))
    if name=='enamel':
        pad=Image.new('L',(N,N)); p=ImageDraw.Draw(pad)
        p.rounded_rectangle(xy((29,28,79,78)),radius=round(12*D),fill=255)
        paste(im,clr('401524'),fx(shift(pad,1.2,3.2),2.2,.68))
        grad(im,pad,['FFB88A','BA4A45','7A2438'],27,81)
        p2=Image.new('L',(N,N)); ImageDraw.Draw(p2).rounded_rectangle(xy((30.1,29.15,77.9,76.9)),radius=round(11*D),fill=255)
        grad(im,p2,['A5263D','7A2445','67223F'],29,77)
        d=ImageDraw.Draw(im,'RGBA')
        d.rounded_rectangle(xy((30.6,29.8,77.5,76.5)),radius=round(10.7*D),outline=(*f,75),width=3)
        grad(im,mark(9),['FFF0B4','F9D47A','BA7847'])
        grad(im,mark(6.8),['FFF6DF','FBE7A0','EBC277'])
        star(d,67,39,2.2,(*f,210))
    elif name=='chrome':
        paste(im,clr('596783'),shift(mark(8.4),0,1.5))
        grad(im,mark(8.4),['2F3C54','D5F3FD','7792A6','263447','AECADB','ECFCF9','6C899E'],34,72)
        grad(im,mark(6.05),['F6FEFF','859FB9','46516D','E8F8FE','9DA6CC','36415B'],34,72)
        arc(d,53,53,25,178,296,(*f,100),.19)
        arc(d,53,53,25,36,119,(*e,210),.38)
        star(d,63,37,2.15,(*f,225))
    elif name=='obsidian':
        # A prism inset, cut with an irregular hand-faceted perimeter.
        points=[(53,26),(69,33),(79,46),(76,64),(67,77),(49,79),(33,72),(27,54),(36,34)]
        for i,p in enumerate(points):
            q=points[(i+1)%len(points)]
            poly(d,[(53,53),p,q],(*clr(['2E3349','25283B','41445F','1D1E2F','343852'][i%5]),208))
        line(d,points+[points[0]],(*f,53),.25)
        grad(im,m,['F0F4FF','8E9FC9','45567D','B1B8E0'])
        grad(im,mark(5.65),['EFEFFF','C9D4ED','586487'])
        line(d,[(48,30),(41,36),(33,42)],(*f,115),.3)
        star(d,67,37,1.55,(*f,190))
    elif name=='jade':
        for j in range(16):
            t=r.uniform(-34,126)
            points=[(i,t+.3*i+2.7*sin(i*.12+j)+1.3*sin(i*.32-j)) for i in range(108)]
            line(d,points,(*r.choice([g,f,e]),r.randint(13,36)),r.uniform(.14,.5))
        grad(im,mark(8.85),['73AF81','D6F8BB','69AD88','47806C'])
        grad(im,mark(6.8),['D9EEAF','97C390','D8F2B2','78BB99'])
        arc(d,53,53,19.25,206,282,(*f,153),.40)
        for i in range(6):
            x=44+i*3.2
            line(d,[(x,36.5),(x+.5,38.0)],(*g,144),.23)
    elif name=='denim':
        pad_pts=[(33,34),(72,33),(74,70),(70,77),(52,84),(33,77),(30,67)]
        poly(d,pad_pts,(*clr('142844'),101))
        line(d,pad_pts+[pad_pts[0]],(*g,177),.40)
        edge=mark(8.6); grad(im,edge,['836C50','D8B186','896F53'])
        grad(im,mark(6.8),['FFECC7','F7DB9D','CBAB78'])
        for i in range(46,316,8):
            ang=i*pi/180
            x,y=53+16*cos(ang),53+16*sin(ang)
            line(d,[(x-.47*sin(ang),y+.47*cos(ang)),(x+.47*sin(ang),y-.47*cos(ang))],(*e,245),.36,True)
        ellipse(d,60,53,1.6,1.6,(*e,147))
        for x,y in ((33,35),(71,35)):
            ellipse(d,x,y,.75,.75,(*f,144))
    elif name=='origami':
        # Segmented folded paper, with deliberate facet boundaries along the C.
        colors=['F1C3BA','FFE9D7','FFD9C7','FFF3DD','EFAFBD','FFE0D9','FFF2CE','FFD5C4']
        ang=[47,78,117,156,193,235,275,313]
        for j in range(len(ang)-1):
            def q(radius,i):
                h=ang[i]*pi/180
                return (53+radius*cos(h),53+radius*sin(h))
            p,q0,r0,s=q(20,j),q(20,j+1),q(11.8,j+1),q(11.8,j)
            poly(d,[p,q0,r0],(*clr(colors[j]),255))
            poly(d,[p,r0,s],(*clr(colors[j+1]),255))
            line(d,[p,r0],(*e,117),.22)
        poly(d,[(60,48.2),(64.2,52.8),(60,57.5),(55.8,53)],(*f,255))
        poly(d,[(60,48.2),(64.2,52.8),(60,57.5)],(*e,197))
        line(d,[(38,39),(47,33),(56,32)],(*f,72),.34)
    elif name=='hologram':
        for j in range(5):
            d.polygon([tuple(xy(p)) for p in ((22,58+j*3),(66+j,26),(72+j,26),(26,67+j*3))],
                      fill=(*clr(['CF9CF0','9AD9FC','75F9DD','F4ABF5','DFD0FF'][j]),28))
        paste(im,clr('F08FD6'),fx(shift(m,-1.5,.25),1.5,.52))
        paste(im,clr('8DF5E4'),fx(shift(m,1.2,-.7),1.6,.70))
        grad(im,mark(8.4),['FED3F7','66D5FE','D6FFBD','A9B1F4','F2A7E9'])
        grad(im,mark(6.55),['99FFF2','EBD7F9','B8F5EE','EBC9FF'])
        star(d,66,41,2.3,(*f,215));star(d,41,66,1.45,(*f,148))
        for y in range(35,73,2):
            line(d,[(31,y),(72,y)],(*f,17),.1)
    elif name=='porcelain':
        plate=Image.new('L',(N,N)); p=ImageDraw.Draw(plate); ellipse(p,54,53,26,26,255)
        paste(im,clr('374957'),fx(shift(plate,0,2.6),2.9,.37))
        grad(im,plate,['F8F5EA','E8EDF0','A9BBC2'],26,82)
        for radius,alpha in ((23.6,167),(22.6,70)):
            arc(d,54,53,radius,0,360,(*f,alpha),.32)
        grad(im,mark(6.8),['386EA3','155391','214479'],34,73)
        for a in range(18,360,32):
            h=a*pi/180
            w=h+.18
            x,y=54+21*cos(h),53+21*sin(h)
            ellipse(d,x,y,.51,.51,(*f,172))
            line(d,[(x,y),(54+22.6*cos(w),53+22.6*sin(w))],(*e,157),.33,True)
    elif name=='carbon':
        geom=[(53.5,25.6),(72,36.2),(72,45.6),(77.2,51.3),(77.2,62.6),(71.3,68),(71.3,71.6),(53.5,81.15),(30,67.4),(30,39.8)]
        line(d,geom+[geom[0]],(*f,87),.38)
        src=path(r=16)
        line(d,[src[i] for i in range(0,len(src),30)]+[src[-1]],(*e,230),10.1,True)
        line(d,[src[i] for i in range(0,len(src),30)]+[src[-1]],(*f,255),6.15,True)
        ellipse(d,60,53,3.45,3.45,(*f,255))
        for x in range(44,63,5):
            line(d,[(x,76),(x+1.5,75.2)],(*f,126),.6,True)
    elif name=='amber':
        body=Image.new('L',(N,N)); p=ImageDraw.Draw(body)
        ellipse(p,54,53,25.2,25.2,255)
        paste(im,clr('581E1A'),fx(shift(body,0,3.8),2,.76))
        grad(im,body,['D68636','F0A845','B86329','753D25','CB6C28'],26,82)
        for j in range(39):
            x,y=r.uniform(30,78),r.uniform(30,76)
            if (x-54)**2+(y-53)**2<22**2:
                q=r.uniform(.14,1.12);ellipse(d,x,y,q,q,(*f,r.randrange(20,96)))
        arc(d,54,53,24.6,201,290,(*f,201),.60)
        arc(d,54,53,24.0,29,114,(*f,98),.50)
        paste(im,clr('7B431E'),shift(mark(8.5),0,1.0))
        grad(im,mark(7.25),['FFF7CE','FFE0A1','D59453'])
    elif name=='blueprint':
        for i in range(9,105,3):
            c=(*f,37 if i%12==9 else 16)
            line(d,[(i,10),(i,99)],c,.17);line(d,[(10,i),(99,i)],c,.17)
        for rr in (10,16,21,24):
            arc(d,53,53,rr,0,360,(*e,154),.20)
        for x,y in ((31,32),(75,32),(31,74),(75,74)):
            line(d,[(x-1.5,y),(x+1.5,y)],(*f,156),.25);line(d,[(x,y-1.5),(x,y+1.5)],(*f,156),.25)
        paste(im,clr('1E446E'),mark(8.8))
        im.paste(f,(0,0,N,N),mark(4.4))
        arc(d,53,53,17.0,46,315,(*clr('EDF8FF'),220),.4)
    elif name=='terracotta':
        for j in range(2500):
            x,y=r.uniform(0,108),r.uniform(0,108);q=r.uniform(.04,.31)
            ellipse(d,x,y,q,q*.8,(*r.choice([e,f,g]),r.randint(10,57)))
        for rr,aa in ((24,138),(22.4,74)):
            arc(d,53,53,rr,0,360,(*e,aa),.67)
            arc(d,53,53,rr-.78,8,176,(*f,88),.28)
        for step in [2.2,1.65,1.1,.55]:
            paste(im,clr('6F3225'),shift(mark(8.25),0,step))
        grad(im,mark(8),['F5D19F','E9A77C','CD7D54','BA6749'])
        arc(d,53,53,19.1,155,287,(*f,169),.53)
        for h in [48,68,88,108,128]:
            ang=h*pi/180
            x,y=53+23.25*cos(ang),53+23.25*sin(ang)
            ellipse(d,x,y,.37,.37,(*f,170))
    return im

def preview_icon(im,size):
    # Crop like a home-screen's central viewport; use rounded square, not circle.
    # A 72dp window is slightly wider than the logo's 66dp guaranteed zone.
    crop=im.crop((171,171,853,853)).resize((size,size),Image.Resampling.LANCZOS)
    mask=Image.new('L',(size*3,size*3)); d=ImageDraw.Draw(mask)
    d.rounded_rectangle((0,0,size*3-1,size*3-1),radius=round(size*.195*3),fill=255)
    return crop,mask.resize((size,size),Image.Resampling.LANCZOS)

def sheet(styles, name, columns=4, cell=288, size=221, title='ORIGINAL LAUNCHER ICONS  /  SERIES 02'):
    width=64+columns*cell; height=112+((len(styles)+columns-1)//columns)*(cell-1)
    art=Image.new('RGB',(width,height),'#131923')
    dr=ImageDraw.Draw(art)
    titlefont=ImageFont.truetype('DejaVuSans.ttf',22)
    font=ImageFont.truetype('DejaVuSans.ttf',18)
    dr.text((32,28),'DEEPCOMMUNITY    /    '+title,fill='#E3EAF2',font=titlefont)
    dr.line((32,69,width-32,69),fill='#343E4B',width=2)
    for i,(k,p) in enumerate(styles):
        with Image.open(p) as im:
            e=im.crop((im.width//6,im.height//6,im.width-im.width//6,im.height-im.height//6))
            sample=e.resize((size,size),Image.Resampling.LANCZOS)
        # Supersampled rounded-square clip.
        m=Image.new('L',(size*3,size*3)); d=ImageDraw.Draw(m)
        d.rounded_rectangle((0,0,size*3-1,size*3-1),radius=round(size*.195*3),fill=255)
        mask=m.resize((size,size),Image.Resampling.LANCZOS)
        x=32+i%columns*cell+(cell-size)//2;y=89+i//columns*(cell-1)
        art.paste(sample,(x,y),mask)
        dr.text((x+size//2,y+size+15),TITLE.get(k,k.upper()),
                fill='#DBE5EF',font=font,anchor='mt')
    art.save(OUT/name,optimize=True)

def main():
    main=OUT/'master_png';copy=OUT/'icon_png'
    main.mkdir(exist_ok=True);copy.mkdir(exist_ok=True)
    outputs=[]
    hashes=set()
    for name in STYLES:
        image=draw(name)
        p=main/f'ic_dc_{name}.png'; q=copy/p.name
        image.save(p,optimize=True)
        image.resize((432,432),Image.Resampling.LANCZOS).save(q,optimize=True)
        outputs.append((name,p))
        for file,dim in ((p,N),(q,432)):
            with Image.open(file) as checked:
                assert checked.mode=='RGB' and checked.size==(dim,dim)
                checked.verify()
            digest=hashlib.sha256(file.read_bytes()).hexdigest()
            assert digest not in hashes
            hashes.add(digest)
    sheet(outputs,'primary_rounded_square_preview.png')
    earlier=OUT.parent/'dc-launcher-art'/'icon_png'
    old=list(sorted(earlier.glob('ic_dc_*.png')))
    if len(old)==20:
        old=[(p.stem.removeprefix('ic_dc_'),p) for p in old]
        sheet(old+outputs,'all_32_rounded_square_preview.png',columns=8,cell=246,size=199,title='32 LAUNCHER ICONS  /  ROUNDED-SQUARE PREVIEW')
    print(f'Generated and verified {len(outputs)} independent native masters and runtime copies.')

if __name__=='__main__':
    main()
