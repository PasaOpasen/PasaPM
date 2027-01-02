#!/usr/bin/env python3
"""ADB-хелпер для ручной проверки Pasa PM на телефоне."""

from __future__ import annotations

import argparse
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent
OUT = ROOT / "out"
PACKAGE = "com.pasa.pm"
ACTIVITY = f"{PACKAGE}/com.pasa.pm.MainActivity"
TABS = ["Респланы", "Команды", "Найм"]


def adb(*args: str, timeout: int = 25, binary: bool = False) -> subprocess.CompletedProcess:
    return subprocess.run(
        ["adb", *args],
        capture_output=True,
        timeout=timeout,
        text=not binary,
    )


def ensure_out() -> Path:
    OUT.mkdir(parents=True, exist_ok=True)
    return OUT


def dump_xml(path: Path | None = None) -> ET.Element:
    ensure_out()
    target = path or (OUT / "cur.xml")
    adb("shell", "uiautomator", "dump", "/sdcard/pasa-pm-ui.xml")
    pulled = adb("pull", "/sdcard/pasa-pm-ui.xml", str(target))
    if pulled.returncode != 0 or not target.is_file() or target.stat().st_size == 0:
        time.sleep(0.4)
        adb("shell", "uiautomator", "dump", "/sdcard/pasa-pm-ui.xml")
        adb("pull", "/sdcard/pasa-pm-ui.xml", str(target))
    return ET.parse(target).getroot()


def parse_bounds(bounds: str) -> tuple[int, int, int, int]:
    left, right = bounds.split("][")
    x1, y1 = map(int, left[1:].split(","))
    x2, y2 = map(int, right[:-1].split(","))
    return x1, y1, x2, y2


def center(bounds: str) -> tuple[int, int]:
    x1, y1, x2, y2 = parse_bounds(bounds)
    return (x1 + x2) // 2, (y1 + y2) // 2


def nodes(root: ET.Element) -> list[ET.Element]:
    found = []
    for node in root.iter("node"):
        bounds = node.attrib.get("bounds", "")
        if bounds and bounds != "[0,0][0,0]":
            found.append(node)
    return found


def label(node: ET.Element) -> str:
    return (node.attrib.get("text") or node.attrib.get("content-desc") or "").strip()


def find_nodes(root: ET.Element, text: str, exact: bool = False) -> list[ET.Element]:
    hits = []
    for node in nodes(root):
        value = label(node)
        if not value:
            continue
        if value == text if exact else text in value:
            hits.append(node)
    return hits


def tap_xy(x: int, y: int) -> None:
    adb("shell", "input", "tap", str(x), str(y))


def tap_bounds(bounds: str) -> tuple[int, int]:
    x, y = center(bounds)
    tap_xy(x, y)
    return x, y


def screenshot(name: str) -> Path:
    ensure_out()
    path = OUT / f"{name}.png"
    with path.open("wb") as handle:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=handle, check=True)
    return path


def window_dump() -> str:
    return adb("shell", "dumpsys", "window").stdout


def status() -> dict[str, str]:
    devices = adb("devices", "-l").stdout.strip()
    pid = adb("shell", "pidof", PACKAGE).stdout.strip()
    power = adb("shell", "dumpsys", "power").stdout
    window = window_dump()
    wakefulness = next((line.strip() for line in power.splitlines() if "mWakefulness=" in line), "")
    locked = "isKeyguardShowing=true" in window
    focus = next((line.strip() for line in window.splitlines() if "mCurrentFocus=" in line), "")
    return {
        "devices": devices,
        "pid": pid or "-",
        "wakefulness": wakefulness,
        "locked": str(locked),
        "focus": focus,
    }


def print_status() -> int:
    info = status()
    for key in ("devices", "pid", "wakefulness", "locked", "focus"):
        print(f"{key}: {info[key]}")
    if info["locked"] == "True":
        print("Телефон заблокирован. Нужен PIN пользователя, угадывать его нельзя.")
        return 2
    if not info["pid"] or info["pid"] == "-":
        print("Приложение не запущено.")
        return 1
    return 0


def keep_awake() -> None:
    adb("shell", "svc", "power", "stayon", "usb")
    print("stayon usb включён. Если экран всё равно гаснет, разблокируйте телефон.")


def wait_ui(seconds: float = 1.2) -> None:
    time.sleep(seconds)


def tap_text(text: str, exact: bool = False) -> int:
    root = dump_xml()
    hits = find_nodes(root, text, exact=exact)
    visible = []
    for node in hits:
        _, y1, _, y2 = parse_bounds(node.attrib["bounds"])
        if y2 > y1:
            visible.append(node)
    if not visible:
        print(f"Не найдено: {text}")
        return 2
    x, y = tap_bounds(visible[0].attrib["bounds"])
    print(f"tap {label(visible[0])!r} @ {x},{y}")
    return 0


def tap_desc(desc: str) -> int:
    root = dump_xml()
    hits = [node for node in nodes(root) if node.attrib.get("content-desc") == desc]
    if not hits:
        print(f"Не найдено: {desc}")
        return 2
    x, y = tap_bounds(hits[0].attrib["bounds"])
    print(f"tap {desc!r} @ {x},{y}")
    return 0


def open_settings() -> int:
    root = dump_xml()
    labels = [label(node) for node in nodes(root)]
    if "Сохранить копию базы" in labels:
        print("settings already open")
        return 0
    gears = [node for node in nodes(root) if node.attrib.get("content-desc") == "Настройки"]
    if not gears:
        print("Шестерёнка настроек не найдена")
        return 2
    tap_bounds(gears[0].attrib["bounds"])
    wait_ui()
    print("settings opened")
    return 0


def open_tab(name: str) -> int:
    if name not in TABS:
        print("Неизвестная вкладка:", name)
        print("Доступны:", ", ".join(TABS))
        return 2
    root = dump_xml()
    hits = [
        node
        for node in nodes(root)
        if label(node) == name
    ]
    if not hits:
        print(f"Вкладка не найдена: {name}")
        return 2
    lowest = max(hits, key=lambda node: parse_bounds(node.attrib["bounds"])[1])
    tap_bounds(lowest.attrib["bounds"])
    wait_ui()
    print(f"tab {name}")
    return 0


def print_dump() -> None:
    root = dump_xml()
    for node in nodes(root):
        value = label(node)
        if not value:
            continue
        extra = ""
        if node.attrib.get("checkable") == "true":
            extra = f" checked={node.attrib.get('checked')}"
        print(f"{node.attrib.get('bounds')} {value}{extra}")


def prepare() -> int:
    keep_awake()
    info = status()
    if "device" not in info["devices"]:
        print(info["devices"])
        return 1
    if info["locked"] == "True":
        print("Разблокируйте телефон PIN-кодом.")
        return 2
    if info["pid"] == "-":
        adb("shell", "am", "start", "-n", ACTIVITY)
        wait_ui(1.5)
    return print_status()


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Проверка Pasa PM по USB")
    sub = parser.add_subparsers(dest="cmd", required=True)
    sub.add_parser("status")
    sub.add_parser("prepare")
    sub.add_parser("keep-awake")
    sub.add_parser("dump")
    shot = sub.add_parser("shot")
    shot.add_argument("name")
    tap = sub.add_parser("tap")
    tap.add_argument("text")
    tap.add_argument("--exact", action="store_true")
    tab = sub.add_parser("tab")
    tab.add_argument("name")
    sub.add_parser("settings")
    sub.add_parser("fab")
    return parser


def main() -> int:
    args = build_parser().parse_args()
    if args.cmd == "status":
        return print_status()
    if args.cmd == "prepare":
        return prepare()
    if args.cmd == "keep-awake":
        keep_awake()
        return 0
    if args.cmd == "dump":
        print_dump()
        return 0
    if args.cmd == "shot":
        path = screenshot(args.name)
        print(path)
        return 0
    if args.cmd == "tap":
        return tap_text(args.text, exact=args.exact)
    if args.cmd == "tab":
        return open_tab(args.name)
    if args.cmd == "settings":
        return open_settings()
    if args.cmd == "fab":
        code = tap_desc("Добавить")
        if code == 0:
            wait_ui()
        return code
    return 1


if __name__ == "__main__":
    sys.exit(main())
