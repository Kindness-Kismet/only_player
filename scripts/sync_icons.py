#!/usr/bin/env python3
"""从 Iconify 同步 Only Player 的 Solar Compose 图标。"""

from __future__ import annotations

import argparse
from dataclasses import dataclass
import json
import pathlib
import re
import sys
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET

REPO_ROOT = pathlib.Path(__file__).resolve().parent.parent
DESIGN_SYSTEM_DIR = REPO_ROOT / "core/ui/src/main/java/one/only/player/core/ui/designsystem"
BATCH_ICON_COUNT = 55
REQUEST_TIMEOUT_SECONDS = 20
RETRY_DELAY_SECONDS = 1.0
BATCH_DELAY_SECONDS = 0.5
USER_AGENT = "OnlyPlayerIconSync/1.0"

# 语义图标映射：AppIcons 属性名 -> Solar 基础名。
SOLAR_ICON_MAP: dict[str, str] = {
    # 基础与导航
    "Add": "add-circle",
    "AddPlain": "add",
    "Ambience": "lightbulb-bolt",
    "Appearance": "palette",
    "ArrowBack": "round-arrow-left",
    "ArrowDownward": "arrow-down",
    "ArrowUpward": "arrow-up",
    "Audio": "music-note-2",
    "Background": "layers",
    "BlurOn": "waterdrop",
    "Bookmark": "bookmark",
    "BorderOuter": "frame",
    "Bold": "text-bold",
    "Brightness": "sun-2",
    "Brush": "paint-roller",
    "BugReport": "bug",
    "Caption": "subtitles",
    "Cast": "screencast-2",
    "ChartLine": "graph-up",
    "Check": "check-circle",
    "CheckBox": "check-square",
    "CheckBoxOutline": "stop",
    "Close": "close-circle",
    "Code": "code-square",
    "Cloud": "cloud",
    "ColorFilter": "filter",
    "Copy": "copy",
    "DarkMode": "moon-stars",
    "DashBoard": "widget-2",
    "Decoder": "cpu-bolt",
    "Delete": "trash-bin-trash",
    "DeleteSweep": "trash-bin-minimalistic",
    "DeselectAll": "minus-square",
    "DriveFileMove": "folder-path-connect",
    "Drop": "waterdrops",
    "Edit": "pen-new-square",
    "Equalizer": "soundwave",
    "ExpandMore": "alt-arrow-down",
    "Exposure": "contrast",
    "ExtraSettings": "tuning-2",
    "FileOpen": "folder-open",
    "Focus": "scanner",
    "Folder": "folder-with-files",
    "FolderOff": "folder-error",
    "Font": "text-square",
    "FontSize": "text-field-focus",
    "Frame": "full-screen-square",
    "Headset": "headphones-round",
    "HeadsetOff": "headphones-round-sound",
    "HideSource": "eye-closed",
    "History": "history",
    "Image": "gallery",
    "Info": "info-circle",
    "Language": "global",
    "Length": "ruler-angular",
    "LibraryBooks": "book-2",
    "Link": "link-round",
    "Lock": "lock-keyhole",
    "Magic": "magic-stick-2",
    "Unlock": "lock-keyhole-unlocked",
    "Loop": "repeat",
    "AbLoop": "rewind-back-circle",
    "Menu": "hamburger-menu",
    "MoreVert": "menu-dots",
    "Movie": "clapperboard-play",
    "OpenInNew": "square-top-down",
    "Pinch": "full-screen",
    "Pip": "pip",
    "Play": "play",
    "PlayCircle": "play-circle",
    "Player": "play-stream",
    "PlaylistPlay": "playlist-2",
    "Priority": "sort-by-time",
    "Rainbow": "waterdrops",
    "Remove": "minus-circle",
    "Replay": "rewind-10-seconds-forward",
    "Resume": "restart-circle",
    "Rotation": "smartphone-rotate-2",
    "Save": "diskette",
    "Scale": "scale",
    "Screenshot": "camera",
    "Search": "magnifer",
    "SelectAll": "checklist-minimalistic",
    "Sensitivity": "tuning-square-2",
    "Server": "server-2",
    "Settings": "settings",
    "Share": "share",
    "Shadow": "layers-minimalistic",
    "Shuffle": "shuffle",
    "Size": "mirror-left",
    "SkipNext": "skip-next",
    "SkipPrevious": "skip-previous",
    "SmartButton": "widget-3",
    "Speed": "stopwatch",
    "Style": "slider-horizontal",
    "Subtitle": "subtitles",
    "Support": "heart",
    "SurroundSound": "volume-loud",
    "TextColor": "palette-2",
    "Timer": "alarm",
    "Title": "text-field",
    "Transfer": "branching-paths-up",
    "Translate": "translation-2",
    "Update": "refresh-circle",
    "Video": "videocamera-record",
    "VolumeUp": "volume-loud",
    # 底部导航未选中态
    "HomeLine": "home-2",
    "CloudLine": "cloud",
    "FavoritesLine": "star",
    "SettingsLine": "settings",
    # 设置页语义图标
    "HomeReturn": "home-angle-2",
    "TopBarStyle": "widget-2",
    "BottomBarStyle": "widget-3",
    "BlurSparkles": "stars-minimalistic",
    "FolderPermission": "folder-security",
    "BookmarkCheck": "verified-check",
    "DimScreen": "moon-fog",
    "ClockStyle": "clock-circle",
    "BufferingStyle": "refresh-circle",
    "LandscapeOrientation": "smartphone-rotate-orientation",
    "PinRemember": "pin",
    "FloatingWindowStyle": "window-frame",
    "AutoPip": "bolt-circle",
    "ColorHue": "palette-round",
    "VolumePanel": "slider-vertical",
    "VolumeLimit": "shield-up",
    "SubtitleLoad": "file-download",
    "GlobalSearch": "global",
    "PreventScreenshot": "shield-keyhole",
    "Incognito": "incognito",
    "BackupExport": "cloud-upload",
    "BackupRestore": "cloud-download",
    "AndroidDevice": "smartphone",
    "VideoProcessing": "magic-wand-3",
}

# 三点菜单使用单色实心图标，其余普通图标保持线框双色。
SOLAR_ICON_STYLE_OVERRIDES: dict[str, str] = {
    "MoreVert": "bold",
}

# 底部导航选中态使用实心双色图标。
SOLAR_FILLED_ICON_MAP: dict[str, str] = {
    "HomeFilled": "home-2",
    "CloudFilled": "cloud",
    "FavoritesFilled": "star",
    "SettingsFilled": "settings",
}

# 保留退出箭头方向和分层暂停线条。
CUSTOM_LINE_BODIES: dict[str, str] = {
    "ExitApp": (
        '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.83">'
        '<path opacity=".5" d="M15 7V6Q15 2 11 2H6Q2 2 2 6V18Q2 22 6 22H11Q15 22 15 18V17"/>'
        '<path d="M9 12H22M18.5 8.5L22 12L18.5 15.5"/>'
        '</g>'
    ),
    "Pause": (
        '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-width="2.6">'
        '<path d="M7.5 4V20" opacity=".5"/>'
        '<path d="M16.5 4V20" opacity=".5"/>'
        '<path d="M7.5 4V12"/>'
        '<path d="M16.5 4V12"/>'
        '</g>'
    ),
}

# 手势用触点与方向描边，统一保留原有光学缩放。
GESTURE_BODIES: dict[str, str] = {
    "DoubleTap": (
        '<g fill="none" stroke="currentColor" stroke-width="1.65">'
        '<path opacity=".5" d="M 9 7.5 A 3 3 0 1 0 15 7.5 A 3 3 0 1 0 9 7.5 Z"/>'
        '<path opacity=".5" d="M 6.4 10.6 A 6.4 6.4 0 1 1 17.6 10.6"/>'
        '<path d="M 10.7 17 V 9.4 A 1.45 1.45 0 0 1 13.6 9.4 V 13.4 L 16.7 14 C 17.8 14.2 18.5 15.2 18.3 16.3 L 17.7 19.6 C 17.4 21 16.2 22 14.8 22 H 10.6 C 9.5 22 8.5 21.5 7.9 20.6 L 6.1 17.9 C 5.6 17.2 5.8 16.3 6.5 15.8 C 7.2 15.3 8.1 15.5 8.6 16.2 L 9.7 17.7"/>'
        '</g>'
    ),
    "Gesture": (
        '<g fill="none" stroke="currentColor" stroke-width="1.75">'
        '<path opacity=".5" d="M 6.8 9.2 A 4.8 4.8 0 0 1 15.2 9.2"/>'
        '<path opacity=".5" d="M 4.6 7.4 A 7.6 7.6 0 0 1 17.4 7.4"/>'
        '<path d="M 11 16.2 V 9.4 A 1.5 1.5 0 0 1 14 9.4 V 13.1 L 17.4 13.7 C 18.6 13.9 19.3 15 19.1 16.2 L 18.4 19.6 C 18.1 21 16.9 22 15.5 22 H 10.7 C 9.6 22 8.6 21.5 8 20.6 L 5.7 17.3 C 5.2 16.5 5.4 15.5 6.2 15 C 7 14.5 8 14.7 8.5 15.4 L 9.8 17.2"/>'
        '</g>'
    ),
    "Pan": (
        '<g fill="none" stroke="currentColor" stroke-width="1.75">'
        '<path opacity=".5" d="M 12 2.8 V 7 M 9.6 5.2 L 12 2.8 L 14.4 5.2 M 12 21.2 V 17 M 9.6 18.8 L 12 21.2 L 14.4 18.8 M 2.8 12 H 7 M 5.2 9.6 L 2.8 12 L 5.2 14.4 M 21.2 12 H 17 M 18.8 9.6 L 21.2 12 L 18.8 14.4"/>'
        '<path d="M 8.8 12 A 3.2 3.2 0 1 0 15.2 12 A 3.2 3.2 0 1 0 8.8 12 Z"/>'
        '</g>'
    ),
    "SwipeHorizontal": (
        '<g fill="none" stroke="currentColor" stroke-width="1.75">'
        '<path opacity=".5" d="M 5.5 6.8 H 18.5 M 8.2 4.3 L 5.2 6.8 L 8.2 9.3 M 15.8 4.3 L 18.8 6.8 L 15.8 9.3"/>'
        '<path d="M 10.5 16.8 V 11.2 A 1.5 1.5 0 0 1 13.5 11.2 V 14 L 16.8 14.6 C 17.9 14.8 18.6 15.9 18.4 17 L 17.8 19.8 C 17.5 21.1 16.4 22 15 22 H 10.4 C 9.4 22 8.5 21.5 7.9 20.7 L 6.1 18.1 C 5.6 17.4 5.8 16.4 6.5 15.9 C 7.2 15.5 8.1 15.6 8.6 16.3 L 9.6 17.6"/>'
        '</g>'
    ),
    "Tap": (
        '<g fill="none" stroke="currentColor">'
        '<path stroke-width="1.8" opacity=".5" d="M 6.2 11.4 A 6.2 6.2 0 1 1 18.1 9.2"/>'
        '<path stroke-width="2" d="M 12 3.2 A 6.2 6.2 0 0 1 18.1 9.2"/>'
        '<path stroke-width="1.7" d="M 10.8 17.2 V 10 A 1.45 1.45 0 0 1 13.7 10 V 13.7 L 16.8 14.3 C 17.8 14.5 18.5 15.5 18.3 16.6 L 17.7 19.7 C 17.4 21 16.2 22 14.8 22 H 10.6 C 9.5 22 8.5 21.5 7.9 20.6 L 6.1 17.9 C 5.6 17.2 5.8 16.3 6.5 15.8 C 7.2 15.3 8.1 15.5 8.6 16.2 L 9.7 17.7"/>'
        '</g>'
    ),
}


@dataclass
class PathSpec:
    d: str
    has_fill: bool
    fill_alpha: float
    is_even_odd: bool
    has_stroke: bool
    stroke_alpha: float
    stroke_width: float
    line_cap: str
    line_join: str


@dataclass
class CalibratedIcon:
    specs: list[PathSpec]
    scale: float = 1.0
    tx: float = 0.0
    ty: float = 0.0


# 24x24 视口下的光学目标尺寸（对标原 MingCute 与 Material 18dp 光学网格）
DEFAULT_OPTICAL_SIZE = 18.0
SLOT_OPTICAL_SIZE: dict[str, float] = {
    # 播放器核心播控图标（对标原 MingCute 13.8-15.0 尺寸，圆形按钮内留白舒适）
    "Play": 15.2,
    "Pause": 14.8,
    "SkipNext": 15.8,
    "SkipPrevious": 15.8,
    # 顶栏与行尾轻量控件
    "Search": 17.2,
    "ExpandMore": 15.6,
    "MoreVert": 15.6,
    "OpenInNew": 16.5,
    # 首页文件夹与底部导航略饱满以保持视觉重心
    "Folder": 18.6,
    "HomeLine": 18.4,
    "HomeFilled": 18.4,
    "CloudLine": 18.4,
    "CloudFilled": 18.4,
    "FavoritesLine": 18.4,
    "FavoritesFilled": 18.4,
    "SettingsLine": 18.4,
    "SettingsFilled": 18.4,
}
# 特定非对称图标的光学重心微调（几何居中后叠加）
SLOT_OPTICAL_OFFSET: dict[str, tuple[float, float]] = {
    "Play": (0.65, 0.0),
}


def compute_paths_bounds(specs: list[PathSpec]) -> tuple[float, float, float, float] | None:
    """解析 SVG path 数据，计算 24x24 视口内的近似外接矩形。"""
    xs: list[float] = []
    ys: list[float] = []
    token_re = re.compile(r"[MmZzLlHhVvCcSsQqTtAa]|-?\d*\.?\d+(?:[eE][+-]?\d+)?")
    for spec in specs:
        tokens = token_re.findall(spec.d)
        i = 0
        cmd = ""
        cx = cy = sx = sy = 0.0
        while i < len(tokens):
            t = tokens[i]
            if t.isalpha():
                cmd = t
                i += 1
                if cmd in ("Z", "z"):
                    cx, cy = sx, sy
                continue
            if cmd in ("M", "L", "T"):
                x, y = float(tokens[i]), float(tokens[i + 1])
                i += 2
                cx, cy = x, y
                if cmd == "M":
                    sx, sy = cx, cy
                    cmd = "L"
                xs.append(cx)
                ys.append(cy)
            elif cmd in ("m", "l", "t"):
                dx, dy = float(tokens[i]), float(tokens[i + 1])
                i += 2
                cx += dx
                cy += dy
                if cmd == "m":
                    sx, sy = cx, cy
                    cmd = "l"
                xs.append(cx)
                ys.append(cy)
            elif cmd == "H":
                cx = float(tokens[i])
                i += 1
                xs.append(cx)
                ys.append(cy)
            elif cmd == "h":
                cx += float(tokens[i])
                i += 1
                xs.append(cx)
                ys.append(cy)
            elif cmd == "V":
                cy = float(tokens[i])
                i += 1
                xs.append(cx)
                ys.append(cy)
            elif cmd == "v":
                cy += float(tokens[i])
                i += 1
                xs.append(cx)
                ys.append(cy)
            elif cmd == "C":
                for _ in range(3):
                    x, y = float(tokens[i]), float(tokens[i + 1])
                    i += 2
                    xs.append(x)
                    ys.append(y)
                cx, cy = x, y
            elif cmd == "c":
                bx, by = cx, cy
                for k in range(3):
                    dx, dy = float(tokens[i]), float(tokens[i + 1])
                    i += 2
                    xs.append(bx + dx)
                    ys.append(by + dy)
                    if k == 2:
                        cx, cy = bx + dx, by + dy
            elif cmd in ("S", "Q"):
                for _ in range(2):
                    x, y = float(tokens[i]), float(tokens[i + 1])
                    i += 2
                    xs.append(x)
                    ys.append(y)
                cx, cy = x, y
            elif cmd in ("s", "q"):
                bx, by = cx, cy
                for k in range(2):
                    dx, dy = float(tokens[i]), float(tokens[i + 1])
                    i += 2
                    xs.append(bx + dx)
                    ys.append(by + dy)
                    if k == 1:
                        cx, cy = bx + dx, by + dy
            elif cmd in ("A", "a"):
                rx, ry = abs(float(tokens[i])), abs(float(tokens[i + 1]))
                x, y = float(tokens[i + 5]), float(tokens[i + 6])
                i += 7
                nx, ny = (x, y) if cmd == "A" else (cx + x, cy + y)
                xs.extend([cx, nx])
                ys.extend([cy, ny])
                if abs(ny - cy) < 0.01 and abs(nx - cx) > 0.1:
                    ys.extend([cy - ry, cy + ry])
                elif abs(nx - cx) < 0.01 and abs(ny - cy) > 0.1:
                    xs.extend([cx - rx, cx + rx])
                cx, cy = nx, ny
            else:
                i += 1
    if not xs:
        return None
    return (min(xs), min(ys), max(xs), max(ys))


def calibrate_icon(slot: str, specs: list[PathSpec], should_compensate_stroke: bool) -> CalibratedIcon:
    """统一校准光学尺寸、几何居中并补偿线框缩放后的描边粗细。"""
    bounds = compute_paths_bounds(specs)
    if not bounds:
        return CalibratedIcon(specs=specs)

    min_x, min_y, max_x, max_y = bounds
    raw_size = max(max_x - min_x, max_y - min_y)
    target_size = SLOT_OPTICAL_SIZE.get(slot, DEFAULT_OPTICAL_SIZE)
    scale = round(min(1.16, max(0.68, target_size / raw_size)), 3) if raw_size > 0.1 else 1.0
    if abs(scale - 1.0) < 0.02:
        scale = 1.0

    cx = (min_x + max_x) / 2.0
    cy = (min_y + max_y) / 2.0
    tx = round((12.0 - cx) * scale, 2) if abs(cx - 12.0) > 0.75 else 0.0
    ty = round((12.0 - cy) * scale, 2) if abs(cy - 12.0) > 0.75 else 0.0

    extra_tx, extra_ty = SLOT_OPTICAL_OFFSET.get(slot, (0.0, 0.0))
    tx = round(tx + extra_tx, 2)
    ty = round(ty + extra_ty, 2)
    if abs(tx) < 0.05:
        tx = 0.0
    if abs(ty) < 0.05:
        ty = 0.0

    adjusted_specs = specs
    if should_compensate_stroke and scale != 1.0:
        adjusted_specs = [
            PathSpec(
                d=sp.d,
                has_fill=sp.has_fill,
                fill_alpha=sp.fill_alpha,
                is_even_odd=sp.is_even_odd,
                has_stroke=sp.has_stroke,
                stroke_alpha=sp.stroke_alpha,
                stroke_width=round(min(2.35, max(1.45, sp.stroke_width / scale)), 2) if sp.has_stroke else sp.stroke_width,
                line_cap=sp.line_cap,
                line_join=sp.line_join,
            )
            for sp in specs
        ]
    return CalibratedIcon(specs=adjusted_specs, scale=scale, tx=tx, ty=ty)


def _parse_float(value: str | None, default: float = 0.0) -> float:
    if value is None:
        return default
    return float(value.replace("px", "").strip())


def _format_number(value: float) -> str:
    formatted = f"{value:.3f}".rstrip("0").rstrip(".")
    return "0" if formatted in ("", "-0") else formatted


def _mask_color_alpha(color: str | None) -> float | None:
    """将 SVG <mask> 内的灰度颜色转换为对应的 alpha 值。"""
    if not color or color == "none":
        return None
    c = color.strip().lower()
    if c in ("#fff", "#ffffff", "white", "currentcolor"):
        return 1.0
    if c in ("#000", "#000000", "black"):
        return 0.0
    if c in ("gray", "grey", "#808080", "#7f7f7f", "#888", "#555", "#555555", "#666", "#666666"):
        return 0.5
    m = re.match(r"^#([0-9a-f]{3}|[0-9a-f]{6})$", c)
    if m:
        hx = m.group(1)
        if len(hx) == 3:
            r, g, b = (int(ch * 2, 16) for ch in hx)
        else:
            r, g, b = int(hx[0:2], 16), int(hx[2:4], 16), int(hx[4:6], 16)
        return round((0.299 * r + 0.587 * g + 0.114 * b) / 255.0, 2)
    return 1.0


def element_to_path_d(elem: ET.Element) -> str | None:
    tag = elem.tag.split("}")[-1]
    if tag == "path":
        return elem.attrib.get("d")
    if tag == "circle":
        cx = _parse_float(elem.attrib.get("cx"))
        cy = _parse_float(elem.attrib.get("cy"))
        r = _parse_float(elem.attrib.get("r"))
        if r <= 0:
            return None
        return (
            f"M{_format_number(cx - r)},{_format_number(cy)}"
            f"a{_format_number(r)},{_format_number(r)} 0 1,0 {_format_number(2 * r)},0"
            f"a{_format_number(r)},{_format_number(r)} 0 1,0 {_format_number(-2 * r)},0Z"
        )
    if tag == "ellipse":
        cx = _parse_float(elem.attrib.get("cx"))
        cy = _parse_float(elem.attrib.get("cy"))
        rx = _parse_float(elem.attrib.get("rx"))
        ry = _parse_float(elem.attrib.get("ry"))
        if rx <= 0 or ry <= 0:
            return None
        return (
            f"M{_format_number(cx - rx)},{_format_number(cy)}"
            f"a{_format_number(rx)},{_format_number(ry)} 0 1,0 {_format_number(2 * rx)},0"
            f"a{_format_number(rx)},{_format_number(ry)} 0 1,0 {_format_number(-2 * rx)},0Z"
        )
    if tag == "rect":
        x, y = _parse_float(elem.attrib.get("x")), _parse_float(elem.attrib.get("y"))
        w, h = _parse_float(elem.attrib.get("width")), _parse_float(elem.attrib.get("height"))
        rx = _parse_float(elem.attrib.get("rx"), _parse_float(elem.attrib.get("ry"), 0.0))
        ry = _parse_float(elem.attrib.get("ry"), rx)
        rx, ry = min(rx, w / 2), min(ry, h / 2)
        if rx <= 0 and ry <= 0:
            return f"M{_format_number(x)},{_format_number(y)}h{_format_number(w)}v{_format_number(h)}h{_format_number(-w)}Z"
        return (
            f"M{_format_number(x + rx)},{_format_number(y)}"
            f"h{_format_number(w - 2 * rx)}"
            f"a{_format_number(rx)},{_format_number(ry)} 0 0,1 {_format_number(rx)},{_format_number(ry)}"
            f"v{_format_number(h - 2 * ry)}"
            f"a{_format_number(rx)},{_format_number(ry)} 0 0,1 {_format_number(-rx)},{_format_number(ry)}"
            f"h{_format_number(-(w - 2 * rx))}"
            f"a{_format_number(rx)},{_format_number(ry)} 0 0,1 {_format_number(-rx)},{_format_number(-ry)}"
            f"v{_format_number(-(h - 2 * ry))}"
            f"a{_format_number(rx)},{_format_number(ry)} 0 0,1 {_format_number(rx)},{_format_number(-ry)}Z"
        )
    if tag == "line":
        x1, y1 = _parse_float(elem.attrib.get("x1")), _parse_float(elem.attrib.get("y1"))
        x2, y2 = _parse_float(elem.attrib.get("x2")), _parse_float(elem.attrib.get("y2"))
        return f"M{_format_number(x1)},{_format_number(y1)}L{_format_number(x2)},{_format_number(y2)}"
    if tag in ("polyline", "polygon"):
        pts = re.findall(r"-?\d*\.?\d+", elem.attrib.get("points", ""))
        if len(pts) < 4:
            return None
        coords = [f"{pts[i]},{pts[i + 1]}" for i in range(0, len(pts) - 1, 2)]
        d = "M" + "L".join(coords)
        return d + "Z" if tag == "polygon" else d
    return None


def parse_svg_body(body: str, stroke_scale: float = 1.0, icon_name: str = "") -> list[PathSpec]:
    root = ET.fromstring(f'<svg xmlns="http://www.w3.org/2000/svg">{body}</svg>')
    specs: list[PathSpec] = []

    # 收集 <mask id="..."> 定义，用于拆解 Iconify 的灰度遮罩双色层
    masks: dict[str, ET.Element] = {}
    for elem in root.iter():
        if elem.tag.split("}")[-1] == "mask" and "id" in elem.attrib:
            masks[elem.attrib["id"]] = elem

    def walk(node: ET.Element, inherited: dict[str, str], is_in_mask: bool = False) -> None:
        tag = node.tag.split("}")[-1]
        if tag in ("defs", "clipPath", "title", "desc") and not is_in_mask:
            return
        if tag == "mask" and not is_in_mask:
            return

        # 若节点引用了 mask="url(#id)"，直接展开对应 mask 内部图形并跳过全画幅载体矩形
        mask_ref = node.attrib.get("mask")
        if mask_ref and not is_in_mask:
            m = re.search(r"#([^)]+)", mask_ref)
            if m and m.group(1) in masks:
                for child in masks[m.group(1)]:
                    walk(child, {}, is_in_mask=True)
                return

        attrs = dict(inherited)
        for k, v in node.attrib.items():
            attrs[k] = v
        parent_op = _parse_float(inherited.get("_effective_opacity"), 1.0)
        own_op = _parse_float(node.attrib.get("opacity"), 1.0)
        eff_op = parent_op * own_op
        attrs["_effective_opacity"] = str(eff_op)

        if tag in ("svg", "g", "mask"):
            for child in node:
                walk(child, attrs, is_in_mask=is_in_mask)
            return

        d = element_to_path_d(node)
        if not d:
            return
        fill_raw = attrs.get("fill", "none")
        stroke_raw = attrs.get("stroke", "none")
        has_fill = fill_raw != "none"
        has_stroke = stroke_raw != "none"
        if not has_fill and not has_stroke:
            has_fill = True

        fill_alpha = eff_op * _parse_float(attrs.get("fill-opacity"), 1.0)
        stroke_alpha = eff_op * _parse_float(attrs.get("stroke-opacity"), 1.0)
        if is_in_mask:
            if has_fill:
                ma = _mask_color_alpha(fill_raw)
                if ma == 0.0:
                    print(f"WARNING: black mask cutout ignored in {icon_name}")
                    has_fill = False
                elif ma is not None:
                    fill_alpha *= ma
            if has_stroke:
                ma = _mask_color_alpha(stroke_raw)
                if ma == 0.0:
                    has_stroke = False
                elif ma is not None:
                    stroke_alpha *= ma
            if not has_fill and not has_stroke:
                return

        stroke_width = _parse_float(attrs.get("stroke-width"), 1.5) * stroke_scale
        is_even_odd = attrs.get("fill-rule", "nonzero").lower() == "evenodd"
        line_cap = attrs.get("stroke-linecap", "round").lower()
        line_join = attrs.get("stroke-linejoin", "round").lower()

        specs.append(
            PathSpec(
                d=d,
                has_fill=has_fill,
                fill_alpha=round(fill_alpha, 2),
                is_even_odd=is_even_odd,
                has_stroke=has_stroke,
                stroke_alpha=round(stroke_alpha, 2),
                stroke_width=round(stroke_width, 2),
                line_cap=line_cap,
                line_join=line_join,
            ),
        )

    walk(root, {}, is_in_mask=False)
    return specs


def fetch_iconify_batch(prefix: str, names: list[str]) -> dict[str, dict]:
    unique_names = sorted(set(names))
    icons_by_name: dict[str, dict] = {}
    for start_index in range(0, len(unique_names), BATCH_ICON_COUNT):
        chunk = unique_names[start_index : start_index + BATCH_ICON_COUNT]
        url = f"https://api.iconify.design/{prefix}.json?icons={','.join(chunk)}"
        request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
        for attempt_index in range(3):
            try:
                with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
                    payload = response.read().decode("utf-8").strip()
                if payload.startswith("{"):
                    data = json.loads(payload)
                    icons_by_name.update(data.get("icons", {}))
                    break
            except (urllib.error.URLError, TimeoutError, json.JSONDecodeError):
                pass
            time.sleep(RETRY_DELAY_SECONDS * (attempt_index + 1))
        else:
            raise RuntimeError(f"Failed to fetch {prefix} batch starting at {start_index}")
        if start_index + BATCH_ICON_COUNT < len(unique_names):
            time.sleep(BATCH_DELAY_SECONDS)
    return icons_by_name


def format_path_call(spec: PathSpec) -> str:
    d_escaped = spec.d.replace("\\", "\\\\").replace('"', '\\"')
    if spec.has_fill and not spec.has_stroke:
        args = [f'"{d_escaped}"']
        if spec.fill_alpha < 0.99:
            args.append(f"alpha = {spec.fill_alpha}f")
        if spec.is_even_odd:
            args.append("isEvenOdd = true")
        return f"fillPath({', '.join(args)})"
    if spec.has_stroke and not spec.has_fill:
        args = [f'"{d_escaped}"']
        if abs(spec.stroke_width - 1.5) > 0.01:
            args.append(f"width = {spec.stroke_width}f")
        if spec.stroke_alpha < 0.99:
            args.append(f"alpha = {spec.stroke_alpha}f")
        if spec.line_cap != "round":
            args.append(f"cap = StrokeCap.{spec.line_cap.capitalize()}")
        if spec.line_join != "round":
            args.append(f"join = StrokeJoin.{spec.line_join.capitalize()}")
        return f"strokePath({', '.join(args)})"
    return (
        f'IconPathSpec(d = "{d_escaped}", hasFill = {str(spec.has_fill).lower()}, '
        f"fillAlpha = {spec.fill_alpha}f, isEvenOdd = {str(spec.is_even_odd).lower()}, "
        f"hasStroke = {str(spec.has_stroke).lower()}, strokeAlpha = {spec.stroke_alpha}f, "
        f"strokeWidth = {spec.stroke_width}f)"
    )


def generate_app_icons_kt(icons_by_slot: dict[str, CalibratedIcon]) -> str:
    has_custom_cap = any(
        spec.has_stroke and not spec.has_fill and spec.line_cap != "round"
        for icon in icons_by_slot.values()
        for spec in icon.specs
    )
    has_custom_join = any(
        spec.has_stroke and not spec.has_fill and spec.line_join != "round"
        for icon in icons_by_slot.values()
        for spec in icon.specs
    )
    lines = [
        "// Solar Icons Line Duotone、Bold 与底部导航选中态 Bold Duotone（CC BY 4.0，480 Design）。",
        "// 由 scripts/sync_icons.py 自动生成，请勿手工修改路径数据。",
        "package one.only.player.core.ui.designsystem",
        "",
    ]
    if has_custom_cap:
        lines.append("import androidx.compose.ui.graphics.StrokeCap")
    if has_custom_join:
        lines.append("import androidx.compose.ui.graphics.StrokeJoin")
    lines.append("import androidx.compose.ui.graphics.vector.ImageVector")
    lines.append("")
    lines.append("object AppIcons {")
    for slot, icon in icons_by_slot.items():
        lines.append(f"    val {slot}: ImageVector by lazy {{")
        lines.append("        vectorIcon(")
        lines.append(f'            name = "AppIcons.{slot}",')
        lines.append("            paths = listOf(")
        for spec in icon.specs:
            lines.append(f"                {format_path_call(spec)},")
        lines.append("            ),")
        if icon.scale != 1.0:
            lines.append(f"            scale = {icon.scale}f,")
        if icon.tx != 0.0:
            lines.append(f"            translateX = {icon.tx}f,")
        if icon.ty != 0.0:
            lines.append(f"            translateY = {icon.ty}f,")
        lines.append("        )")
        lines.append("    }")
    lines.append("}")
    lines.append("")
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description="Sync Solar Compose icons from Iconify.")
    parser.add_argument("--check-only", action="store_true", help="Verify all icons without writing files.")
    args = parser.parse_args()

    standard_names = {
        slot: f"{base}-{SOLAR_ICON_STYLE_OVERRIDES.get(slot, 'line-duotone')}"
        for slot, base in SOLAR_ICON_MAP.items()
    }
    filled_names = {slot: f"{base}-bold-duotone" for slot, base in SOLAR_FILLED_ICON_MAP.items()}
    icon_names = standard_names | filled_names
    print(f"Fetching {len(set(icon_names.values()))} Solar icons...")
    solar_raw = fetch_iconify_batch("solar", list(icon_names.values()))
    missing = sorted(set(icon_names.values()) - solar_raw.keys())
    if missing:
        print(f"ERROR: missing Solar icons: {missing}")
        return 1

    icons = {
        slot: calibrate_icon(
            slot,
            parse_svg_body(solar_raw[name]["body"], stroke_scale=1.65 / 1.5, icon_name=name),
            should_compensate_stroke=True,
        )
        for slot, name in standard_names.items()
    }
    icons.update(
        (slot, calibrate_icon(slot, parse_svg_body(solar_raw[name]["body"], icon_name=name), should_compensate_stroke=False))
        for slot, name in filled_names.items()
    )
    icons.update(
        (slot, calibrate_icon(slot, parse_svg_body(body, icon_name=slot), should_compensate_stroke=False))
        for slot, body in CUSTOM_LINE_BODIES.items()
    )
    icons.update(
        (slot, CalibratedIcon(specs=parse_svg_body(body, icon_name=slot), scale=0.94))
        for slot, body in GESTURE_BODIES.items()
    )
    empty = [slot for slot, icon in icons.items() if not icon.specs]
    if empty:
        print(f"ERROR: empty parsed paths: {empty}")
        return 1

    print(f"Verified {len(icons)} semantic icons, including {len(filled_names)} filled navigation states.")
    if not args.check_only:
        (DESIGN_SYSTEM_DIR / "AppIcons.kt").write_text(generate_app_icons_kt(icons), encoding="utf-8")
        print("Generated AppIcons.kt!")
    return 0


if __name__ == "__main__":
    sys.exit(main())
