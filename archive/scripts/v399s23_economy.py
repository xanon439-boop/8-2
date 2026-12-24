"""Remove redundant seller lookups and local allocation work on the s22 overlay."""
from hashlib import sha256
from pathlib import Path
import re

PKG = "age/of/civilizations2/jakowski/lukasz"
MARKET = f"L{PKG}/CampaignTrade$Market;"
ROUTE = f"L{PKG}/TradeRoutes$Route;"
LOOKUP = f"invoke-virtual {{p0, p1, v1, p2}}, {MARKET}->routeInfo(III){ROUTE}"

# Each edit has a unique reverse anchor for detecting a complete replay.
# The first routeInfo already returned a non-null v2 from routeCache. No
# intervening operation changes the key, and the wide result stays in v3:v4.
SELLERS = (
    (f""".line 1588
    {LOOKUP}

    move-result-object v2

    {LOOKUP}

    move-result-object v3

    invoke-direct {{p0, p1, v1, p2, v3}}, {MARKET}->carried""",
     f""".line 1588
    invoke-direct {{p0, p1, v1, p2, v2}}, {MARKET}->carried"""),
)

# Original method uses only p registers. v0 is a new local. A missing buyer
# in a nonempty quota table must still pass through getOrDefault and min.
LIMITS = (
    (".registers 5", ".registers 6"),
    ("->limits:Ljava/util/Map;", """->limits:Ljava/util/Map;

    invoke-interface {p0}, Ljava/util/Map;->isEmpty()Z

    move-result v0

    if-nez v0, :goto_2f"""),
)

# p0..p2 shift to v21..v23. v20 holds a constructor-local scratch array
# across the rate update loop (which reuses v10), v5 stays its length.
# Each element is consumed and cleared once before the next iteration.
ALLOCATION = (
    (".registers 23", ".registers 24"),
    (""":goto_28
    array-length v5, v2

    new-array v10, v5, [D""", """array-length v5, v2

    new-array v10, v5, [D

    move-object/16 v20, v10

    :goto_28
    move-object/from16 v10, v20"""),
    (""".line 33
    aget-wide v14, v2, v4

    aget-wide v16, v10, v4

    mul-double v16, v16, v12

    sub-double v14, v14, v16

    const-wide/16 v8, 0x0""", """.line 33
    aget-wide v14, v2, v4

    sub-double v14, v14, v16

    const-wide/16 v8, 0x0

    aput-wide v8, v10, v4"""),
    # v6..v9 are dead after cmpg-double. Sum the entire row with Java int
    # overflow semantics, even when it is empty or entries cancel.
    ("""invoke-static {v5}, Ljava/util/Arrays;->stream([I)Ljava/util/stream/IntStream;

    move-result-object v5

    invoke-interface {v5}, Ljava/util/stream/IntStream;->sum()I

    move-result v5

    if-nez v5, :cond_100""", """array-length v6, v5

    move v7, v3

    move v8, v3

    :s23_sum
    if-ge v7, v6, :s23_done

    aget v9, v5, v7

    add-int/2addr v8, v9

    add-int/lit8 v7, v7, 0x1

    goto :s23_sum

    :s23_done
    if-nez v8, :cond_100"""),
)

# Pin the target method and its surrounding class, including routeCache behavior.
TARGETS = (
    ("CampaignTrade$Market", "sellers0(IIZ)Ljava/util/List;", SELLERS,
     "d0ac899f3a3d7f1d1f92f5a9f26fe8ca9a547d4b8e1099a48336045b27b36494",
     "778312f295b3da03b9c0f677a858e3627ba7af9ea06ea00f6c29f3c439d10962"),
    ("TradeInfluence399s", f"limit({MARKET}IIII)I", LIMITS,
     "cfa1bfaf5d50a7f89b48fedb8c43ead42e21db3dfa9d4e9aab2a086ea8aca0db",
     "c6ebd6e94520842d902daff5673d6417150c335b9b3d46fa3395db091c6876d2"),
    ("MaterialAllocation", "<init>([D[D)V", ALLOCATION,
     "3dee31f2a79e50e7ff788e6aa20d3f2d8f90db4a49286a7b56179324a5a0fc87",
     "81b73563cf031f079f97fa32a555ba777c685a361d02c2f6fc5982f3fc54e836"),
)


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    staged = {}
    for owner, signature, edits, method_hash, class_hash in TARGETS:
        path = root / (owner + ".smali")
        raw = path.read_bytes().decode("utf-8")
        source = raw.replace("\r\n", "\n")
        matches = list(re.finditer(r"(?ms)^\.method [^\n]* " + re.escape(signature)
                                   + r"\n.*?^\.end method$", source))
        if len(matches) != 1:
            raise ValueError(f"Expected one {owner}.{signature}")
        match = matches[0]
        body = match.group()
        replay = sha256(body.encode()).hexdigest() != method_hash
        for before, after in edits:
            anchor, replacement = (after, before) if replay else (before, after)
            if body.count(anchor) != 1:
                raise ValueError(f"Unexpected method layout in {owner}.{signature}")
            body = body.replace(anchor, replacement)
        updated = source[:match.start()] + body + source[match.end():]
        original = updated if replay else source
        if sha256(original.encode()).hexdigest() != class_hash:
            raise ValueError(f"Unexpected s22 class or partial edit in {owner}")
        if not replay:
            staged[path] = updated.replace("\n", "\r\n") if "\r\n" in raw else updated
    if staged and len(staged) != len(TARGETS):
        raise ValueError("Mixed s22 and s23 economy methods")
    for path, updated in staged.items():
        path.write_bytes(updated.encode("utf-8"))
