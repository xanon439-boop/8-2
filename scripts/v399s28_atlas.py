"""Rebuild urban1936.json from five cities*.json files, or emit Java on stdout.

    python -B scripts/v399s28_atlas.py /path/to/input
    python -B scripts/v399s28_atlas.py > UrbanAtlas399s28.java

The input lists locations only. These are artistic weights for a 1936 map.
Neither source-file order, political status nor present population ranks cities.
"""
import argparse
from collections import defaultdict
import hashlib
import json
from pathlib import Path
import re
import sys

ATLAS = Path(__file__).resolve().parents[1] / "assets/UI/v399s28/urban1936.json"
FILES = ("cities.json", "cities_1.json", "cities_2.json", "cities_3.json", "cities_4.json")
# The map format permits unquoted keys, trailing commas, and two absent x/y
# separators (哥印拜陀 and 库奥皮奥). Match whole records and verify row counts.
CITY = re.compile(r'\{\s*Name:\s*"([^"]+)"\s*,\s*x:\s*(\d+)\s*,?\s*y:\s*(\d+)\s*,?\s*\}')

# Original x followed by exact map label. Each pair must identify exactly one
# location. Many translated labels are shared, e.g. London, Canton, Rome.
# Original labels are retained even where the 1936 city had a different name.
# 7–10 are metropolitan / industrial anchors, 3–6 local centers and satellites.
# Explicit scores override proximity, particularly for postwar development.
GROUPS = {
    "英国中北部煤钢、纺织与造船带": {
        9: "2035格拉斯哥 2051利物浦 2063曼彻斯特 2064伯明翰",
        8: "2065纽卡斯尔",
        7: "2069桑德兰 2070莱斯特 2082金斯顿 2052爱丁堡 2047加的夫",
        6: "2032佩斯利 2037斯旺西 2053敦提 2061阿伯丁",
        5: "2047雷克瑟姆 2081林肯",
    },
    "英格兰南部与泰晤士河口": {
        10: "2085伦敦",
        7: "2055布里斯托尔 2069南安普顿",
        6: "2084布莱顿 2036普利茅斯",
        5: "2088剑桥 2071牛津 2102诺威奇 2098伊普斯威奇",
    },
    "爱尔兰港口": {7: "2016贝尔法斯特", 6: "2013都柏林", 4: "1987软木塞"},
    "北法、低地港口和煤田": {
        9: "2141鹿特丹",
        8: "2125里尔 2147阿姆斯特丹 2141布鲁塞尔 2154列日",
        7: "2153艾恩德霍芬 2148乌得勒支",
        6: "2114敦克尔克 2153亨克 2107加莱 2158阿纳姆 2124布鲁日",
        5: "2147那慕尔 2143布雷达 2168格罗宁根",
    },
    "塞纳河与法国地区中心": {
        10: "2117巴黎",
        8: "2148里昂 2154马赛",
        7: "2090勒阿弗尔 2101鲁昂 2080波尔多 2068南特",
        6: "2105图卢兹 2161土伦 2175尼斯 2137兰斯 2115亚眠 2182斯特拉斯堡",
        5: "2033布雷斯特 2149第戎 2110奥尔良 2177牟罗兹 2156格勒诺布尔",
    },
    "莱茵、鲁尔、萨尔和洛林": {
        9: "2178多特蒙德 2171科隆",
        8: "2194法兰克福",
        7: "2172萨尔布吕肯",
        6: "2184锡根 2190比勒费尔德 2179米恩斯特 2163梅斯 2164南希 2189卡尔斯鲁厄",
        5: "2162卢森堡 2177科布伦茨 2189海德尔堡",
    },
    "德国北部港口、柏林与萨克森": {
        10: "2252柏林",
        9: "2209汉堡",
        8: "2238莱比锡 2255德累斯顿",
        7: "2243开姆尼斯 2194不来梅 2207汉诺威 2228马格德堡 2265什切青",
        6: "2210基尔 2246波茨坦 2222爱尔福特 2202卡塞尔 2218吕贝克 2234罗斯托克",
    },
    "南德、瑞士和多瑙河上游": {
        9: "2287维也纳",
        8: "2200斯图加特 2229慕尼黑 2320布达佩斯",
        7: "2223纽伦堡 2192苏黎士",
        6: "2215奥格斯堡 2181巴塞尔 2164日内瓦 2261林茨 2275格拉茨",
        5: "2207乌尔姆 2178伯恩 2208维茨堡",
    },
    "波希米亚、西里西亚和波兰": {
        8: "2264布拉格 2342华沙 2324Łódź 2319比托姆",
        7: "2310俄斯特拉发 2290布尔诺 2315格但斯克 2294威洛克",
        6: "2338加里宁格勒 2294波茨纳 2332克拉克 2382利沃夫 2251普莱兹 2298布拉迪斯拉发",
        5: "2313格丁尼亚 2321琴斯托霍瓦 2306比得哥煦 2363卢布林 2271利贝雷茨",
    },
    "斯堪的纳维亚与波罗的海": {
        8: "2241哥本哈根 2310斯德哥尔摩",
        7: "2234哥特堡 2221奥斯陆",
        6: "2393赫尔辛基 2382里加 2248马尔姆奥斯",
        5: "2378坦佩雷 2153卑尔根 2211奥尔胡斯 2391塔林 2396维尔纽斯",
        4: "2333基律纳 2289纳尔维克 2381考那斯",
        3: "1820雷克雅维克 2323特罗姆瑟",
    },
    "意大利工业三角与半岛": {
        9: "2200米兰",
        8: "2181都灵 2198热那亚 2240罗马 2263那不勒斯",
        7: "2225博洛尼亚 2225佛罗伦萨 2241威尼斯",
        6: "2252巴勒莫 2221维罗纳 2234帕多瓦 2269卡塔尼亚 2298塔兰托 2293巴里",
        5: "2206贝加莫 2214里窝那 2216帕尔马 2208皮亚琴察",
        2: "2245拉蒂纳",
    },
    "伊比利亚半岛": {
        8: "2114巴塞罗那 2040马德里",
        7: "1978里斯本 2052毕尔巴鄂 2081巴伦西亚",
        6: "1983波尔图 2011塞维利亚 2077萨拉戈萨",
        5: "2034马拉加 2017吉洪 2038桑坦德 2012卡迪兹 1984阿科鲁尼亚",
    },
    "巴尔干、爱琴海和黑海港口": {
        7: "2407布加勒斯特 2378雅典 2441君士坦丁堡",
        6: "2337贝尔格莱德 2283萨格勒布 2373索非亚 2368塞萨洛尼基 2418伊兹密尔",
        5: "2313萨拉热窝 2266里耶卡 2265卢布尔雅那 2427加拉茨 2435康斯坦萨",
        4: "2488安卡拉 2442布尔萨 2474宗古尔达克",
    },
    "苏联西部与中央工业区": {
        9: "2547莫斯科 2461圣彼得堡",
        7: "2623诺夫哥罗德尼",
        6: "2573雅罗斯拉夫尔 2585伊万诺沃 2545图拉 2424明斯克 2566沃罗涅日",
        5: "2523特维尔 2563奥列霍沃-祖耶沃 2544波多利斯克 2578阿尔汉格尔斯克 2478斯摩棱斯克 2509布良斯克",
        4: "2490摩尔曼斯克 2544谢尔普霍夫",
    },
    "顿巴斯、第聂伯河与高加索": {
        8: "2530哈尔科夫 2458基辅 2698巴库",
        7: "2515第聂伯罗彼得罗夫斯克 2547顿涅茨克 2574顿河畔罗斯托夫 2461敖德萨",
        6: "2545马里乌波尔 2635第比利斯 2643格罗兹尼",
        5: "2501塞瓦斯托波尔 2479梅克莱夫 2563克拉斯诺达尔 2601巴统 2630耶瑞万",
        2: "2557北顿涅茨克",
    },
    "伏尔加、乌拉尔及西伯利亚工业节点": {
        7: "2632伏尔加格勒 2839车里雅宾斯克 2805马尼格诺斯克 3101新西伯利亚",
        6: "2703萨马拉 2646萨拉托夫 2688喀山 2776烫发 2983鄂木斯克 3139克麦罗沃",
        5: "2737伊热夫斯克 2770Ufa 2673阿斯特拉罕 3363伊尔库茨克 3223克拉斯诺亚尔斯克 3132托木斯克 2978卡拉干达",
        4: "3474赤塔 2803奥尔斯克 2864秋明 2760奥伦堡",
    },
    "中亚及远东铁路和港口": {
        6: "2933塔什干 3705海参崴",
        5: "3742伯力 2905撒马尔罕",
        4: "3025阿拉木图 3649海兰泡 3760共青城 2799阿什哈巴德",
    },
    "美国东北港口与纺织、制造业": {
        10: "1175纽约",
        9: "1159费城 1209波士顿",
        7: "1206普罗维登斯 1191哈特福德 1138华盛顿 1153斯克兰顿",
        6: "1177奥尔巴尼 1166特伦顿 1138哈里斯堡",
        5: "1173波基普西 1167大西洋城 1134亚历山大",
    },
    "五大湖、芝加哥与俄亥俄河谷": {
        10: "1008芝加哥",
        9: "1065底特律 1080克利夫兰 1103匹兹堡",
        8: "1005密尔沃基 1109多伦多 974圣路易斯",
        7: "1063托莱多 1130罗切斯特 1027印第安纳波利斯 1064哥伦布 1036路易斯维尔",
        6: "1059弗林特 1033大急流城 1150锡拉库扎 1100伊利 1081广州",
        5: "1088伦敦 1047兰辛 1037韦恩堡 1086查尔斯顿 981皮奥里亚 987麦迪逊",
    },
    "圣劳伦斯河、加拿大内陆与美国中西部": {
        8: "1180蒙特利尔",
        7: "940明尼阿波利斯 942圣保罗 925堪萨斯州",
        6: "1155渥太华 1211魁北克 892温尼伯 905奥马哈 794丹佛 954德卢斯",
        5: "683卡尔加里 687埃德蒙顿 933得梅因 904塔尔萨市 885俄克拉何马城 887威奇塔 1089萨德伯里",
    },
    "美国南部与墨西哥湾": {
        7: "978新奥尔良 914休斯敦 896达拉斯 1046亚特兰大 1017伯明翰",
        6: "1132里士满 980孟斐斯 1019纳什维尔 875圣安东尼奥市",
        5: "1092夏洛特 1102查尔斯顿 1087萨凡纳 1082杰克逊维尔 1072坦帕 1100迈阿密 924博蒙特 1039查塔努加",
        3: "1086奥兰多",
    },
    "北美西岸与内陆铁路": {
        9: "631洛杉矶",
        8: "584旧金山",
        7: "583西雅图 577波特兰 571温哥华",
        6: "648圣地亚哥 711盐湖城 150檀香山",
        5: "642斯波坎 593萨克拉曼多 588里士满 570维多利亚 778埃尔帕索",
        4: "709菲尼克斯 615弗雷斯诺",
        1: "672拉斯维加斯",
    },
    "墨西哥、中美及加勒比": {
        8: "867墨西哥",
        7: "1074哈瓦那",
        6: "816瓜达拉哈拉 853蒙特雷",
        5: "878普埃布拉 904韦拉克鲁斯 884坦皮科 1273圣胡安@1400 1111巴拿马城 1144金斯顿 974瓜地马拉市",
        4: "990圣萨尔瓦多 1053圣乔斯 1154古巴圣地亚哥 1196太子港 1229圣多明各 1329西班牙港",
    },
    "安第斯及南美北部": {
        7: "1140利马 1215圣地亚哥",
        6: "1176波哥大 1263加拉加斯",
        5: "1158梅德林 1167巴兰基利亚 1103瓜亚基尔 1248拉巴斯 1189康塞普西翁",
        4: "1144卡利 1123基多 1206阿雷基帕 1223安托法加斯塔 1209卡维马斯",
    },
    "巴西沿海、拉普拉塔河与潘帕斯": {
        9: "1366布宜诺斯艾利斯",
        8: "1550里约热内卢 1512圣保罗",
        7: "1394蒙得维的亚 1339罗萨里奥",
        6: "1296科尔多瓦 1370拉普拉塔 1456阿雷格里港 1653累西腓 1612萨尔瓦多",
        5: "1488贝勒姆 1504坎皮纳斯 1543贝洛哈里桑塔 1480库里提巴 1337圣达菲 1316布兰卡湾",
        4: "1348马瑙斯 1378阿苏西尼 1604福塔莱萨 1375马德普拉塔",
        1: "1476哥尼亚",
    },
    "北非、尼罗河与苏伊士运河": {
        8: "2470开罗",
        7: "2452亚历山大港",
        6: "2126阿尔及尔 2212突尼斯 2001卡萨布兰卡",
        5: "2479塞得港 2467吉萨 2246的黎波里",
        4: "2007拉巴特 2027非斯 1988马拉喀什 2168君士坦丁 2334班加西 2487喀土穆",
    },
    "南非矿区、铜带与港口": {
        7: "2428约翰内斯堡",
        6: "2311开普敦 2463德班",
        5: "2430比勒陀利亚 2396伊丽莎白港",
        4: "2385金伯利 2404布隆方丹 2424东伦敦 2482马普托 2421卢本巴希 2429基特韦 2435布拉瓦约",
    },
    "非洲地区港市和商贸节点": {
        5: "2126拉各斯 1875达喀尔",
        4: "2083阿克拉 2130伊巴丹 2537内罗毕 2569蒙巴萨岛 2565达累斯萨拉姆 2272金沙萨 2248罗安达 2561亚的斯亚贝巴 2666安塔那那利佛 2563阿斯马拉",
        3: "2037阿比让 2189卡诺 2171哈科特港 2202杜阿拉 2465哈拉雷 2484坎帕拉 2564桑给巴尔 1924弗里敦",
    },
    "西亚商埠与早期油区": {
        6: "2627巴格达 2714德黑兰",
        5: "2516海法 2517耶路撒冷 2523贝鲁特 2531大马士革 2540阿勒颇 2677阿巴丹 2670巴士拉 2638亚丁",
        4: "2717伊斯法罕 2650大不里士 2629基尔库克 2612摩苏尔 2706麦纳麦 2566吉达 2575麦加",
        2: "2657利雅得 2672科威特城 2764迪拜 2525安曼",
        1: "2755阿布扎比 2718多哈 2698达曼",
    },
    "英属印度铁路、棉纺、黄麻与钢铁": {
        8: "2981孟买 3164加尔各答",
        7: "3068金奈",
        6: "2973艾哈迈达巴德 2909卡拉奇 2996拉合尔 3030新德里 3048海得拉巴 3068坎普尔 3137詹谢普尔 3067科伦坡",
        5: "2992浦那 3036班加罗尔 3077勒克瑙 3053那格浦尔 3191达卡 3211吉大港 3101瓦腊纳西 3040阿格拉 2978苏拉特",
        4: "3013斋浦尔 3014印多尔 3130巴特那 3030哥印拜陀 3043马杜赖 2959白沙瓦 2922海得拉巴 3051蒂鲁吉拉伯利 3021高知",
    },
    "京津、华北煤矿与山东港口": {
        8: "3523天津",
        7: "3513北京",
        6: "3562青岛 3534唐山 3520济南",
        5: "3466太原 3575烟台 3492石家庄 3525徐州",
        4: "3481郑州 3477大同 3496张家口 3521枣庄 3503保定",
    },
    "东北铁路与港口": {
        7: "3600沈阳 3577大连 3637哈尔滨",
        6: "3623长春",
        5: "3607丹东 3603齐齐哈尔 3569锦州",
        4: "3526满洲里市 3673牡丹江 3602铁岭",
    },
    "沪宁杭、长江航运与内地商埠": {
        9: "3576上海",
        7: "3542南京 3487武汉",
        6: "3564杭州 3576宁波 3392重庆 3360成都",
        5: "3568南通 3470长沙 3506南昌 3421西安 3344昆明",
        4: "3522安庆 3447宜昌 3522景德镇 3377泸州 3364兰州 3392贵阳",
    },
    "珠江口、东南沿海及台湾": {
        7: "3475广州 3486香港",
        6: "3576台北",
        5: "3478澳门 3532厦门 3549福州 3562高雄 3560台南",
        4: "3565台中 3563温州 3435桂林 3412南宁",
    },
    "京滨、阪神、东海道及日本港市": {
        10: "3799东京 3748大阪",
        9: "3741神户 3766名古屋",
        8: "3751京都",
        7: "3685福冈 3710广岛",
        6: "3783静冈 3761四日市 3727冈山 3810函馆 3820札幌 3813仙台 3791新潟 3805千叶",
        5: "3691熊本 3687鹿儿岛 3753大津 3790前桥 3798崎玉 3762金泽 3746舞鹤 3825釜石 3714松山",
    },
    "朝鲜半岛铁路和港口": {
        7: "3643首尔",
        6: "3668釜山 3628平壤",
        5: "3663大邱 3647元山 3678清津 3649咸兴",
        4: "3612新义州 3651大田 3642光州",
    },
    "东南亚商港、种植业和锡矿": {
        7: "3358新加坡 3569马尼拉",
        6: "3395雅加达 3465泗水 3259仰光 3317曼谷 3392西贡",
        5: "3331吉隆坡 3383河内 3404万隆 3348三宝垄 3367巨港 3294棉兰 3604宿务",
        4: "3264曼德勒 3439日惹 3516巴厘巴板 3549望加锡 3587伊洛伊洛 3339马六甲",
    },
    "澳新东南港市": {
        8: "3934悉尼 3859墨尔本",
        6: "3958布里斯班 3781阿德莱德 3944纽卡斯尔 4222奥克兰",
        5: "3502珀斯 4225惠灵顿 4196克赖斯特彻奇 3931伍伦贡",
        4: "4172达尼丁 3887霍巴特",
        2: "3910堪培拉",
    },
    "北美铁路、矿业与港口": {
        4: "774萨斯卡通 799里贾纳 1272圣约翰 1343悉尼 1435圣约翰",
        3: "616基洛纳 606坎卢普斯 856布兰登 989桑德贝 1051索斯特.玛丽 1083蒂明斯",
        2: "249安克雷奇 276费尔班克斯 439朱诺",
    },
    "东北欧、伏尔加及亚洲铁路节点": {
        5: "2692基洛夫 2675乌里扬诺夫斯克 2635奔萨 2455维帖布斯克",
        4: "2575沃洛格达 2582弗拉迪米尔 2571梁赞 2528卡卢加 2590科斯特罗马 3112巴尔瑙尔 3403乌兰乌德",
        3: "2400奥卢 2401拉赫蒂 2425库奥皮奥 3678雅库茨克 2960阿斯塔纳 3156乌鲁木齐 3395乌兰巴托",
    },
    "东亚及南洋地区港市": {
        5: "3804秋田 3812青森 3817盛冈 3823苫小牧 3830旭川 3468玛琅",
        4: "3657那霸 3371金边 3718尾道 3723高知 3701大分 3438湛江 3282毛淡棉 3316巴东",
        3: "3438海口 3383天水市 3390南充 3554呼伦贝尔 3529山打根 3412岘港 3343万象 3296清迈 3565碧瑶 3438古晋",
    },
    "非洲、西亚及大洋洲地区中心": {
        4: "2814马什哈德 2728设拉子 2535胡姆斯 2528的黎波里 2932喀布尔 2395伊拉克利翁 3813布罗肯希尔",
        3: "2484阿斯旺 2466亚西乌特 2483奥姆杜曼 2064库马西 2063塔科拉迪 1919科纳克里 1988巴马科 1956蒙罗维亚 2792路易港 3881汤斯维尔 4270苏瓦",
    },
    # Small towns within reach of several centers should stay subordinate.
    "工业区周边小镇": {
        3: "2253滕普林 2262施韦特 2190布里隆 2160马尔梅迪 2277合恩 2176奥斯塔 3765古乔 3726真庭市 3752串本町 3774托伊恩 1031哥伦布 578契哈利斯",
        2: "2048布雷马 1175蒙特朗布朗",
    },
    "战后兴建或当时尚无明显聚落": {
        0: ("1496布拉斯利亚 1487帕尔马斯 1444马林亚 1314圭亚那城 1019坎昆 995贝尔莫潘 "
            "1099圣露西港 433伊努维克 2175阿布贾 2410威尔科姆 2505沙姆沙伊赫 "
            "2602伏尔加顿斯克 3026新乌连戈伊 3017下瓦尔托夫斯克 2858拜科努尔 2718阿克套 "
            "3124克拉玛依 3331攀枝花 3332金昌市 3399乌海 3367白银市 3382达尔汗 3281额尔德尼 "
            "2980伊斯兰堡 2975甘地加尔 3152杜尔加布尔 3262内比都 3361西哈努克市 3479帕兰卡拉亚"),
    },
    # Explicit y checks for the postwar mining and railway towns. Coordinates
    # come from this map, not geographic longitudes / latitudes.
    "战后矿业、铁路及资源开发新城": {
        0: ("3453艾哈尔@598 3426北贝加尔斯克@799 3472米尔尼@667 3337伊斯特·伊利姆斯克@768 "
            "3613涅留恩格里@780 3341萨扬斯克@840 2458科斯托穆克沙@614 2789武克蒂尔@621 "
            "3559哈尼@772 2470扎里切斯克@563 2905阿尔卡雷克@904 2734扎纳奥津@1022 "
            "2856乌奇库杜克@1038 2864扎拉夫尚@1052 2883纳沃伊@1079 3359额尔登特 "
            "1261谢弗维尔@828 1131马塔加米@919 1148乌米贾克@798 842林恩湖@791 "
            "889汤普森@810 1246加尼翁@890 1260费尔蒙@871 955兰金因莱特@660 "
            "582麦肯齐@824 1262拉布拉多@867 1416纳维拉伊@1955 1401锡诺普@1799 "
            "1499帕拉戈米纳斯@1682 1478古鲁皮@1798 2175阿尔利特 2514埃拉特 2679海夫吉 "
            "2732鲁韦斯 2746谢拜油田 2691乌德利亚耶 2671胡赖斯 3762蒂米卡镇 4048霍尼亚拉 3759纽兰拜 3660库努纳拉 "
            "3581特尔佛 3526帕拉卜杜 3550纽曼 3482卡尔巴里"),
    },
    "水域、自然地标或超出原图": {
        0: "3424抚仙湖 1205马拉开波湾 4680阿格苏 3876乌什基湾 1113罗根河 1379卡巴莱博河 1415伊瓜苏瀑布 2237达加多高原",
    },
}

# Broad fallbacks for *unlisted* settlements. Approximate original map extents,
# not national borders. In particular the map stretches Europe considerably.
# Sparse arctic, desert and island settlements must not create uniform grids.
BACKGROUNDS = (
    ("欧洲城镇", 3, 1960, 2400, 770, 1130),
    ("欧洲北部与东缘", 2, 1940, 2640, 640, 1130),
    ("北美东部", 3, 930, 1230, 985, 1190),
    ("北美城镇", 2, 555, 1300, 940, 1260),
    ("中美洲及加勒比", 2, 780, 1320, 1260, 1500),
    ("南美洲东南部", 2, 1270, 1580, 1890, 2170),
    ("南亚城镇", 2, 2950, 3220, 1200, 1540),
    ("东亚城镇", 2, 3400, 3680, 1040, 1350),
    ("日本列岛", 3, 3680, 3820, 1090, 1210),
    ("北非沿海", 2, 1970, 2220, 1120, 1200),
    ("偏远及零星聚落", 1, 0, 4440, 550, 2600),
    ("极地及图外", 0, 0, 8192, 0, 2600),
)


def read_cities(root):
    cities = defaultdict(list)
    sources = {}
    for name in FILES:
        path, = root.rglob(name)
        raw = path.read_bytes()
        data = raw.decode("utf-8-sig")
        records = CITY.findall(data)
        if not records or len(records) != data.count("Name:"):
            raise ValueError("Unparsed city records in " + name)
        sources[name] = {"sha256": hashlib.sha256(raw).hexdigest(), "records": len(records)}
        for label, x, y in records:
            point = (int(x), int(y))
            if label not in cities[point]:
                cities[point].append(label)
    if len(cities) != 3941 or sum(s["records"] for s in sources.values()) != 3947:
        raise ValueError("Expected the five original Earth city lists")
    return cities, sources


def manual_scores(cities):
    locations = defaultdict(list)
    for (x, y), labels in cities.items():
        for label in labels:
            key = str(x) + label
            locations[key].append((x, y))
            locations[key + "@" + str(y)].append((x, y))
    fixed = {}
    for region, tiers in GROUPS.items():
        for weight, names in tiers.items():
            for key in names.split():
                if len(locations[key]) != 1 or locations[key][0] in fixed:
                    raise ValueError("Missing, ambiguous or repeated urban center: " + key)
                fixed[locations[key][0]] = weight, region
    return fixed


def score(x, y, anchors, fixed):
    if (x, y) in fixed:
        weight, region = fixed[x, y]
        return weight, region, "fixed"
    base, region = next((w, r) for r, w, left, right, top, bottom in BACKGROUNDS
                        if left <= x < right and top <= y < bottom)
    # Only hand-picked historical centers are allowed to spread light.
    # A second nearby center reinforces the belt, but never creates a new
    # anchor. Distances are map pixels. No interpolation adds new map points.
    near = []
    for (cx, cy), (weight, group) in anchors:
        d2 = (cx - x) ** 2 + (cy - y) ** 2
        if d2 <= (3 * weight) ** 2:
            near.append((d2, -weight, group))
    if near and base:
        d2, _, group = min(near)
        bonus = 1 + int(d2 <= 14 ** 2) + int(len(near) >= 2)
        limit = 5 if d2 <= 14 ** 2 and len(near) >= 2 else 4
        return min(limit, base + bonus), group, "near"
    return base, region, "base"


def encode(value):
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"))


def rebuild(root):
    cities, sources = read_cities(root)
    fixed = manual_scores(cities)
    anchors = [(p, tier) for p, tier in fixed.items() if tier[0] >= 7]
    regions = list(GROUPS) + [bg[0] for bg in BACKGROUNDS]
    rows = []
    for x, y in sorted(cities, key=lambda p: (p[1], p[0])):
        weight, region, rule = score(x, y, anchors, fixed)
        rows.append([x, y, weight, regions.index(region), rule, "/".join(cities[x, y])])
    metadata = {
        "year": 1936,
        "description": "游戏夜景美术权重。原表无人口数据，按战前工业、商港与城市群估计，不代表实测人口或用电量。",
        "sources": sources,
        "columns": ["x", "y", "weight", "regionIndex", "rule", "name"],
        "scale": "0 熄灯，1–2 零星，3–6 城镇，7–9 工商及都市中心，10 最大都市群中心。",
        "rules": {
            "fixed": "原名与位置手工指定。沿用地图标签，如圣彼得堡对应列宁格勒，伏尔加格勒对应斯大林格勒。",
            "near": "7–10 级中心的影响半径为等级×3 原图像素。14 像素内加 2，外围加 1，多个中心再加 1。邻近点最高 4，14 像素内且受多个中心影响时最高 5。",
            "base": "其他地点按区域给基础等级。重复坐标仅保留一个，异名以斜线并列。",
        },
        "regions": regions,
    }
    header = json.dumps(metadata, ensure_ascii=False, indent=2)
    return header[:-2] + ',\n  "cities": [\n    ' + ',\n    '.join(map(encode, rows)) + '\n  ]\n}\n'


def java_source(path=ATLAS):
    """Compile the tracked atlas into a Java 8 lookup. Never write Java here."""
    data = json.loads(path.read_text(encoding="utf-8"))
    numbers = []
    previous = -1
    for x, y, weight, region, rule, name in data["cities"]:
        if not (all(type(i) is int for i in (x, y, weight)) and
                0 <= x < 8192 and 0 <= y < 2600 and 0 <= weight <= 10 and
                (x < 4440 or weight == 0)):
            raise ValueError("Invalid atlas entry: " + name)
        key = y * 8192 + x
        if key <= previous:
            raise ValueError("Duplicate or unordered atlas entry: " + name)
        previous = key
        numbers.append(str(key * 16 + weight))
    if len(numbers) != 3941:
        raise ValueError("Incomplete urban atlas")
    lines = [", ".join(numbers[i:i + 10]) for i in range(0, len(numbers), 10)]
    return """package age.of.civilizations2.jakowski.lukasz;

// Generated by scripts/v399s28_atlas.py from urban1936.json.
final class UrbanAtlas399s28 {
    private UrbanAtlas399s28() {}

    private static final int[] POINTS = {
        """ + ",\n        ".join(lines) + """
    };

    static float size(int x, int y) {
        if (x < 0 || x >= 8192 || y < 0 || y >= 2600) return -1f;
        int key = (y << 13) | x;
        int low = 0;
        int high = POINTS.length - 1;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            int packed = POINTS[mid];
            int current = packed >>> 4;
            if (current < key) low = mid + 1;
            else if (current > key) high = mid - 1;
            else return packed & 15;
        }
        return -1f;
    }
}
"""


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", nargs="?", type=Path, help="directory containing the five city lists")
    args = parser.parse_args()
    if args.root is None:
        sys.stdout.buffer.write(java_source().encode("utf-8"))
    else:
        atlas = rebuild(args.root)
        ATLAS.parent.mkdir(parents=True, exist_ok=True)
        ATLAS.write_bytes(atlas.encode("utf-8"))
