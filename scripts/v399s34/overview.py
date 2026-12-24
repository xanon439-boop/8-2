"""Render a data comparison, without game artwork or map tiles."""
import sys,json
from pathlib import Path
from PIL import Image, ImageDraw,ImageFont
from geometry import ring, INFO,PORT,BASE,cities
from collections import Counter
palette={'平原':'#d3c586','丘陵':'#ad925c','山地':'#8b7970','森林':'#63875b','丛林':'#286452',
         '沙漠':'#e6ae67','citi':'#c95843','沼泽':'#699799','河流':'#84a5b8','小镇':'#b68b70','港口':'#c7948c','荒芜之地':'#807669'}
def render(base,src,out):
    old=list(map(json.loads,(base/'provinces.jsonl').open()))
    new=list(map(json.loads,(base/'result.jsonl').open()))
    factor=2
    canvas=Image.new('RGB',(1800*factor,1770*factor),'#10222e')
    draw=ImageDraw.Draw(canvas)
    def title(x,y,s,size,color='#f0efe7'):
        font=ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc',size*factor,index=2)
        draw.text((x*factor,y*factor),s,font=font,fill=color)
    title(48,22,'1936    地块切分与地形分布',43)
    title(49,97,'亚洲  +1,300      欧洲  +1,000      北美  +700      南美  +1,000',26,'#c4d8dc')
    for j,(tag,color) in enumerate(list(palette.items())[:8]):
        x=50+168*j
        draw.rectangle((x*factor,174*factor,(x+20)*factor,194*factor),fill=color)
        title(x+30,163,'城市' if tag=='citi' else tag,25)
    title(48,225,'原图   /   6,596 格',28,'#b5c9d4');title(916,225,'新版   /   10,596 格',28,'#f2d8a2')
    for row,(name,u,v,width,marks) in enumerate([
       ('中欧',2070,808,294,['巴黎','柏林','布拉格','维也纳','华沙']),
       ('华北',3372,1022,280,['北京','天津','太原','济南','青岛']),
       ('北美五大湖',904,939,335,['芝加哥','多伦多','纽约','底特律']),
       ('巴西东南部',1281,1850,384,['圣保罗','里约热内卢','贝洛奥里藏特'])]):
        y0=283+row*355
        for x0,ps in ((48,old),(916,new)):
            scale=836*factor/width;panel=Image.new('RGB',(836*factor,338*factor),'#38566a')
            g=ImageDraw.Draw(panel)
            def xy(x,y):return round((x-u)*scale),round((y-v)*scale)
            for p in ps:
                if p[PORT]<-1 or max(p['lPointsX'])<u or min(p['lPointsX'])>u+width or max(p['lPointsY'])<v or min(p['lPointsY'])>v+338*factor/scale:continue
                pts=[xy(*a) for a in ring(p)]
                g.polygon(pts,fill=palette.get(p[INFO]['sTerrainTAG'],'#aaaca9'))
                g.line(pts+pts[:1],fill='#253a35',width=2)
            font=ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc',18*factor,index=2)
            for rank,n,x,y in cities(src):
                if n not in marks or rank>1:continue
                x1,y1=xy(x,y)
                if 15<x1<735*factor and 14<y1<322*factor:
                    g.ellipse((x1-7,y1-7,x1+7,y1+7),fill='#f3edcf',outline='#0a1930',width=3)
                    g.text((x1+12,y1-26),n,font=font,fill='#ffffff',stroke_width=4,stroke_fill='#182838')
            g.rectangle((0,0,160*factor,38*factor),fill='#142635')
            g.text((20,7),name,font=font,fill='#ffebb8')
            canvas.paste(panel,(x0*factor,y0*factor))
    title(48,1711,'根据地块边界和地形标签绘制。原图的河流、小镇和港口沿用独立色。',20,'#a4bec8')
    canvas.resize((1800,1770),Image.Resampling.LANCZOS).save(out)
if __name__=='__main__':render(*map(Path,sys.argv[1:]))
