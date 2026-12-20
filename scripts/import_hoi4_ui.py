#!/usr/bin/env python3
"""Import user-supplied HUD textures from a local gfx/interface or mod folder."""
import argparse
from pathlib import Path
import sys

OUTPUT = Path(__file__).resolve().parents[1] / "assets/ui/hoi4_hud"
# Exact slot names take precedence over aliases. Never guess sprite boundaries.
ALIASES = {
    "panel_top": ("topbar_bg", "topbar_background", "top_bar_bg"),
    "panel_functions": ("topbar_buttons_bg", "topbar_menu_bg", "main_buttons_bg"),
    "panel_clock": ("time_control_bg", "speed_control_bg", "date_bg"),
    "panel_modes": ("mapmode_bg", "map_mode_bg", "mapmode_buttons_bg"),
    "flag_frame": ("country_flag_frame", "topbar_flag_frame", "flag_overlay"),
    "clock_minus": ("speed_down", "speed_minus", "decrease_speed"),
    "clock_pause": ("pause_button", "speed_pause", "pause"),
    "clock_play": ("play_button", "speed_play", "unpause"),
    "clock_plus": ("speed_up", "speed_plus", "increase_speed"),
    "speed_on": ("speed_indicator_on", "speed_indicator_active", "speed_indicator"),
    "speed_off": ("speed_indicator_off", "speed_indicator_inactive", "speed_indicator_bg"),
    "tension_globe": ("world_tension_icon_big", "world_tension_icon", "world_tension"),
    "army_card": ("army_group_bg", "army_portrait_bg", "army_bg"),
    "alert_default": ("alert_icon", "alert_generic", "alert_default_icon"),
    "panel_stats": ("topbar_stats_bg", "topbar_resources_bg", "resource_bar_bg"),
    "action_normal": ("decision_icon_bg", "decision_button_bg", "action_button_bg"),
    "action_selected": ("decision_icon_bg_selected", "decision_icon_bg_active", "decision_icon_bg_pressed"),
    "alert_frame": ("alert_icon_frame", "alert_icon_bg", "alert_bg"),
    "army_selected": ("army_group_bg_selected", "army_group_selected", "army_group_bg_active"),
    "army_add": ("army_group_add", "add_army_group", "army_group_plus", "new_army"),
}


def import_ui(source, output):
    from PIL import Image

    index = {}
    for path in sorted(source.rglob("*")):
        if path.suffix.lower() in (".dds", ".tga", ".png") and path.is_file():
            key = path.stem.casefold().removeprefix("gfx_")
            index.setdefault(key, []).append(path)

    output.mkdir(parents=True, exist_ok=True)
    missing = []
    failed = False
    for slot, aliases in ALIASES.items():
        target = output / (slot + ".png")
        candidates = (p for key in (slot, *aliases) for p in index.get(key, ()))
        for path in candidates:
            try:
                with Image.open(path) as image:
                    rgba = image.convert("RGBA")
            except (OSError, ValueError, NotImplementedError, Image.DecompressionBombError) as exc:
                print(f"读取失败 {path}: {exc}", file=sys.stderr)
                failed = True
                continue
            rgba.save(target, format="PNG")
            print(f"匹配 {target.name} <- {path.relative_to(source)}")
            break
        else:
            missing.append(target.name)
    print(f"已导入 {len(ALIASES) - len(missing)}/{len(ALIASES)}，未命中: "
          + (", ".join(missing) or "无"))
    return int(failed or len(missing) == len(ALIASES))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, type=Path, help="本地 gfx/interface 或社区 GFX 目录")
    args = parser.parse_args()
    if not args.source.is_dir():
        parser.error(f"目录不存在: {args.source}")
    try:
        return import_ui(args.source, OUTPUT)
    except ImportError as exc:
        parser.error(f"需要 Pillow (python -m pip install Pillow): {exc}")
    except OSError as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    sys.exit(main())
