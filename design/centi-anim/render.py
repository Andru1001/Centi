import numpy as np, pickle, math
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage
parts=pickle.load(open("parts.pkl","rb"))
eye=np.load("eye.npy")
X0,Y0,W,H=230,300,560,440   # crop region in 1024 space
PAD=60
def sprite(mask):
    ys,xs=np.nonzero(mask)
    x0,x1,y0,y1=xs.min()-PAD,xs.max()+PAD,ys.min()-PAD,ys.max()+PAD
    sub=mask[y0:y1,x0:x1]
    im=Image.fromarray((sub*255).astype(np.uint8),"L")
    return im,(x0,y0)
# build part list
segs=[]
for r,body,apps in parts:
    body=body.copy(); legs=[]
    for m,p in apps:
        if m.sum()<200: body|=m
        else: legs.append((m,p))
    cy,cx=ndimage.center_of_mass(body)
    segs.append(dict(r=r,body=sprite(body),c=(cx,cy),legs=[(sprite(m),p) for m,p in legs]))
ey,ex=ndimage.center_of_mass(eye)
eyer=math.sqrt(eye.sum()/math.pi)
N=len(segs)

def rot_paste(canvas,spr,origin,pivot,angle,dx,dy):
    im,(ox,oy)=spr
    px,py=pivot[0]-ox,pivot[1]-oy
    r=im.rotate(angle,resample=Image.BICUBIC,center=(px,py))
    canvas.paste(255,(int(round(ox+dx-X0)),int(round(oy+dy-Y0))),r)

def xform(pt,c,ang,dx,dy):
    a=math.radians(-ang)  # PIL rotate is counter-clockwise in image coords
    x,y=pt[0]-c[0],pt[1]-c[1]
    return (c[0]+x*math.cos(a)-y*math.sin(a)+dx, c[1]+x*math.sin(a)+y*math.cos(a)+dy)

def frame(mode,t):
    """returns L mask of centi for time t in [0,1)"""
    can=Image.new("L",(W,H),0)
    w=2*math.pi*t
    gdx=gdy=0; gang=0; blink=False; angry=False; squash=1.0
    for s in segs:
        r=s["r"]
        if mode=="idle":
            ph=w-r*0.55; dy=4*math.sin(ph); ang=1.5*math.cos(ph); leg=5*math.sin(w*2+r); ant=7*math.sin(w*2)
            blink= 0.80<t<0.86
        elif mode=="walk":
            ph=2*w-r*0.7; dy=7*math.sin(ph); ang=3*math.cos(ph); leg=16*math.sin(4*w+r*math.pi); ant=10*math.sin(4*w)
        elif mode=="happy":
            # two hops; each hop takes half the loop
            h=(t*2)%1.0
            hop=-60*math.sin(math.pi*min(h/0.7,1)) if h<0.7 else 0
            delay=r*0.012
            h2=((t-delay)*2)%1.0
            hop=-55*math.sin(math.pi*min(h2/0.7,1)) if h2<0.7 else 0
            dy=hop; ang=4*math.sin(2*math.pi*h2) if h2<0.7 else 0; leg=18*math.sin(6*w+r); ant=14*math.sin(4*w)
            blink= h2>0.75
        elif mode=="angry":
            shake=9*math.sin(16*w)*(1 if t<0.6 else 0.2)
            dy=0; ang=0; leg=4*math.sin(8*w+r); ant=-10+6*math.sin(8*w)
            angry=True
            s_dx=shake
        dx = s_dx if mode=="angry" else 0
        s["state"]=(dx,dy,ang,leg,ant)
    # legs / antennae first
    for s in segs:
        dx,dy,ang,leg,ant=s["state"]
        for i,(spr,attach) in enumerate(s["legs"]):
            a2=(ant if s["r"]==0 else leg*(1 if i%2==0 else -1))
            if s["r"]==0 and i==1: a2=-ant*0.8
            p=xform(attach,s["c"],ang,dx,dy)
            # move sprite so its attach follows body, then rotate about attach
            im,(ox,oy)=spr
            shifted=(im,(ox+p[0]-attach[0],oy+p[1]-attach[1]))
            rot_paste(can,shifted,(0,0),p,ang+a2,0,0) if False else None
            px,py=p[0]-(ox+p[0]-attach[0]),p[1]-(oy+p[1]-attach[1])
            rr=im.rotate(ang+a2,resample=Image.BICUBIC,center=(px,py))
            can.paste(255,(int(round(ox+p[0]-attach[0]-X0)),int(round(oy+p[1]-attach[1]-Y0))),rr)
    for s in segs:
        dx,dy,ang,leg,ant=s["state"]
        rot_paste(can,s["body"],None,s["c"],ang,dx,dy)
    # eye
    hs=segs[0]; dx,dy,ang,_,_=hs["state"]
    e=xform((ex,ey),hs["c"],ang,dx,dy)
    d=ImageDraw.Draw(can); cx,cy=e[0]-X0,e[1]-Y0
    if blink:
        d.ellipse((cx-eyer*1.15,cy-eyer*0.22,cx+eyer*1.15,cy+eyer*0.22),fill=0)
    else:
        d.ellipse((cx-eyer,cy-eyer,cx+eyer,cy+eyer),fill=0)
    if angry:
        # angry brow over eye + anger mark
        d.line((cx-eyer*2.2,cy-eyer*2.6,cx+eyer*1.6,cy-eyer*1.2),fill=0,width=12)
        mx,my=cx-70,cy-175
        for k in range(4):
            a=math.radians(45+90*k)
            d.arc((mx+18*math.cos(a)-16,my+18*math.sin(a)-16,mx+18*math.cos(a)+16,my+18*math.sin(a)+16),start=90*k+135-180,end=90*k+135-180+120,fill=255,width=9)
    if mode=="happy":
        h=(t*2)%1.0
        if 0.15<h<0.65:
            k=math.sin(math.pi*(h-0.15)/0.5)
            for (sx,sy,sz) in [(cx-90,cy-120,22),(cx+40,cy-150,16),(cx-150,cy-40,14)]:
                r=sz*k
                d.polygon([(sx,sy-r),(sx+r*0.3,sy-r*0.3),(sx+r,sy),(sx+r*0.3,sy+r*0.3),(sx,sy+r),(sx-r*0.3,sy+r*0.3),(sx-r,sy),(sx-r*0.3,sy-r*0.3)],fill=255)
    return can

def panel(mode,t,fg,bg,size=(380,300)):
    m=frame(mode,t).resize(size,Image.LANCZOS)
    out=Image.new("RGB",size,bg); out.paste(Image.new("RGB",size,fg),(0,0),m)
    return out

if __name__=="__main__":
    import sys
    FR=60
    modes=[("idle","1 · Reposo (siempre)"),("walk","2 · Caminando (al pasar cartas)"),("happy","3 · ¡Hecha! (al completar)"),("angry","4 · Easter egg (10 toques)")]
    try: font=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",18)
    except: font=ImageFont.load_default()
    for theme,fg,bg,txt in [("oscuro",(196,170,255),(20,18,24),(230,224,233)),("claro",(109,40,217),(251,248,255),(45,30,80))]:
        frames=[]
        for f in range(FR):
            t=f/FR
            sheet=Image.new("RGB",(800,700),bg); d=ImageDraw.Draw(sheet)
            for k,(mode,label) in enumerate(modes):
                x=(k%2)*400+10; y=(k//2)*350+10
                sheet.paste(panel(mode,t,fg,bg),(x,y+34))
                d.text((x+10,y+6),label,fill=txt,font=font)
            frames.append(sheet.convert("P",palette=Image.ADAPTIVE,colors=32))
        frames[0].save(f"centi-animado-{theme}.gif",save_all=True,append_images=frames[1:],duration=40,loop=0,optimize=True)
        frames[0].convert("RGB").save(f"check-{theme}.png")
    print("ok")
