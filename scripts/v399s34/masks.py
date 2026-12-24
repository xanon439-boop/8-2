"""Partition original libGDX masks, preserving their outside pixels at all scales."""
from collections import defaultdict
from pathlib import Path
import json, struct, sys, zlib
import numpy as np
from zipfile import ZipFile
from geometry import BASE, PORT, ring

stats=defaultdict(int)
SCALES=(1,3,4,5,7)
def box(p):
    return min(p['lPointsX']),min(p['lPointsY']),max(p['lPointsX']),max(p['lPointsY'])

def pixels(p,scale):
    x,y,X,Y=box(p)
    width,height=(X-x)*scale,(Y-y)*scale
    # Same half-open winding and Java integer truncation as Game.pathContains.
    mask=np.zeros((height,width+1),dtype=np.uint8)
    pts=[((u-x)*scale,(v-y)*scale) for u,v in ring(p)]
    for (a,b),(c,d) in zip(pts,pts[-1:]+pts[:-1]):
        if d==b:continue
        yy=np.arange(min(b,d),max(b,d))
        xx=a+np.trunc((c-a)*(yy-b)/(d-b)).astype(int)
        mask[yy,xx]^=1
    return np.bitwise_xor.accumulate(mask[:,:width],axis=1).astype(bool)

def pack(data):
    h,w=data.shape
    raw=np.empty((h,w,2),dtype=np.uint8)
    raw[:,:,0]=data*255;raw[:,:,1]=data*254
    return zlib.compress(struct.pack('>iii',w,h,2)+raw.tobytes(),6)

def unpack(blob,p,s):
    raw=zlib.decompress(blob);w,h,t=struct.unpack('>iii',raw[:12])
    x,y,X,Y=box(p)
    assert (w,h,t)==((X-x)*s,(Y-y)*s,2)
    return np.frombuffer(raw,np.uint8,offset=13)[::2].reshape(h,w)!=0

def partition(src,old,parts,s):
    x,y,X,Y=box(old)
    occupied=unpack(src,old,s)
    labels=np.zeros_like(occupied,dtype=np.int32)
    tiles=[]
    for k,p in parts:
        u,v,U,V=box(p)
        rect=np.s_[(v-y)*s:(V-y)*s,(u-x)*s:(U-x)*s]
        tile=labels[rect]
        tile[pixels(p,s)]=k+1
        tiles.append((k,rect))
    # Adjacent raster edges can differ by one pixel. Assign holes to a
    # touching part inside its own bounds, never outside the old silhouette.
    labels[~occupied]=0
    for k,rect in tiles:
        tile=labels[rect]
        if np.any((tile==0)&occupied[rect]):
            near=np.pad(tile==k+1,1)
            close=near[:-2,1:-1]|near[2:,1:-1]|near[1:-1,:-2]|near[1:-1,2:]
            tile[(tile==0)&occupied[rect]&close]=k+1
    for k,rect in tiles:
        tile=labels[rect]
        tile[(tile==0)&occupied[rect]]=k+1
    # The original editor sometimes pads one extra row outside the whole
    # outline. Only the pixels inside child bounding boxes can be drawn.
    outside=(labels==0)&occupied
    if np.any(outside):
        assert (labels[outside]==0).all()
        stats[s]+=int(np.count_nonzero(outside))
    for k,rect in tiles:
        data=labels[rect]==k+1
        assert data.any()
        yield k,pack(data)

def main(base,src):
    old=list(map(json.loads,(base/'provinces.jsonl').open()))
    new=list(map(json.loads,(base/'geometry.jsonl').open()))
    ids=defaultdict(list)
    for j,i in enumerate(map(int,(base/'parents').read_text().splitlines())):ids[i].append(j)
    crc={}
    with ZipFile(src/'one.zip') as z, ZipFile(base/'masks.zip','w') as out:
        for s in SCALES:
            root=f'data/scales/provinces/{s}/'
            for i,group in ids.items():
                if root+str(i) not in z.NameToInfo:
                    assert old[i][PORT]<-1
                    continue
                data=z.read(root+str(i))
                x,y,X,Y=box(old[i])
                if old[i][PORT]>=-1 and struct.unpack(">iii",zlib.decompressobj().decompress(data,12))!=((X-x)*s,(Y-y)*s,2):
                    data=pack(pixels(old[i],s))
                seq=[(i,data)] if len(group)==1 else partition(data,old[i],[(k,new[k]) for k in group],s)
                for k,blob in seq:
                    out.writestr(root+str(k),blob)
                    if new[k][PORT]>=-1:
                        plane=unpack(blob,new[k],s)
                        crc.setdefault(k,[]).extend((zlib.crc32(blob),zlib.crc32(plane.tobytes())))
            print('scale',s,'clipped padding',stats[s],flush=True)
    (base/'crc.json').write_text(json.dumps(crc))

if __name__=='__main__': main(*map(Path,sys.argv[1:]))
