"""Numerical elevation from Mapzen terrain tiles, zoom 3 (public AWS archive).
See https://github.com/tilezen/joerd/blob/master/docs/attribution.md .
No source tiles are shipped in the patch.
"""
import numpy as np
from PIL import Image
from pathlib import Path
import sys
from concurrent.futures import ThreadPoolExecutor
from subprocess import run

def fetch(root):
    root.mkdir(exist_ok=True)
    def tile(xy):
        x,y=xy
        f=root/f'{x}_{y}.png'
        if not f.is_file():
            run(['curl','--fail','--retry','2','--max-time','30','-sSL',
                f'https://s3.amazonaws.com/elevation-tiles-prod/terrarium/3/{x}/{y}.png',
                '-o',str(f)],check=True)
        with Image.open(f) as image:assert image.size==(256,256)
    with ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(tile,[(x,y) for x in range(8) for y in range(8)]))
def raster(root):
    out=np.empty((2048,2048),dtype=np.float32)
    for i in range(8):
        for j in range(8):
            with Image.open(root/f'{i}_{j}.png') as img:
                v=np.asarray(img,dtype=np.float32)
                out[j*256:(j+1)*256,i*256:(i+1)*256]=v[:,:,0]*256+v[:,:,1]+v[:,:,2]/256-32768
    return out
def relief(dem,lon,lat):
    x=int(((lon+180)%360)/360*2048)
    y=round((1-np.arcsinh(np.tan(np.radians(max(-84,min(84,lat)))))/np.pi)*1024)
    area=dem[max(y-4,0):y+5,max(x-4,0):x+5]
    land=area[area>0]
    if len(land)<3:return 0,0
    low,med,high=np.percentile(land,[10,50,95])
    return med,high-low

if __name__=='__main__':fetch(Path(sys.argv[1])/'elevation')
