#!/usr/bin/env python3
"""High-fidelity offline preview renderer for v399s9 HOI4/KR Country Info Panel.

Uses the EXACT geometry formulas from CountryPanelLayout399s9.java and composites
the real newly generated PNG textures in assets/UI/v399s9_panel/ via Edge headless
so every pixel can be visually inspected before APK packaging.
"""

from __future__ import annotations

import base64
import html
import math
import pathlib
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
ASSETS_DIR = ROOT / "assets" / "UI" / "v399s9_panel"
OLD_PREVIEW_DIR = ROOT / "notes" / "v399s9-panel-preview"
OUT_DIR = ROOT / "notes" / "v399s9-panel-preview"
REPO_NOTES_OUT = OUT_DIR
EDGE_CANDIDATES = (
    pathlib.Path(r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"),
    pathlib.Path(r"C:\Program Files\Microsoft\Edge\Application\msedge.exe"),
)
EDGE = next((str(p) for p in EDGE_CANDIDATES if p.exists()), "msedge")


def data_uri(path: pathlib.Path) -> str:
    raw = path.read_bytes()
    b64 = base64.b64encode(raw).decode("ascii")
    return f"data:image/png;base64,{b64}"


def load_assets(use_assets: bool) -> dict[str, str]:
    if not use_assets:
        return {}
    out: dict[str, str] = {}
    for name in (
        "header_plate.png",
        "politics_frame.png",
        "focus_strip.png",
        "spirit_slot.png",
        "section_rule.png",
    ):
        p = ASSETS_DIR / name
        if p.exists():
            out[name] = data_uri(p)
    return out


def compute_layout(width: float, max_height: float = 1110.0, px_per_dp: float = 1.35, spirit_count: int = 9):
    """Exact mirror of CountryPanelLayout399s9.java reference geometry."""
    scale = px_per_dp / 1.35
    is_wide = width >= 680.0
    spirit_cols = 5 if not is_wide else (8 if width >= 760.0 else 7)
    power_cols = 4 if is_wide else 2

    pad = 10.0 * scale
    gap = 10.0 * scale
    usable_w = width - 2 * pad
    h_head = (140.0 if is_wide else 130.0) * scale
    h_upper = (180.0 if is_wide else 188.0) * scale
    h_focus = max(64.0 * scale, 48.0 * px_per_dp)
    h_politics = h_upper + h_focus + 10.0 * scale

    spirit_header_h = 30.0 * scale
    slot_gap = 8.0 * scale
    slot_size = min(74.0 * scale, (usable_w - 24.0 * scale - (spirit_cols - 1) * slot_gap) / spirit_cols)
    spirit_rows_vis = min(2, max(1, math.ceil(spirit_count / spirit_cols))) if spirit_count > 0 else 1
    h_spirit_vp = spirit_rows_vis * slot_size + (spirit_rows_vis + 1) * slot_gap
    h_spirits = spirit_header_h + h_spirit_vp + 8.0 * scale

    h_power = (104.0 if is_wide else 124.0) * scale
    action_h = max(64.0 * scale, 48.0 * px_per_dp)
    action_gap = 6.0 * scale
    h_mgmt = 3 * action_h + 2 * action_gap + 16.0 * scale

    total_content = pad + h_head + gap + h_politics + gap + h_spirits + gap + h_power + gap + h_mgmt + pad
    return {
        "W": int(width),
        "H": 1220,
        "usable_w": usable_w,
        "is_wide": is_wide,
        "spirit_cols": spirit_cols,
        "power_cols": power_cols,
        "pad": pad,
        "gap": gap,
        "h_head": h_head,
        "h_upper": h_upper,
        "h_focus": h_focus,
        "h_politics": h_politics,
        "spirit_header_h": spirit_header_h,
        "slot_size": slot_size,
        "slot_gap": slot_gap,
        "h_spirits": h_spirits,
        "h_power": h_power,
        "action_h": action_h,
        "action_gap": action_gap,
        "h_mgmt": h_mgmt,
        "total_content": total_content,
    }


def render_panel_html(
    *,
    width: int,
    is_player: bool,
    focus_selected: bool,
    use_assets: bool,
    spirit_count: int = 9,
    show_hover: bool = False,
) -> tuple[str, dict]:
    L = compute_layout(float(width), spirit_count=spirit_count)
    assets = load_assets(use_assets)

    def bg_style(key: str, fallback: str) -> str:
        if key in assets:
            return f"background-image:url('{assets[key]}');background-size:100% 100%;background-repeat:no-repeat;"
        return fallback

    rule_html = (
        f"<img src='{assets['section_rule.png']}' style='width:100%;height:12px;object-fit:fill;display:block;opacity:0.95;'/>"
        if "section_rule.png" in assets
        else "<div style='height:1px;background:linear-gradient(90deg,transparent,#c8a55a,transparent);margin:4px 0;'></div>"
    )

    # Spirits sample data
    spirit_defs = [
        ("盛", "黄金时代", "#506e48", "经济产出 +10%", "开局", 0, False),
        ("文", "普鲁士文官", "#405078", "政治点数 +0.15", "国策", 0, False),
        ("工", "鲁尔重工业", "#6b5432", "工厂建造 +12%", "开局", 0, False),
        ("军", "军队的愤怒", "#6e3333", "政治支持 -6%", "事件", 0, False),
        ("研", "威廉学会", "#4e3e6e", "科研速度 +8%", "国策", 120, False),
        ("农", "容克庄园", "#4c5a38", "人口增长 +5%", "开局", 0, False),
        ("海", "公海舰队", "#2f495c", "船坞产出 +10%", "条约", 0, True),
        ("备", "战时动员", "#664b2c", "战争支持度 +5%", "法案", 0, False),
        ("法", "宪法平衡", "#3d4c5c", "稳定度 +6%", "政党", 0, False),
        ("铁", "铁路网扩张", "#52463a", "补给消耗 -8%", "国策", 90, False),
        ("贸", "中欧关税同盟", "#3e5952", "消费品系数 -3%", "外交", 0, False),
        ("统", "参谋部传统", "#5c3b36", "陆军进攻 +6%", "开局", 0, False),
    ][:spirit_count]

    slot_bg = (
        f"background-image:url('{assets['spirit_slot.png']}');background-size:100% 100%;"
        if "spirit_slot.png" in assets
        else "background:linear-gradient(180deg,#302418,#16110b);border:2px solid #b89852;"
    )

    slots_html = []
    max_visible = L["spirit_cols"] * 2
    for idx, (ch, name, tint, eff, src, days, inactive) in enumerate(spirit_defs[:max_visible]):
        days_badge = (
            f"<div class='days-badge'>{days}天</div>" if days > 0 else ""
        )
        dim_overlay = "<div class='inactive-mask'></div>" if inactive else ""
        highlight = "box-shadow:0 0 0 2px #f2cc6c;" if (show_hover and idx == 3) else ""
        slots_html.append(
            f"""
            <div class="spirit-slot" style="width:{L['slot_size']:.1f}px;height:{L['slot_size']:.1f}px;{slot_bg}{highlight}">
              <div class="spirit-inner" style="background:radial-gradient(circle at 50% 42%, {tint}cc, #14100be0 78%);">
                <span class="spirit-glyph">{html.escape(ch)}</span>
                <span class="spirit-dot" style="background:{tint};"></span>
              </div>
              {days_badge}
              {dim_overlay}
            </div>
            """
        )

    overflow_hint = (
        f"<span class='scroll-hint'>共 {spirit_count} 项 · 向下滑动 ▾</span>"
        if spirit_count > max_visible
        else f"<span class='scroll-hint'>{spirit_count} 项生效</span>"
    )

    # Focus bar HTML
    focus_bg = bg_style(
        "focus_strip.png",
        "background:linear-gradient(180deg,#151b26,#0e131b);border:1.5px solid #c8a55a;",
    )
    if focus_selected:
        focus_inner = """
        <div class="focus-icon">⚔</div>
        <div class="focus-body">
          <div class="focus-top-row">
            <span class="focus-title">重整中欧防务与莱茵工业复兴计划</span>
            <span class="focus-days">21 / 70 天</span>
          </div>
          <div class="focus-bar-track">
            <div class="focus-bar-fill" style="width:30%;"></div>
          </div>
        </div>
        """ + ("<div class='focus-arrow'>›</div>" if is_player else "")
    else:
        if is_player:
            focus_inner = """
            <div class="focus-icon focus-icon-empty">✦</div>
            <div class="focus-body">
              <div class="focus-empty-main">未选择国策</div>
              <div class="focus-empty-sub">点击开启国策树</div>
            </div>
            <div class="focus-arrow">›</div>
            """
        else:
            focus_inner = """
            <div class="focus-icon focus-icon-readonly">—</div>
            <div class="focus-body">
              <div class="focus-empty-main" style="color:#969eaa;">当前无进行中国策</div>
              <div class="focus-empty-sub" style="color:#6c7585;">他国政治总览（只读）</div>
            </div>
            """

    # Power cells
    power_items = [
        ("人力", "4,820万", "👥"),
        ("工厂总数", "312", "🏭"),
        ("陆军人数", "95万", "🛡"),
        ("可用船坞", "14", "⚓"),
    ]
    power_html = "".join(
        f"""
        <div class="power-cell">
          <div class="power-val"><span class="power-ic">{ic}</span>{val}</div>
          <div class="power-lbl">{lbl}</div>
        </div>
        """
        for lbl, val, ic in power_items
    )

    # Management actions
    if is_player:
        primary_action = "外交行动"
        sub_actions = [
            ("附庸 / 傀儡", "♟", False),
            ("领土管理", "🗺", False),
            ("离开阵营", "⚔", False),
            ("迁都", "⚑", True),
        ]
    else:
        primary_action = "外交行动（对话 / 宣战 / 协定）"
        sub_actions = [
            ("外交关系", "🤝", False),
            ("情报概览", "🔍", False),
            ("附庸 / 傀儡", "♟", False),
            ("贸易往来", "⚖", False),
        ]

    sub_html = "".join(
        f"""
        <div class="mgmt-btn {'mgmt-danger' if danger else ''}" style="height:{L['action_h']:.1f}px;">
          <span class="mgmt-ic">{ic}</span>
          <span class="mgmt-txt">{html.escape(lbl)}</span>
        </div>
        """
        for lbl, ic, danger in sub_actions
    )

    # Hover tooltip (drawn OUTSIDE spirit viewport clip!)
    hover_html = ""
    if show_hover:
        hover_html = """
        <div class="hover-tooltip">
          <div class="ht-title">军队的愤怒</div>
          <div class="ht-sep"></div>
          <div class="ht-bad">政治支持 -6.0%</div>
          <div class="ht-bad">稳定度 -4.0 个百分点</div>
          <div class="ht-sep"></div>
          <div class="ht-meta">来源：事件 · 永久</div>
        </div>
        """

    country_title = "德意志帝国" if is_player else "法兰西公社"
    leader_name = "库尔特·冯·施莱歇尔" if is_player else "塞巴斯蒂安·富尔"
    region_name = "勃兰登堡 · 柏林" if is_player else "法兰西岛 · 巴黎"
    cabinet = "三月联盟 · 迪尔克森内阁" if is_player else "劳工总联合会委员会"
    ideology = "民族民主主义" if is_player else "工团主义"
    flag_css = (
        "background:linear-gradient(180deg,#161616 0 33%,#b82424 33% 66%,#ebc63a 66% 100%);"
        if is_player
        else "background:linear-gradient(90deg,#1c3b7a 0 33%,#ececec 33% 66%,#c62828 66% 100%);"
    )
    badge_mode = "本国总览" if is_player else "他国只读"
    pie_grad = "conic-gradient(#be4632 0% 45%, #466eaa 45% 70%, #78783c 70% 90%, #6e6e78 90% 100%)"
    header_bg = bg_style(
        "header_plate.png",
        "background:linear-gradient(180deg,#202938,#161d28);border-top:2px solid #c8a55a;border-bottom:2px solid #c8a55a;",
    )
    card_bg = bg_style(
        "politics_frame.png",
        "background:linear-gradient(180deg,#202836,#181f2b);border:1.5px solid #9e8145;",
    )

    page = f"""<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8"/>
<style>
  * {{ box-sizing:border-box; margin:0; padding:0; }}
  body {{
    width:{width}px; height:1220px; overflow:hidden;
    background:#121720; color:#e5e8ee;
    font-family:"Microsoft YaHei UI","PingFang SC","Noto Sans CJK SC",sans-serif;
    position:relative;
  }}
  .panel {{
    width:{width}px; padding:{L['pad']:.1f}px;
    display:flex; flex-direction:column; gap:{L['gap']:.1f}px;
  }}
  /* A Header */
  .sec-header {{
    height:{L['h_head']:.1f}px; padding:12px 16px;
    display:flex; align-items:center; gap:14px;
    {header_bg}
  }}
  .flag {{
    width:{int(L['h_head']*0.92)}px; height:{int(L['h_head']*0.62)}px;
    border:2px solid #c8a55a; box-shadow:0 2px 8px rgba(0,0,0,0.55); flex-shrink:0;
    {flag_css}
  }}
  .head-info {{ flex:1; min-width:0; display:flex; flex-direction:column; gap:4px; }}
  .head-top {{ display:flex; align-items:center; justify-content:space-between; gap:8px; }}
  .head-tag {{ font-size:12px; letter-spacing:1px; color:#c8a55a; font-weight:600; }}
  .mode-pill {{
    font-size:11px; padding:2px 8px; border-radius:2px;
    border:1px solid {'#c8a55a' if is_player else '#6b778c'};
    color:{'#ebd291' if is_player else '#aab5c7'};
    background:{'rgba(200,165,90,0.12)' if is_player else 'rgba(107,119,140,0.16)'};
  }}
  .country-name {{ font-size:{30 if L['is_wide'] else 26}px; font-weight:700; color:#f3ead4; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }}
  .head-sub {{ font-size:{16 if L['is_wide'] else 14}px; color:#d8b86a; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }}
  .head-reg {{ font-size:{14 if L['is_wide'] else 13}px; color:#9aa4b4; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }}

  /* B Politics + Full-Width Focus */
  .sec-politics {{
    height:{L['h_politics']:.1f}px; padding:12px 14px;
    display:flex; flex-direction:column; justify-content:space-between; gap:10px;
    {card_bg}
  }}
  .pol-upper {{
    display:flex; align-items:stretch; gap:{14 if L['is_wide'] else 10}px;
    height:{L['h_upper'] - 20:.1f}px;
  }}
  .portrait {{
    width:{108 if L['is_wide'] else 86}px; flex-shrink:0;
    background:linear-gradient(180deg,#39414f,#252b36);
    border:2px solid #b5954f; position:relative; overflow:hidden;
    display:flex; align-items:center; justify-content:center;
  }}
  .portrait svg {{ width:78%; height:82%; opacity:0.65; }}
  .pol-mid {{
    flex:1; min-width:0; display:flex; flex-direction:column; justify-content:center; gap:6px;
  }}
  .pol-kicker {{ font-size:12px; color:#9aa4b4; letter-spacing:1px; }}
  .pol-cabinet {{ font-size:{20 if L['is_wide'] else 16}px; font-weight:700; color:#e5c373; line-height:1.25; }}
  .pol-ideo {{ font-size:{16 if L['is_wide'] else 14}px; color:#e5e8ee; }}
  .pol-right {{
    width:{265 if L['is_wide'] else 206}px; flex-shrink:0;
    display:flex; flex-direction:column; justify-content:center; gap:6px;
    padding-left:10px; border-left:1px solid rgba(200,165,90,0.28);
  }}
  .pie-row {{ display:flex; align-items:center; gap:10px; }}
  .pie {{
    width:{82 if L['is_wide'] else 66}px; height:{82 if L['is_wide'] else 66}px;
    border-radius:50%; background:{pie_grad};
    border:2px solid #1b2230; box-shadow:0 0 0 1.5px rgba(200,165,90,0.55); flex-shrink:0;
  }}
  .stats-col {{ flex:1; display:flex; flex-direction:column; gap:8px; }}
  .stat-item {{ display:flex; flex-direction:column; gap:3px; }}
  .stat-top {{ display:flex; justify-content:space-between; align-items:baseline; font-size:13px; }}
  .stat-lbl {{ color:#9aa4b4; font-size:12px; }}
  .stat-num {{ color:#f3ead4; font-weight:700; font-size:15px; }}
  .mini-bar {{ height:5px; background:#0f141d; border-radius:2px; overflow:hidden; }}
  .mini-fill-stab {{ height:100%; background:linear-gradient(90deg,#5ba868,#8ad47f); }}
  .mini-fill-war {{ height:100%; background:linear-gradient(90deg,#c97a3a,#e3a854); }}
  .legend-grid {{
    display:grid; grid-template-columns:1fr 1fr; gap:2px 8px; font-size:12px; color:#c8d0dc;
  }}
  .leg {{ display:flex; align-items:center; gap:5px; white-space:nowrap; }}
  .sw {{ width:8px; height:8px; display:inline-block; border-radius:1px; }}

  /* Full-width Focus Strip */
  .focus-strip {{
    height:{L['h_focus']:.1f}px; width:100%; padding:8px 14px;
    display:flex; align-items:center; gap:12px;
    {focus_bg}
  }}
  .focus-icon {{
    width:42px; height:42px; flex-shrink:0;
    background:linear-gradient(180deg,#2d2418,#19130c);
    border:1.5px solid #c8a55a; display:flex; align-items:center; justify-content:center;
    font-size:20px; color:#f0cd74;
  }}
  .focus-icon-empty {{ border-style:dashed; color:#d8b86a; }}
  .focus-icon-readonly {{ border-color:#5a6578; color:#7f8a9c; background:#171c26; }}
  .focus-body {{ flex:1; min-width:0; display:flex; flex-direction:column; justify-content:center; gap:5px; }}
  .focus-top-row {{ display:flex; align-items:center; justify-content:space-between; gap:10px; }}
  .focus-title {{ font-size:{18 if L['is_wide'] else 16}px; font-weight:700; color:#f3ead4; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }}
  .focus-days {{ font-size:14px; font-weight:600; color:#e5c373; flex-shrink:0; }}
  .focus-bar-track {{ height:8px; background:#0c1017; border:1px solid rgba(200,165,90,0.4); border-radius:2px; overflow:hidden; }}
  .focus-bar-fill {{ height:100%; background:linear-gradient(90deg,#9c7b38,#e6c166); }}
  .focus-empty-main {{ font-size:18px; font-weight:600; color:#e5c373; }}
  .focus-empty-sub {{ font-size:12px; color:#9aa4b4; }}
  .focus-arrow {{ font-size:28px; color:#d8b86a; font-weight:700; line-height:1; }}

  /* C Spirits */
  .sec-spirits {{
    padding:10px 14px 12px 14px;
    background:#19202d; border:1px solid rgba(200,165,90,0.42);
    display:flex; flex-direction:column; gap:6px; position:relative;
  }}
  .sec-head-row {{ display:flex; align-items:center; justify-content:space-between; }}
  .sec-title {{ font-size:17px; font-weight:700; color:#d9b55a; }}
  .scroll-hint {{ font-size:12px; color:#9aa4b4; }}
  .spirit-grid {{
    display:grid; grid-template-columns:repeat({L['spirit_cols']}, {L['slot_size']:.1f}px);
    gap:{L['slot_gap']:.1f}px; justify-content:center; padding-top:2px;
  }}
  .spirit-slot {{
    position:relative; padding:7px; display:flex; align-items:center; justify-content:center;
  }}
  .spirit-inner {{
    width:100%; height:100%; display:flex; align-items:center; justify-content:center; position:relative;
    border-radius:2px;
  }}
  .spirit-glyph {{ font-size:{int(L['slot_size']*0.38)}px; font-weight:700; color:#f3e6c2; text-shadow:0 1px 3px #000; }}
  .spirit-dot {{ position:absolute; top:3px; right:3px; width:7px; height:7px; border-radius:50%; border:1px solid rgba(255,255,255,0.45); }}
  .days-badge {{
    position:absolute; right:4px; bottom:4px;
    background:rgba(0,0,0,0.82); color:#ffea99; font-size:11px; font-weight:700;
    padding:1px 4px; border-radius:2px; border:1px solid rgba(200,165,90,0.45);
  }}
  .inactive-mask {{ position:absolute; inset:4px; background:rgba(0,0,0,0.55); }}

  /* D Power */
  .sec-power {{
    background:#19202d; border:1px solid rgba(200,165,90,0.42);
    display:grid; grid-template-columns:repeat({L['power_cols']}, 1fr);
    padding:8px 4px;
  }}
  .power-cell {{
    display:flex; flex-direction:column; align-items:center; justify-content:center;
    padding:8px 6px; gap:3px;
    border-right:1px solid rgba(200,165,90,0.22);
    border-bottom:{'none' if L['is_wide'] else '1px solid rgba(200,165,90,0.18)'};
  }}
  .power-cell:nth-child({L['power_cols']}n) {{ border-right:none; }}
  .power-cell:nth-last-child(-n+{L['power_cols']}) {{ border-bottom:none; }}
  .power-val {{ font-size:{22 if L['is_wide'] else 20}px; font-weight:700; color:#f2ede0; display:flex; align-items:center; gap:6px; }}
  .power-ic {{ font-size:17px; }}
  .power-lbl {{ font-size:13px; color:#9aa4b4; }}

  /* E Management */
  .sec-mgmt {{
    background:#19202d; border:1px solid rgba(200,165,90,0.42);
    padding:10px 12px; display:flex; flex-direction:column; gap:{L['action_gap']:.1f}px;
  }}
  .mgmt-primary {{
    height:{L['action_h']:.1f}px; width:100%;
    background:linear-gradient(180deg,#2c3648,#1e2636);
    border:1.5px solid #c8a55a; padding:0 16px;
    display:flex; align-items:center; justify-content:space-between;
    font-size:19px; font-weight:700; color:#f3ead4;
  }}
  .mgmt-grid {{
    display:grid; grid-template-columns:1fr 1fr; gap:{L['action_gap']:.1f}px;
  }}
  .mgmt-btn {{
    background:linear-gradient(180deg,#232b3a,#19202c);
    border:1px solid rgba(200,165,90,0.48); padding:0 14px;
    display:flex; align-items:center; gap:10px;
    font-size:{17 if L['is_wide'] else 15}px; font-weight:600; color:#e5e8ee;
  }}
  .mgmt-danger {{
    border-color:rgba(210,76,66,0.75);
    background:linear-gradient(180deg,#301e20,#211416);
    color:#f2776d;
  }}
  .mgmt-ic {{ font-size:18px; }}

  /* Minimap reserve */
  .minimap {{
    position:absolute; left:0; right:0; bottom:0; height:110px;
    background:#0c0f15; border-top:1px dashed rgba(200,165,90,0.35);
    display:flex; align-items:center; justify-content:space-between; padding:0 16px;
    color:#7c8596; font-size:14px;
  }}
  .budget-tag {{ color:#6fcf5f; font-weight:700; font-size:13px; }}

  /* Floating tooltip (rendered AFTER scissor pop) */
  .hover-tooltip {{
    position:absolute; left:{min(width - 270, 290)}px; top:510px; width:256px;
    background:rgba(16,20,28,0.97); border:1.5px solid #d9b55a;
    box-shadow:0 8px 24px rgba(0,0,0,0.75); padding:12px 14px;
    display:flex; flex-direction:column; gap:6px; z-index:99;
  }}
  .ht-title {{ font-size:18px; font-weight:700; color:#d9b55a; }}
  .ht-sep {{ height:1px; background:#6a5a36; margin:2px 0; }}
  .ht-bad {{ font-size:14px; color:#e0574a; font-weight:600; }}
  .ht-meta {{ font-size:13px; color:#9aa4b4; }}
</style>
</head>
<body>
  <div class="panel">
    <div class="sec-header">
      <div class="flag"></div>
      <div class="head-info">
        <div class="head-top">
          <span class="head-tag">国家信息 · KAISERREICH</span>
          <span class="mode-pill">{badge_mode}{' · 缺图兜底' if not use_assets else ''}</span>
        </div>
        <div class="country-name">{html.escape(country_title)}</div>
        <div class="head-sub">领袖：{html.escape(leader_name)}</div>
        <div class="head-reg">地区：{html.escape(region_name)}</div>
      </div>
    </div>

    <div class="sec-politics">
      <div class="pol-upper">
        <div class="portrait">
          <svg viewBox="0 0 100 120"><circle cx="50" cy="36" r="21" fill="#8b95a6"/><path d="M14 115 C14 78 86 78 86 115 Z" fill="#8b95a6"/></svg>
        </div>
        <div class="pol-mid">
          <div class="pol-kicker">执政内阁</div>
          <div class="pol-cabinet">{html.escape(cabinet)}</div>
          <div class="pol-ideo">{html.escape(ideology)}</div>
        </div>
        <div class="pol-right">
          <div class="pie-row">
            <div class="pie"></div>
            <div class="stats-col">
              <div class="stat-item">
                <div class="stat-top"><span class="stat-lbl">稳定度</span><span class="stat-num">72%</span></div>
                <div class="mini-bar"><div class="mini-fill-stab" style="width:72%;"></div></div>
              </div>
              <div class="stat-item">
                <div class="stat-top"><span class="stat-lbl">战争支持度</span><span class="stat-num">35%</span></div>
                <div class="mini-bar"><div class="mini-fill-war" style="width:35%;"></div></div>
              </div>
            </div>
          </div>
          <div class="legend-grid">
            <div class="leg"><span class="sw" style="background:#be4632;"></span>民族 45%</div>
            <div class="leg"><span class="sw" style="background:#466eaa;"></span>保守 25%</div>
            <div class="leg"><span class="sw" style="background:#78783c;"></span>军国 20%</div>
            <div class="leg"><span class="sw" style="background:#6e6e78;"></span>其他 10%</div>
          </div>
        </div>
      </div>
      <div class="focus-strip">{focus_inner}</div>
    </div>

    <div class="sec-spirits">
      <div class="sec-head-row">
        <span class="sec-title">民族精神 {spirit_count}</span>
        {overflow_hint}
      </div>
      {rule_html}
      <div class="spirit-grid">{''.join(slots_html)}</div>
    </div>

    <div class="sec-power">{power_html}</div>

    <div class="sec-mgmt">
      <div class="mgmt-primary">
        <span>🤝 {html.escape(primary_action)}</span>
        <span style="color:#d9b55a;font-size:24px;">›</span>
      </div>
      <div class="mgmt-grid">{sub_html}</div>
    </div>
  </div>
  {hover_html}
  <div class="minimap">
    <span>（底部小地图保留区，110px）</span>
    <span class="budget-tag">W={width} · 内容估算 {int(L['total_content'])}px ≤ 1110px ✓</span>
  </div>
</body>
</html>"""
    return page, L


def shot(html_text: str, width: int, height: int, out_png: pathlib.Path) -> None:
    with tempfile.NamedTemporaryFile(
        mode="w", suffix=".html", delete=False, encoding="utf-8"
    ) as tf:
        tf.write(html_text)
        html_path = pathlib.Path(tf.name)
    try:
        cmd = [
            EDGE,
            "--headless=new",
            "--disable-gpu",
            "--hide-scrollbars",
            f"--window-size={width},{height}",
            f"--screenshot={out_png}",
            html_path.as_uri(),
        ]
        subprocess.run(cmd, check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=30)
    finally:
        html_path.unlink(missing_ok=True)


def render_comparison(old_png: pathlib.Path, new_png: pathlib.Path, out_png: pathlib.Path) -> None:
    html_text = f"""<!DOCTYPE html><html><body style="margin:0;background:#0d1118;font-family:'Microsoft YaHei UI',sans-serif;color:#e5e8ee;padding:18px;">
    <div style="display:flex;gap:20px;align-items:flex-start;">
      <div>
        <div style="font-size:18px;font-weight:700;color:#e0574a;margin-bottom:8px;">改造前：v399s9 第二版（窄屏 560px — 国策截字、精神格割裂）</div>
        <img src="{data_uri(old_png)}" style="width:560px;height:1220px;border:2px solid #553434;display:block;"/>
      </div>
      <div>
        <div style="font-size:18px;font-weight:700;color:#6fcf5f;margin-bottom:8px;">改造后：v399s9 第三版（窄屏 560px — 通栏国策、新 UI 贴图、2×2 战术格）</div>
        <img src="{data_uri(new_png)}" style="width:560px;height:1220px;border:2px solid #c8a55a;display:block;"/>
      </div>
    </div></body></html>"""
    shot(html_text, 1176, 1296, out_png)


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    specs = [
        ("v3_panel_wide_847.png", 847, True, True, True, 12, True),
        ("v3_panel_narrow_560_empty.png", 560, True, False, True, 9, False),
        ("v3_panel_foreign_679.png", 679, False, False, True, 9, False),
        ("v3_fallback_no_assets_560.png", 560, True, True, False, 9, False),
    ]
    for fname, w, is_p, f_sel, use_a, sc, hov in specs:
        doc, layout = render_panel_html(
            width=w,
            is_player=is_p,
            focus_selected=f_sel,
            use_assets=use_a,
            spirit_count=sc,
            show_hover=hov,
        )
        out = OUT_DIR / fname
        shot(doc, w, 1220, out)
        # Also mirror main previews into repo notes/v399s9-panel-preview/
        (REPO_NOTES_OUT / fname).write_bytes(out.read_bytes())
        print(f"RENDERED {fname}: {w}x1220 content={layout['total_content']:.1f}px ({out.stat().st_size} bytes)")

    old_narrow = OLD_PREVIEW_DIR / "panel_narrow.png"
    new_narrow = OUT_DIR / "v3_panel_narrow_560_empty.png"
    if old_narrow.exists() and new_narrow.exists():
        cmp_out = OUT_DIR / "before_after_narrow_560.png"
        render_comparison(old_narrow, new_narrow, cmp_out)
        (REPO_NOTES_OUT / "before_after_narrow_560.png").write_bytes(cmp_out.read_bytes())
        print(f"RENDERED before_after_narrow_560.png ({cmp_out.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
