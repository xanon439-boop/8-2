"""Project the user's city coordinates to Natural Earth for terrain classification.
Natural Earth is public-domain geographic data. Modern population is never used.
"""
from collections import Counter, defaultdict
import json, csv, re, sys, math
from pathlib import Path
from zipfile import ZipFile
from geometry import cities, BASE, ring, INFO, LAND, PORT
import shapefile
from elevation import raster,relief
from shapely.geometry import shape, Point, Polygon
from shapely import STRtree
from scipy.interpolate import LinearNDInterpolator
from scipy.spatial import cKDTree
import numpy as np

# Reference: https://hoi4.paradoxwikis.com/Terrain (land table).
# Width, movement, equipment attrition, attack, enemy air superiority, fort cap,
# sickness, supply flow penalty, truck attrition, temperature bias.
STATS={
 '平原':(70,0,0,0,0,5,0,0,0,0),
 '丘陵':(70,.5,0,-.25,-.05,5,0,.1,.2,-3),
 '森林':(60,.5,0,-.15,-.10,4,0,.08,.2,-1),
 '丛林':(60,.5,.2,-.30,-.25,3,1,.16,3,5),
 '沼泽':(50,1,.35,-.40,0,3,1,.16,4,0),
 '山地':(50,1,.30,-.50,-.10,4,0,.12,1,-7),
 '沙漠':(70,.05,.15,0,0,4,1,.14,.5,0),
 'citi':(80,.2,0,-.30,-.50,5,0,-.2,0,3),
}
# Keep the source's terrain tag order and four extra terrain types for editors
# and previous maps. They have no one-to-one equivalent in the reference.
EXTRA={'河流':(70,.25,0,-.30,0,5,0,.08,.2,0),
       '荒芜之地':(50,1,.3,-.5,0,3,0,.16,1,0),
       '小镇':STATS['平原'], '港口':STATS['citi']}
FIELDS=('frontlineCombatWidth','fMovementCost','frontlineAttrition','frontlineAttack',
        'frontlineEnemyAir','frontlineFortLimit','frontlineSickness',
        'frontlineSupplyPenalty','frontlineTruckAttrition','frontlineTemperature')
def generate(archive,out):
    out.mkdir(parents=True,exist_ok=True)
    with ZipFile(archive) as z:
        tags=z.read('terrain_types/Age_of_Civilizations').decode().strip(';').split(';')+['丛林','沼泽']
        assert set(tags)==set(STATS)|set(EXTRA)
        (out/'Age_of_Civilizations').write_text(';'.join(tags)+';')
        for tag in tags:
            template={'丛林':'森林','沼泽':'河流'}.get(tag,tag)
            data=json.loads(z.read(f'terrain_types/{template}.json'))
            data.update(zip(FIELDS,(STATS|EXTRA)[tag]))
            # Attack penalties are applied once by DivisionBalance. Do not stack
            # AoC's old defense bonus or an additional charge on the economy.
            data.update(fDefensiveModifier=0,fMilitaryUpkeepModifier=0,
                fEconomyGrowthModifier=0,fPopulationGrowthModifier=0,fBuildCostModifier=0,
                fBaseDevelopmentLevel=0,sName='城市' if tag=='citi' else tag)
            if tag in ('沼泽','丛林'):
                color=(.29,.44,.43) if tag=='沼泽' else (.075,.30,.14)
                data['oColor']=dict(zip(('fR','fG','fB'),color))
            (out/(tag+'.json')).write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')

def geolocate(src,xy):
    # The source map is a hand-adjusted projection. Learn a local inverse
    # from unambiguous place names instead of assuming a rectangular world.
    names=defaultdict(list)
    for r in shapefile.Reader(str(src/'ne_10m_populated_places.zip')).records():
        if r['NAME_ZH']:names[r['NAME_ZH'].removesuffix('市')].append((r['LONGITUDE'],r['LATITUDE']))
    matches={}
    for rank,n,x,y in cities(src):
        for lon,lat in names[n.removesuffix('市')]:
            if abs(lon-(x-2088)/12.2)<9 and abs(lat-(1600-y)/13.9)<12:
                matches[x,y]=(lon,lat)
    loc=np.array(list(matches),float)
    ref=np.array(list(matches.values()),float)
    for _ in range(2):
        dist,idx=cKDTree(loc).query(loc,k=8)
        delta=ref-np.column_stack(((loc[:,0]-2088)/12.2,(1600-loc[:,1])/13.9))
        ok=np.linalg.norm(delta-np.median(delta[idx],axis=1),axis=1)<2.1
        loc,ref=loc[ok],ref[ok]
    print('Geographic anchors',len(loc))
    result=LinearNDInterpolator(loc,ref)(xy)
    # For outlying islands use local extrapolation from the nearest anchor.
    bad=np.isnan(result).any(axis=1)
    nearest=cKDTree(loc).query(xy[bad])[1]
    result[bad]=ref[nearest]+(xy[bad]-loc[nearest])/np.array([12.2,-13.9])
    return result

def features(src):
    shapes=[];types=[]
    for rec in shapefile.Reader(str(src/'ne_10m_geography_regions_polys.zip')):
        t=rec.record['FEATURECLA']
        if t in ['Range/mtn','Foothills','Desert','Wetlands','Delta','Plain','Plateau']:
            geo=shape(rec.shape.__geo_interface__)
            shapes.append(geo if geo.is_valid else geo.buffer(0))
            types.append(t)
    return STRtree(shapes),types

# Lowland wetlands omitted or generalized at Natural Earth's global scale.
# Geographic ellipses, longitude, latitude, longitude radius, latitude radius.
WET=[(27.4,51.95,3.8,1.0),(24,52,1.2,.7),(30.6,51.4,1.4,.7),
    (78,59.2,7,2.7),(68,61.5,3.5,2.6),(124.6,49,1.6,1.1),(133,47,1.9,1.6),
    (-81,26.3,1.0,1.0),(-90.8,29.8,2.3,.84),(-82.2,30.9,.8,.7),
    (-84.2,53.2,5,2),(-95,55.9,2.7,1.6),(-57,-18.2,2.1,2.6),
    (-57,-28.2,1.5,1.65),(-65.3,-14.2,2.4,1.6),(-67,7.2,3,1.2),
    (-61,-3.1,4.5,.77),(-52.2,-1.1,2.8,1.2),(30.7,7.6,2.4,2.3),
    (22.6,-19.5,1.3,1.1),(18.8,-.3,1.8,1.6),(47,31.4,1.6,.8),
    (90,22.4,1.8,1.3),(105.7,10.25,1.3,1.15),(140,-7.4,2,1.45)]
# Large industrial and administrative cities in the 1930s. Existing urban
# provinces remain urban. A city marker can promote only its actual tile.
CITIES=set('''伦敦 伯明翰 格拉斯哥 曼彻斯特 利物浦 利兹 纽卡斯尔 巴黎 马赛 里昂 里尔
布鲁塞尔 安特卫普 阿姆斯特丹 鹿特丹 哥本哈根 斯德哥尔摩 柏林 汉堡 慕尼黑 德累斯顿
莱比锡 科隆 埃森 杜塞尔多夫 法兰克福 布雷斯劳 维也纳 布拉格 华沙 罗兹 布达佩斯
布加勒斯特 罗马 米兰 那不勒斯 都灵 马德里 巴塞罗那 里斯本 伊斯坦布尔 雅典
莫斯科 列宁格勒 圣彼得堡 基辅 哈尔科夫 敖德萨 斯大林格勒 高尔基 巴库
东京 大阪 神户 名古屋 横滨 京都 汉城 京城 上海 北平 北京 南京 天津 广州 武汉 汉口 沈阳 哈尔滨 香港
苏腊巴 巴达维亚 马尼拉 新加坡 仰光 加尔各答 孟买 马德拉斯 德里 开罗 亚历山大
纽约 费城 波士顿 巴尔的摩 匹兹堡 芝加哥 克利夫兰 底特律 圣路易斯 旧金山 洛杉矶
蒙特利尔 多伦多 墨西哥城 哈瓦那 里约热内卢 圣保罗 布宜诺斯艾利斯 圣地亚哥 蒙得维的亚 悉尼 墨尔本'''.split())

def terrain(base,src):
    data=list(map(json.loads,(base/'geometry.jsonl').open()))
    parents=list(map(int,(base/'parents').read_text().splitlines()))
    polys=[Polygon(ring(p)) for p in data];tree=STRtree(polys)
    original=[p[INFO]['sTerrainTAG'] for p in data]
    urban=set()
    for rank,n,x,y in cities(src):
        if rank>1 or n not in CITIES:continue
        pt=Point(x,y)
        ids=[i for i in tree.query(pt,predicate='covered_by') if data[i][PORT]>=-1]
        if ids:urban.add(min(ids,key=lambda k:(polys[k].area,k)))
    coords=geolocate(src,np.array([p.representative_point().coords[0] for p in polys]))
    ft,types=features(src)
    heights=raster(src/'elevation')
    rivers=[shape(r.shape.__geo_interface__) for r in shapefile.Reader(str(src/'ne_10m_rivers_lake_centerlines.zip')) if r.record['scalerank']<=5]
    rt=STRtree(rivers)
    reasons=Counter()
    with (base/'terrain.csv').open('w',encoding='utf-8-sig') as f:
        out=csv.writer(f)
        out.writerow(['地块','原地块','洲','原地形','新地形','参考经度','参考纬度','海拔中位值米','高差米','判定'])
        for i,p in enumerate(data):
            if p[PORT]<-1:continue
            lon,lat=coords[i]
            ref=Point(lon,lat)
            altitude,delta=relief(heights,lon,lat)
            features_here={types[t] for t in ft.query(ref,predicate='covered_by')}
            root=original[i]
            wet=any(((lon-x)/a)**2+((lat-y)/b)**2<1 for x,y,a,b in WET)
            low='Wetlands' in features_here or 'Delta' in features_here
            water=len(rt.query(ref,predicate='dwithin',distance=.45))>0
            mountain='Range/mtn' in features_here
            tropical=(-82<lon<-40 and -20<lat<14 or -95<lon<-75 and 6<lat<20 or
                -13<lon<32 and -10<lat<9 or 73<lon<99 and 6<lat<27 or
                95<lon<161 and -17<lat<25)
            close=Counter(original[j] for j in p[LAND] if parents[j]!=parents[i])
            common=close.most_common(1)[0][0] if close else '平原'
            if i in urban or root=='citi' and i<BASE:tag,why='citi','历史城市'
            elif root=='荒芜之地':tag,why=root,'原图荒地'
            elif root=='山地' and (i<BASE or mountain or close['丘陵']<2):tag,why='山地','原图山地'
            elif (wet or low and water) and not mountain and root not in ('沙漠','山地'):tag,why='沼泽','湿地与河口'
            elif root=='沙漠' or 'Desert' in features_here and root not in ('山地','森林','河流'):tag,why='沙漠','沙漠带'
            elif mountain and (root in ('山地','丘陵') or close['山地']>=1) and not low:tag,why='山地','山脉'
            elif root=='山地' or 'Foothills' in features_here or mountain and root not in ('森林','河流'):tag,why='丘陵','山麓'
            elif tropical and (root=='森林' or root in ('河流','港口','小镇') and common=='森林'):tag,why='丛林','热带林带'
            elif root in ('小镇','河流','港口','citi'):
                tag=common if common in ('平原','丘陵','森林','沙漠') and close[common]>=2 else '平原'
                why='河谷与聚落周边'
            elif i>=BASE and close[common]>=2 and common in ('平原','森林','丘陵') and root!=common:
                tag,why=common,'相邻地貌'
            else:tag,why=root,'原图地貌'
            if tag=='森林' and tropical:tag='丛林'
            # Reject mountain or wetland false positives in broad region
            # polygons. Sample terrain relief, not absolute elevation alone.
            if tag=='沼泽' and (altitude>850 or delta>420):
                tag,why=('山地' if delta>1150 else '丘陵' if delta>450 else '平原'),'湿地高程校正'
            elif tag not in ('citi','沼泽','荒芜之地'):
                if delta>1450 or delta>1080 and mountain:
                    tag,why='山地','高起伏山脉'
                elif tag=='山地' and delta<365 and altitude<1250:
                    tag,why=('平原' if delta<155 else '丘陵'),'山地起伏校正'
                elif tag=='丘陵' and delta<100 and altitude<400:
                    tag,why='平原','低平盆地'
                elif tag=='平原' and delta>750:
                    tag,why='丘陵','丘陵起伏'
            assert tag in STATS or tag=='荒芜之地'
            p[INFO]['sTerrainTAG']=tag
            out.writerow([i,parents[i],p[INFO]['iContinentID'],root,tag,round(lon,2),round(lat,2),round(altitude),round(delta),why])
            reasons[why]+=1
    print('terrain',Counter(p[INFO]['sTerrainTAG'] for p in data if p[PORT]>=-1))
    print('changed',sum(p[INFO]['sTerrainTAG']!=original[i] for i,p in enumerate(data)),reasons)
    with (base/'result.jsonl').open('w') as out:
        for p in data:print(json.dumps(p,ensure_ascii=False,separators=(',',':')),file=out)

if __name__=='__main__':
    base,src,archive,out=map(Path,sys.argv[1:])
    generate(archive,out)
    terrain(base,src)
