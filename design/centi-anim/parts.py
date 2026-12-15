from PIL import Image
import numpy as np, json
from scipy import ndimage
im=Image.open("../logo/centi-original.jpg").convert("L")
a=np.array(im); ink=a<128
lab,n=ndimage.label(ink)
cents=ndimage.center_of_mass(ink,lab,range(1,n+1))
sizes=ndimage.sum(ink,lab,range(1,n+1))
objs=ndimage.find_objects(lab)
# head = component with smallest min-x
head=min(range(n),key=lambda i:objs[i][1].start)
# chain by nearest neighbor from head
order=[head]; left=set(range(n))-{head}
while left:
    c=cents[order[-1]]
    nxt=min(left,key=lambda j:(cents[j][0]-c[0])**2+(cents[j][1]-c[1])**2)
    order.append(nxt); left.remove(nxt)
print("order",order)
# split thick body vs thin appendages via opening
Y,X=np.ogrid[-9:10,-9:10]; disk=(X*X+Y*Y)<=81
parts=[]
for rank,ci in enumerate(order):
    comp=lab==(ci+1)
    body=ndimage.binary_opening(comp,structure=disk)
    body=ndimage.binary_dilation(body,iterations=1)&comp
    # keep largest body piece
    bl,bn=ndimage.label(body)
    if bn>1:
        s=ndimage.sum(body,bl,range(1,bn+1)); body=bl==(1+int(np.argmax(s)))
    app=comp&~body
    al,an=ndimage.label(app)
    apps=[]
    for k in range(1,an+1):
        m=al==k
        if m.sum()<40: body|=m; continue
        # attach point = appendage pixel closest to body
        ys,xs=np.nonzero(m)
        bd=ndimage.distance_transform_edt(~body)
        j=int(np.argmin(bd[ys,xs])); apps.append((m,(int(xs[j]),int(ys[j]))))
    parts.append((rank,body,apps))
    print(rank,"body",int(body.sum()),"apps",[int(m.sum()) for m,_ in apps])
np.save("lab.npy",lab)
import pickle; pickle.dump([(r,b,[(m,p) for m,p in ap]) for r,b,ap in parts],open("parts.pkl","wb"))
# eye: hole in head body
hb=parts[0][1]; filled=ndimage.binary_fill_holes(hb); eye=filled&~hb
print("eye px",int(eye.sum()), ndimage.center_of_mass(eye))
np.save("eye.npy",eye)
# debug image: color parts
dbg=np.zeros(a.shape+(3,),np.uint8)+255
rng=np.random.default_rng(3)
for r,b,ap in parts:
    dbg[b]=rng.integers(40,200,3)
    for m,p in ap: dbg[m]=(230,40,40)
Image.fromarray(dbg).crop((260,320,770,720)).save("debug.png")
