"""将国别插画或原创蚀刻图案嵌入徽章，以 64 像素为一格组成游戏图集。"""
from functools import lru_cache
from io import BytesIO
from pathlib import PurePosixPath
import re
import xml.etree.ElementTree as ET
from zipfile import ZipFile

from PIL import Image, ImageColor, ImageDraw, ImageFilter

CELL = 64
SCALE = 2
SIZE = CELL * SCALE
GRID = 8
RESAMPLE = Image.Resampling.LANCZOS

# 首项是珐琅底色，后三项按本国缎带从左到右排列。
COLOURS = {
    "ger": ("#424951", "#27292d", "#e0d8c5", "#a4463e"),
    "fra": ("#713d36", "#424f75", "#e5d6bb", "#b7443d"),
    "eng": ("#7a3d37", "#9c3f39", "#ead9bc", "#a74a39"),
    "can": ("#644345", "#ae5147", "#dbc9a7", "#913d3b"),
    "aus": ("#365b59", "#373739", "#dcb35d", "#484346"),
    "rus": ("#465a46", "#ded9bb", "#557999", "#a04a45"),
    "usa": ("#354f65", "#b35b52", "#e4d8bd", "#567690"),
    "jap": ("#62494b", "#e8d9bc", "#ad4b44", "#e8d9bc"),
    "jap_subject": ("#615265", "#d0c1a8", "#a35a51", "#d0c1a8"),
    "any": ("#4e5952", "#657563", "#cebb88", "#657563"),
    "__v146_generic": ("#4e5952", "#607069", "#cebb88", "#607069"),
    "__v147_generic": ("#4e5952", "#5b7171", "#cebb88", "#5b7171"),
}

# 先辨识具体装备、机构和工程，再处理较宽的学说或阵营用词。
PATTERNS = [
    ("parachute",r"paratroop|airborne|airlanding|teishin|screaming eagles|infanterie de l.air|空降|伞兵|挺进团"),
    ("carrier",r"aircraft carrier|naval carrier|fleet carrier|carrier effort|flugzeugträger|航母|航空母舰"),
    ("sub",r"submarine|untersee|u boot|elektroboot|wolfpack|rudel|潜艇|狼群"),
    ("port",r"shipyard|dockyard|naval base|naval yard|harbour|海军基地|港口|造船|船坞|造舰"),
    ("bomber",r"bomber|bombing|bombardment|bombardier|轰炸|俯冲"),
    ("rocket",r"rocket|jet propulsion|jet tech|rds 1|喷气|火箭|导弹"),
    ("radar",r"radar|radiosonde|air observer|radial|雷达|对空警戒|探测系统"),
    ("radio",r"radio|signals|telegraph|communications|broadcast|通信|电台|广播"),
    ("tank",r"armour|armor|tank|panzer|char de|装甲|坦克|机械化骑兵"),
    ("truck",r"motor|automobile|mechanis|mechaniz|vehicle|车辆|汽车|机械化|摩托化"),
    ("artillery",r"artillery|howitzer|guns?\b|firepower|火炮|火力|炮兵|榴弹|枪炮"),
    ("rifle",r"rifle|armaments?|munition|arms factor|步枪|兵工厂|军备|武装|枪械|步兵装备"),
    ("fort",r"fortress|fortif|bunker|ostwall|防线|堡垒|筑垒|要塞|岸防"),
    ("plane",r"aircraft|aviation|fighter|aerial|aeroplane|aeronaut|pilot|air force|flying|luf[t]|飞行|空军|航空|战斗机|空中|制空"),
    ("ship",r"battleship|cruiser|destroyer|frigate|warship|舰艇|巡洋舰|战列舰|驱逐舰|军舰"),
    ("anchor",r"naval|marine|navy|flotte|maritime|ocean|海军|海运|海上|舰队|海权|航运"),
    ("rail",r"rail|railway|铁道|铁路|火车"),
    ("bridge",r"bridge|infrastructure|motorways?|roads|highway|公路|桥梁|基础设施|筑路"),
    ("lightning",r"electric|power grid|hydroelectric|水电|供电|电气|电力"),
    ("oil",r"petroleum|refiner|油田|燃油|石油|炼油|\boil\b"),
    ("mine",r"excavat|mines?|coal|steelworks|raw material|矿产|冶金|铁矿|煤|钢铁厂|采掘"),
    ("grain",r"agrar|agricultur|farm|peasant|rural|harvest|food|countryside|农业|农民|农村|乡村|耕|粮食|农场"),
    ("factory",r"factory|factories|industrial|industry|production|manufactur|zaibatsu|cartel|工厂|工业|生产|财阀|卡特尔"),
    ("coins",r"bank|tax|credit|investment|market|econom|budget|trade|financ|debt|money|经济|金融|资本|贸易|财|拨款|基金|预算|投资|银行"),
    ("atom",r"atomic|nuclear|uranium|nucleus|nucle|原子|核能|核装置|铀"),
    ("flask",r"research|science|chemistry|scientific|laborator|科研|科学|化学|实验|技术革新"),
    ("medical",r"medic|hospital|disease|welfare|pension|health|医疗|卫生|疾病|救济|医院|福利|养老"),
    ("book",r"educat|curriculum|university|school|academy|literature|学会|学术|教育|大学|训练学校|学院|文学"),
    ("chronicle",r"newspaper|press|propaganda|news|宣传|报刊|舆论|出版"),
    ("spy",r"espionage|spy|intelligence|crypt|infiltra|secret police|counterintell|情报|特务|密探|密码|秘密警察|渗透"),
    ("ballot",r"election|suffrage|vote|ballot|referendum|选举|公投|投票|选票|普选"),
    ("crown",r"\bking\b|royal|emperor|monarch|queen|tsar|kaiser|imperial family|皇室|皇帝|国王|君主|沙皇|王冠|王室"),
    ("church",r"church|catholic|religion|orthodox|christian|papal|教会|东正教|宗教|基督教|天主教"),
    ("scales",r"judic|legal|justice|civil right|judg|court|tribunal|法院|法律|司法|权利|平权|法庭"),
    ("scroll",r"constitution|legislation|ordinance|decree|\bact\b|\bbill\b|amendment|法案|宪法|宪政|法令|立法|议案|条令|宣言"),
    ("parliament",r"parliament|congress|diet|cabinet|council|duma|committee|minister|ministry|bureau|议会|内阁|委员会|国务|会议|部门|总局|代表大会"),
    ("union",r"cooperat|joint|ally|alliance|pact|reconcil|treaty|negotiat|partner|diplomat|协同|协商|联合|结盟|盟友|条约|合作|谈判|协定|伙伴"),
    ("people",r"labou?r|worker|mobilis|mobiliz|conscri|popular|union|socialis|party|工人|工会|民众|劳动|征兵|工党|群众|动员|政党"),
    ("house",r"housing|urban|local|municip|reconstruction|重建|城市|住宅|市政|地方建设"),
    ("mountain",r"alpine|mountain|highland|ural|caucas|山地|高地|高加索|阿尔卑斯|乌拉尔"),
    ("globe",r"world|international|continental|global|federation|europe|世界|国际|全球|欧洲|联邦|大陆"),
    ("compass",r"expedition|explor|missions?|colon|border|overseas|foreign|frontier|远征|边疆|海外|殖民|出访|代表团|边境"),
    ("wheel",r"logistics|supply|transport|train service|后勤|运输|补给"),
    ("flag",r"independ|liberat|patriot|republic|homeland|nation|解放|独立|共和|爱国|祖国|民族"),
    ("torch",r"revolut|victory|triumph|spirit|future|革命|胜利|精神|未来"),
    ("medal",r"veteran|officer|hero|guard|decoration|军官|将领|英雄|近卫|勋|老兵"),
    ("target",r"strateg|tactic|doctrine|operation|offensi|breakthrough|战术|战略|进攻|学说|突破|行动"),
    ("shield",r"defen[cs]|protect|secur|police|stabil|安全|防御|保卫|安定|稳定|警察|保护"),
    ("swords",r"warfare|combat|warring|\bwar\b|battle|attack|military|战斗|战争|战役|军事|突击"),
    ("helmet",r"infantry|army|division|soldier|陆军|步兵|军队|士兵|兵团|骑兵"),
    ("flame",r"crisis|purge|destroy|black|crush|清除|清洗|镇压|危机|黑色"),
    ("flower",r"culture|women|artistic|peace|文化|女性|妇女|和平"),
]
RULES = [(symbol,re.compile(pattern,re.I)) for symbol,pattern in PATTERNS]
BACKUP = {"pol":"parliament", "mil":"helmet", "ind":"factory", "navy":"anchor",
          "air":"plane","research":"flask","supply":"wheel","land":"mountain"}

def motif(node, artwork):
    name = (node["id"] + " " + node["name"]).replace("_", " ")
    for candidate in (name, " ".join(artwork.get("symbols", [])).replace("_", " ")):
        for symbol, pattern in RULES:
            if pattern.search(candidate): return symbol
    return next((v for k,v in BACKUP.items() if k in node.get("image","").lower()), "pen")

def family(symbol):
    for label, group in (
            ("force","tank truck artillery rifle fort swords helmet shield plane bomber parachute rocket target tent"),
            ("sea","anchor ship carrier sub port wheel"),
            ("industry","factory gear wrench rail bridge house coins grain oil mine lightning"),
            ("science","book flask atom radar radio"),
            ("society","people union medical church torch chronicle flower flame"),
            ("state","ballot scroll parliament scales crown globe compass flag medal mountain spy pen")):
        if symbol in group.split(): return label
    raise ValueError(symbol)

def rgb(value): return ImageColor.getrgb(value)

def light(colour, step):
    return tuple(max(0,min(255,c+step)) for c in colour)

def coordinates(points):
    return [(int(x*SCALE),int(y*SCALE)) for x,y in points]

def colour_stripes(draw, points, colour):
    draw.polygon(coordinates(points), fill=colour)

@lru_cache(maxsize=None)
def backing(tree, group, tier):
    enamel, *ribbon = COLOURS[tree]
    colour = rgb(enamel)
    surface = Image.new("RGBA",(SIZE,SIZE))
    draw = ImageDraw.Draw(surface)
    corners = {"sea":8,"industry":6,"science":10,"state":12,"society":9,"force":6}[group]
    if group=="force":
        outline=[(8,7),(18,5),(46,5),(56,7),(55,37),(48,49),(32,57),(16,49),(9,37)]
    else:
        outline=[(5+corners,5),(59-corners,5),(59,5+corners),(56,43),(47,51),(32,55),(17,51),(8,43),(5,5+corners)]
    shadow=[(x+1,y+2) for x,y in outline]
    draw.polygon(coordinates(shadow),fill=(18,23,24,212))
    draw.polygon(coordinates(outline),fill="#524837")
    draw.line(coordinates(outline+[outline[0]]),fill="#dbc18c",width=2*SCALE,joint="curve")
    inner=[(32+(x-32)*0.91,29+(y-29)*0.90) for x,y in outline]
    mask=Image.new("L",surface.size); ImageDraw.Draw(mask).polygon(coordinates(inner),fill=255)
    shade=Image.new("RGBA",surface.size); painter=ImageDraw.Draw(shade)
    for y in range(SIZE):
        delta=round(14-36*(y/SIZE))
        painter.line((0,y,SIZE,y),fill=light(colour,delta))
    surface.paste(shade,(0,0),mask)
    ink=ImageDraw.Draw(surface)
    ink.line(coordinates(inner+[inner[0]]),fill="#282f2e",width=SCALE,joint="curve")
    for x in (8,56):
        ink.ellipse((int((x-1)*SCALE),14*SCALE,int((x+1)*SCALE),16*SCALE),fill="#b6a47d")
    # 上沿铆钉和下沿国别绶带。主图保持完整的透明外轮廓。
    ink.line(coordinates([(15,6),(44,6)]),fill="#eee0b4",width=SCALE)
    for i in range(3):
        x=13+i*12
        colour_stripes(ink,[(x,49),(x+12,49),(x+11,54),(x,53)],ribbon[i])
    ink.line(coordinates([(12,48.5),(50,48.5)]),fill="#292c29",width=SCALE)
    ink.line(coordinates([(14,54),(32,57),(50,54)]),fill="#b89b6c",width=SCALE)
    for i in range(tier):
        x=32+(i-(tier-1)/2)*4
        ink.polygon(coordinates([(x,56),(x+1.4,58),(x,60),(x-1.4,58)]),fill="#dbbf82")
    return surface

class Atelier:
    def __init__(self, directory):
        self.archive = ZipFile(directory/"artwork.zip")
        self.etchings = Image.open(directory/"emblems.png").convert("RGBA")
        ns = {"s":"http://www.w3.org/2000/svg"}
        groups = ET.parse(directory/"emblems.svg").findall("./s:defs/s:g", ns)
        self.slots = {g.get("id"):i for i,g in enumerate(groups)}
        self.used = set()
        self.repeats = {}

    def close(self):
        self.archive.close()

    @lru_cache(maxsize=192)
    def illustration(self, path):
        if PurePosixPath(path).is_absolute() or ".." in PurePosixPath(path).parts: raise ValueError(path)
        with self.archive.open(path) as f: icon=Image.open(BytesIO(f.read())).convert("RGBA")
        return icon.crop(icon.getchannel("A").getbbox())

    def etching(self,symbol):
        slot=self.slots[symbol]; side=self.etchings.width//GRID
        x,y=slot%GRID*side,slot//GRID*side
        return self.etchings.crop((x,y,x+side,y+side))

    def render(self, tree, node, art):
        symbol=motif(node,art)
        group=family(symbol)
        tier=1+min(2,max(0,int(node.get("row",0)))//4)
        face=backing(tree,group,tier).copy()
        path=art.get("path")
        source = self.illustration(path) if path else self.etching(symbol)
        size=(53,43) if path else (45,43)
        resize=min(size[0]*SCALE/source.width,size[1]*SCALE/source.height)
        image=source.resize((max(1,round(source.width*resize)),max(1,round(source.height*resize))),RESAMPLE)
        x=(SIZE-image.width)//2; y=round(27*SCALE-image.height/2)
        shadow=Image.new("RGBA",image.size,(10,14,15,0))
        shadow.putalpha(image.getchannel("A").filter(ImageFilter.GaussianBlur(SCALE)))
        face.alpha_composite(shadow,(x+SCALE,y+SCALE)); face.alpha_composite(image,(x,y))
        # 原作共用主图时，边饰区分同一系列的多个节点。
        series=(tree,path or symbol,group,tier)
        variant=self.repeats.get(series,0)
        self.repeats[series]=variant+1
        draw=ImageDraw.Draw(face)
        if variant:
            for j in range(8):
                if variant & (1<<j):
                    xx=9+(j//2)*2 if j%2==0 else 55-(j//2)*2
                    draw.line(coordinates([(xx,39),(xx+(-2 if j%2 else 2),43)]),fill="#efcf8b",width=SCALE)
        result=face.resize((CELL,CELL),RESAMPLE)
        key=result.tobytes()
        if key in self.used: raise ValueError("国策徽章没有区分："+node["id"])
        self.used.add(key)
        return result
