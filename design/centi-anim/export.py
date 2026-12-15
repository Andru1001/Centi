import numpy as np, pickle, json, math, os
from PIL import Image
from scipy import ndimage
gray=np.array(Image.open("../logo/centi-original.jpg").convert("L")).astype(np.float32)
alpha_full=np.clip((235-gray)/(235-30),0,1)   # soft ink coverage
parts=pickle.load(open("parts.pkl","rb"))
eye=np.load("eye.npy")
out="parts"; os.makedirs(out,exist_ok=True)
# label map of hard masks: segment bodies, legs
masks=[]; meta=[]
for r,body,apps in parts:
    body=body.copy(); legs=[]
    for m,p in apps:
        if m.sum()<200: body|=m
        else: legs.append((m,p))
    masks.append(("seg%02d"%r,body,None,r))
    for i,(m,p) in enumerate(legs):
        kind="antenna" if r==0 else "leg"
        masks.append(("%s%02d_%d"%(kind,r,i),m,p,r))
lab=np.zeros(gray.shape,np.int32)
for k,(name,m,p,r) in enumerate(masks): lab[m]=k+1
# assign every soft-ink pixel to nearest hard part (for antialiased edges)
dist,(iy,ix)=ndimage.distance_transform_edt(lab==0,return_indices=True)
near=lab[iy,ix]; near[dist>4]=0
X0,Y0=260,320  # origin offset for manifest coordinates
manifest=dict(source="design/logo/centi-original.jpg",origin=[X0,Y0],size=[520,400],parts=[])
for k,(name,m,p,r) in enumerate(masks):
    region=(near==k+1)
    a=alpha_full*region
    # keep eye hole transparent in head
    ys,xs=np.nonzero(region)
    x0,x1,y0,y1=xs.min()-2,xs.max()+3,ys.min()-2,ys.max()+3
    sub=(a[y0:y1,x0:x1]*255).astype(np.uint8)
    img=Image.new("LA",(x1-x0,y1-y0),255); img.putalpha(Image.fromarray(sub))
    img.convert("RGBA").save(f"{out}/centi_{name}.png",optimize=True)
    cy,cx=ndimage.center_of_mass(m)
    e=dict(name=f"centi_{name}",kind=name[:3] if name.startswith("seg") else name.split("0")[0].rstrip("_"),
           segmentIndex=r,left=int(x0-X0),top=int(y0-Y0),width=int(x1-x0),height=int(y1-y0),
           pivot=[round(cx-X0,1),round(cy-Y0,1)])
    if p is not None: e["attach"]=[p[0]-X0,p[1]-Y0]
    manifest["parts"].append(e)
ey,ex=ndimage.center_of_mass(eye)
manifest["eye"]=dict(center=[round(ex-X0,1),round(ey-Y0,1)],radius=round(math.sqrt(eye.sum()/math.pi),1))
manifest["notes"]="Coordenadas en píxeles del recorte 520x400 (origen=origin en la imagen de 1024). segmentIndex 0 = cabeza, 11 = cola. kind: seg | leg | antenna. pivot = centro de masa del segmento; attach = punto de unión de pata/antena con su segmento. Sprites blancos con alfa suave: teñir con ColorFilter."
json.dump(manifest,open(f"{out}/centi_manifest.json","w"),indent=1,ensure_ascii=False)
print(len(masks),"parts"); 
