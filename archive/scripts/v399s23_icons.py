"""Load the packaged bunker icon if the legacy path is missing."""
from hashlib import sha256
from pathlib import Path

PKG = "age/of/civilizations2/jakowski/lukasz"
TARGET = "Menu_InitGame.smali"
BASE = "617a7a530dcf76fd32abc823aa306eea327878ebe2cc64c7d8131b4227d6e04a"
FORT = """    const-string v2, "icons/b_fort.png"

    invoke-virtual {v3, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    invoke-virtual {v3}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v2

    invoke-static {v2}, Lage/of/civilizations2/jakowski/lukasz/ImageManager;->addImage(Ljava/lang/String;)I

    move-result v2

    :goto_c99"""

# In loadAssets' :cond_c7d, v3 holds the prefix builder. Leave it intact for
# the fort fallback. v4 is a dead reference, p0 is v19. Test only the Z in v2.
CHECK = """    invoke-virtual {v3}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v4

    const-string v2, "icons/bBunker.png"

    invoke-virtual {v4, v2}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;

    move-result-object v4

    sget-object v2, Lcom/badlogic/gdx/Gdx;->files:Lcom/badlogic/gdx/Files;

    invoke-interface {v2, v4}, Lcom/badlogic/gdx/Files;->internal(Ljava/lang/String;)Lcom/badlogic/gdx/files/FileHandle;

    move-result-object v2

    invoke-virtual {v2}, Lcom/badlogic/gdx/files/FileHandle;->exists()Z

    move-result v2

    if-eqz v2, :s23_bunker_fort

    move-object v2, v4

    goto :s23_bunker_add

    :s23_bunker_fort
"""
UPDATED = CHECK + FORT.replace("    invoke-static", "    :s23_bunker_add\n    invoke-static")


def patch_all(smali: Path) -> None:
    root = smali / PKG if (smali / PKG).is_dir() else smali
    path = root / TARGET
    raw = path.read_bytes()
    newline = b"\r\n" if b"\r\n" in raw else b"\n"
    source = raw.replace(newline, b"\n").decode("utf-8")
    original = source.replace(UPDATED, FORT, 1)
    if (sha256(original.encode()).hexdigest() != BASE or original.count(FORT) != 1
            or source.encode().replace(b"\n", newline) != raw):
        raise ValueError("Unexpected Menu_InitGame or partial s23 bunker change")
    if source == original:
        path.write_bytes(original.replace(FORT, UPDATED).encode().replace(b"\n", newline))
