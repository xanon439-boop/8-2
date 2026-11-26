import json,math,sys
P=json.load(open('/home/claude/w/cities/proj.json'))
cx=P['cx']; cy=P['cy']
def yof(lat): return sum(c*lat**(len(cy)-1-i) for i,c in enumerate(cy))
def latof(y):
    lo,hi=-85.0,89.0
    # y decreases with lat (north up)
    for _ in range(60):
        m=(lo+hi)/2
        if yof(m)>y: lo=m
        else: hi=m
    return (lo+hi)/2
def lonof(x): return (x-cx[1])/cx[0]
def box(lat,lon,a,b,c,d): return a<=lat<=b and c<=lon<=d
def andes(lat):
    pts=[(12,-72),(5,-75.5),(0,-78),(-5,-79),(-10,-76.5),(-15,-72),(-20,-68.5),(-25,-68.5),(-30,-70),(-35,-70.3),(-40,-71.3),(-46,-72),(-55,-70)]
    for (a,b),(c,d) in zip(pts,pts[1:]):
        if c<=lat<=a: return b+(d-b)*(a-lat)/(a-c)
    return None
def terrain(lat,lon):
    # ---- 山地
    if box(lat,lon,45.6,47.8,6.0,13.8): return '山地'          # 阿尔卑斯
    if box(lat,lon,42.3,43.2,-1.8,2.6): return '山地'          # 比利牛斯
    if box(lat,lon,41.2,43.8,39.5,48.5): return '山地'         # 高加索
    if box(lat,lon,37.3,41.0,38.5,45.5): return '山地'         # 亚美尼亚高原
    if box(lat,lon,42.5,44.6,16.0,20.2): return '山地'         # 迪纳拉山
    if box(lat,lon,47.8,49.6,19.0,24.5): return '山地'         # 喀尔巴阡北段
    if box(lat,lon,45.2,46.0,22.5,26.0): return '山地'         # 南喀尔巴阡
    if box(lat,lon,30.0,36.3,-9.5,9.5) and lat>31.5-0.0*lon: 
        if box(lat,lon,30.0,34.5,-9.5,2.0) or box(lat,lon,34.5,36.3,-2,9.5): return '山地'  # 阿特拉斯
    if box(lat,lon,58.5,70.5,5.0,16.5) and lon< 5+ (lat-58)*0.9+6: return '山地'      # 斯堪的纳维亚山脉（挪威一侧）
    if box(lat,lon,27.5,36.5,74.0,100.5): return '山地'        # 喜马拉雅 / 青藏
    if box(lat,lon,33.0,37.6,62.0,74.0): return '山地'         # 兴都库什 / 阿富汗
    if box(lat,lon,38.5,44.5,69.0,86.0) and not box(lat,lon,39,42.5,76,86): return '山地'  # 天山 / 帕米尔
    if box(lat,lon,46.5,52.5,84.0,99.0): return '山地'         # 阿尔泰 / 萨彦
    if box(lat,lon,22.5,33.0,97.0,104.0) and not box(lat,lon,29,32,103,108): return '山地'  # 横断山 / 云贵西部
    if box(lat,lon,28.0,36.0,46.0,56.0) and (lon-46) < (36-lat)*1.25+3 and (lon-46) > (36-lat)*1.25-4: return '山地'  # 扎格罗斯
    if box(lat,lon,6.0,15.0,35.5,42.0): return '山地'          # 埃塞俄比亚高原
    if box(lat,lon,13.0,17.5,43.0,46.0): return '山地'         # 也门高原
    a=andes(lat)
    if a is not None and -56<=lat<=12 and abs(lon-a)<2.6:
        if box(lat,lon,-27,-18,-71.5,-68.0): return '沙漠'    # 阿塔卡马
        return '山地'
    if box(lat,lon,37.0,49.5,-115.5,-105.0): return '山地'     # 落基山
    if box(lat,lon,49.0,60.0,-128.0,-114.0): return '山地'     # 加拿大落基山 / 海岸山脉
    if box(lat,lon,36.0,49.0,-123.0,-118.5) and not box(lat,lon,35,40.5,-122.5,-119): return '山地'  # 内华达 / 喀斯喀特
    if box(lat,lon,58.0,70.0,-150.0,-128.0): return '山地'     # 阿拉斯加
    if box(lat,lon,17.0,26.0,-106.0,-98.5) and not box(lat,lon,20,25,-104,-100): return '山地'  # 马德雷山脉
    if box(lat,lon,33.0,46.0,128.5,146.0): return '山地'       # 日本（沿海另判港口）
    if box(lat,lon,-47.0,-34.0,166.0,179.0): return '山地'     # 新西兰
    # ---- 沙漠
    if box(lat,lon,16.0,30.5,-17.0,34.0) and not box(lat,lon,22,31.5,30.5,32.6): return '沙漠'  # 撒哈拉（尼罗河谷除外）
    if box(lat,lon,15.0,32.0,34.0,60.0) and not box(lat,lon,13,17.5,43,46): 
        if not box(lat,lon,29,37,38.5,48.5) or box(lat,lon,29,34,38.5,43): return '沙漠'  # 阿拉伯 / 叙利亚沙漠
    if box(lat,lon,29.0,36.5,51.5,62.0): return '沙漠'         # 伊朗高原中部
    if box(lat,lon,24.0,29.5,62.0,66.0): return '沙漠'         # 俾路支
    if box(lat,lon,24.0,29.5,69.0,74.0): return '沙漠'         # 塔尔
    if box(lat,lon,37.0,45.5,52.0,68.0): return '沙漠'         # 卡拉库姆 / 克孜勒库姆
    if box(lat,lon,36.0,42.5,76.0,92.0): return '沙漠'         # 塔克拉玛干
    if box(lat,lon,38.5,45.5,92.0,112.0): return '沙漠'        # 戈壁
    if box(lat,lon,-28.0,-17.0,11.5,16.0): return '沙漠'       # 纳米布
    if box(lat,lon,-27.5,-19.0,18.0,25.5): return '沙漠'       # 卡拉哈里
    if box(lat,lon,-32.0,-19.0,119.5,143.0) and not (lon>140 and lat>-21): return '沙漠'  # 澳大利亚内陆
    if box(lat,lon,35.5,42.5,-120.0,-111.5): return '沙漠'     # 大盆地
    if box(lat,lon,30.5,36.0,-117.0,-108.0): return '沙漠'     # 美国西南
    if box(lat,lon,25.0,32.5,-116.0,-104.0): return '沙漠'     # 墨西哥北部
    if box(lat,lon,-50.0,-39.0,-70.0,-64.0): return '平原'     # 巴塔哥尼亚草原
    # ---- 丘陵
    hills=[(55.5,58.8,-6.5,-3.0),(50.0,52.5,-4.5,-2.5),(44.4,46.2,1.8,4.6),(48.0,51.0,7.5,13.5),(49.0,50.8,13.5,17.5),
           (38.0,42.5,-7.5,-1.5),(40.0,44.5,19.5,28.0),(37.5,44.0,11.0,16.5),(38.5,41.0,31.0,38.5),(46.0,47.6,22.5,26.5),
           (33.0,45.5,-85.0,-76.0),(50.0,68.0,56.0,61.0),(34.0,39.5,104.0,112.5),(21.5,30.5,108.0,121.0),(34.0,43.0,124.0,130.0),
           (12.0,22.5,74.0,82.5),(18.0,28.0,92.0,99.0),(13.0,22.5,99.0,108.0),(-10.0,4.0,29.0,38.0),(-25.0,-12.0,-50.0,-40.0),
           (-38.0,-13.0,146.0,152.5),(-30.0,-23.0,25.0,32.0),(-24.0,-13.0,44.5,48.5),(-15.0,-8.0,13.0,20.0),(10.0,22.0,-90.0,-84.0),
           (5.0,12.0,-75.0,-68.0),(5.5,18.5,120.0,126.0),(32.0,37.5,-7.5,-1.0),(42.0,48.0,128.0,134.0),(27.0,34.0,66.0,71.0)]
    for h in hills:
        if box(lat,lon,*h): return '丘陵'
    # ---- 森林
    if lat>=52.0 and lon>=55.0 and lat<=67.0: return '森林'       # 西伯利亚针叶林
    if box(lat,lon,55.0,70.0,10.0,55.0): return '森林'            # 北欧 / 俄罗斯北部
    if box(lat,lon,49.0,61.0,-128.0,-55.0) and not box(lat,lon,49,54.5,-114,-96): return '森林'  # 加拿大针叶林
    if box(lat,lon,42.0,49.0,-125.0,-120.0): return '森林'        # 太平洋西北
    if box(lat,lon,29.0,45.0,-90.0,-67.0): return '森林'          # 美国东部
    if box(lat,lon,-18.0,6.0,-76.0,-45.0): return '森林'          # 亚马孙
    if box(lat,lon,-8.0,9.0,-17.0,31.0) and not box(lat,lon,7,9,-17,31): return '森林'  # 西非 / 刚果雨林
    if box(lat,lon,-12.0,25.0,92.0,155.0) and not box(lat,lon,13,22.5,99,108): return '森林'  # 东南亚 / 印尼 / 新几内亚
    if box(lat,lon,43.0,54.0,126.0,141.0): return '森林'          # 东北 / 远东
    if box(lat,lon,-25.0,-13.0,47.0,51.0): return '森林'          # 马达加斯加东部
    if box(lat,lon,-34.0,-23.0,-58.0,-48.0): return '森林'        # 巴西南部
    if box(lat,lon,-26.0,-18.0,-64.0,-57.0): return '森林'        # 查科
    if box(lat,lon,8.0,22.0,-92.0,-77.0): return '森林'           # 中美洲
    if box(lat,lon,43.0,55.0,-2.0,30.0) and (lat>53 or 45<=lat<=48.5 and lon>14): pass
    # ---- 北极 / 苔原
    if lat>67.0: return '平原'
    if lat>60.0 and lon<-55: return '平原'
    return '平原'

EXTRA_FOREST=[(51.0,56.5,23.0,33.0),(53.5,56.0,14.0,23.0),(49.5,51.5,4.5,6.5),(47.5,49.0,7.5,9.5),(41.5,45.5,26.5,29.0),(42.0,44.5,21.0,26.0)]
KEEP={'小镇','河流','荒芜之地'}
NORMAL={'citi':'小镇','desert':'沙漠','plains':'平原','jungle':'森林'}
def assign(row):
    pid,x,y=row[0],int(row[1]),int(row[2])
    tag=row[11] if len(row)>11 else ''
    sea=int(row[12]) if len(row)>12 else 0
    if tag in ('', 'null', None) or len(row)<=11: return tag, 'skip'
    if tag in NORMAL: return NORMAL[tag], 'normalize'
    if tag in KEEP: return tag, 'keep'
    if tag=='港口' and sea>0: return tag, 'keep'
    lat,lon=latof(y),lonof(x)
    t=terrain(lat,lon)
    if t=='平原':
        for b in EXTRA_FOREST:
            if box(lat,lon,*b): t='森林'; break
    return t, 'geo'
