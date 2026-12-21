"""Animated cuboid models for Soul Tools items and player attachments."""
import json
import struct
import zlib
from math import sqrt


POSES = 16
GEAR_STRIDE = 128
WORN = 10000
CRANK = 10100
HELMET_CHAMBER = 10300
TINTS = ("motor", "chamber", *(f"upgrade_{i}" for i in range(8)))
MATERIALS = ("wooden", "stone", "iron", "golden", "diamond", "netherite", "soul")
TYPES = ("drill", "hammer", "claws", "helmet", "chestplate", "leggings", "boots")
PALETTES = (
    (0x98683D, 0x573521, 0xE1AD67, 0xF4BE67),
    (0x828A90, 0x48505A, 0xCAD0CF, 0xC8B474),
    (0xAAB8BB, 0x4B5A64, 0xE7EFE4, 0xE09355),
    (0xBE843A, 0x634326, 0xFFDB7D, 0xFFC448),
    (0x337C87, 0x1C4558, 0x87DCC9, 0x64F0D5),
    (0x6B5869, 0x392F42, 0xB6A5A6, 0xF27D5B),
    (0x4C679E, 0x202744, 0x87BCD5, 0x79FAF2),
)


def write(resources, name, value):
    path = resources / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, separators=(",", ":")) + "\n", encoding="utf-8")


def png(path, width, height, rows, alpha=False):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n"
                     + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6 if alpha else 2, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b""))


def sprite(resources, path, color, emissive=False):
    """Create opaque metal tiles. The lamps use four progressively lit frames."""
    height = 64 if emissive else 16
    rows = bytearray()
    for y in range(height):
        rows.append(0)
        for x in range(16):
            seam = 12 if x % 8 == 0 else -11 if x % 8 == 7 else 0
            grain = ((x * 13 + y % 16 * 11) % 9) - 4
            pulse = (0, 12, 22, 12)[y // 16] if emissive else 0
            rows.extend(max(0, min(255, ((color >> shift) & 255) + seam + grain + pulse))
                        for shift in (16, 8, 0))
    name = resources / f"assets/soultech/textures/item/rig/{path}.png"
    png(name, 16, height, rows)
    if emissive:
        write(resources, f"assets/soultech/textures/item/rig/{path}.png.mcmeta", {"animation": {"frametime": 4}})


def box(start, end, finish="plate", rotation=None, tint=None):
    faces = {face: {"texture": f"#{finish}", "uv": [0, 0, 16, 16]}
             for face in ("north", "south", "west", "east", "up", "down")}
    if tint is not None:
        for face in faces.values():
            face["tintindex"] = tint
    part = {"from": start, "to": end, "faces": faces}
    if rotation is not None:
        axis, angle, origin = rotation
        part["rotation"] = {"axis": axis, "angle": angle, "origin": origin}
    return part


def rotor_box(start, end, finish, phase):
    """Rotate a drill vane around its Z shaft using vanilla's ±45 degree cuboids."""
    quadrant = (phase + 2) // 4
    angle = (phase - quadrant * 4) * 22.5
    points = []
    for x, y in ((start[0], start[1]), (end[0], start[1]), (start[0], end[1]), (end[0], end[1])):
        x, y = x - 8, y - 8
        for _ in range(quadrant % 4):
            x, y = -y, x
        points.append((x + 8, y + 8))
    return box([min(x for x, y in points), min(y for x, y in points), start[2]],
               [max(x for x, y in points), max(y for x, y in points), end[2]], finish,
               ("z", angle, [8, 8, 8]) if angle else None)


def drill(phase):
    housing = [box([4, 5, 6], [12, 11, 15], "dark"), box([4.5, 5.5, 7], [11.5, 10.5, 15.5]),
               box([5, 6, 5.5], [11, 10, 7], "trim"),
               box([10.8, 1.4, 11.6], [13.4, 6, 14.4], "dark"),
               box([9.8, 5.1, 11.4], [13.4, 6.4, 14.6], "trim"),
               box([1.6, 2.7, 7.1], [3.3, 8.5, 9.4], "trim"),
               box([1.6, 7.5, 7.1], [4.5, 8.7, 9.4], "dark"),
               box([1.6, 2.4, 7.1], [4.5, 3.6, 9.4], "dark"),
               box([4, 7, 9], [4.45, 9, 13], "lamp"), box([11.55, 7, 9], [12, 9, 13], "lamp"),
               box([6, 10.7, 8], [10, 11.4, 13.5], "trim"), box([7.2, 7.2, -2], [8.8, 8.8, 6], "trim")]
    vanes = [rotor_box([7, 8.5, 2.8], [9.5, 11.3, 5.5], "plate", phase),
             rotor_box([8.4, 6.7, 1.2], [10.5, 9.1, 3.5], "trim", phase),
             rotor_box([6.1, 6.1, -0.2], [8.3, 8.2, 1.9], "plate", phase),
             rotor_box([7, 7.6, -2.5], [9, 8.5, -0.2], "trim", phase)]
    return housing + vanes


def hammer(phase):
    stroke = phase / 4
    return [box([6.7, -9, 6.7], [9.3, 24, 9.3], "dark"), box([6.2, -9.6, 6.2], [9.8, -7, 9.8], "trim"),
            box([6.2, -7, 6.2], [9.8, -3, 9.8]), box([6.2, 1, 6.2], [9.8, 7, 9.8]),
            box([1, 17, 2.5], [15, 26.5, 13.5]),
            box([-3, 16.4, 1.75], [2, 27.1, 14.25], "dark"),
            box([14, 16.4, 1.75], [19, 27.1, 14.25], "dark"),
            box([-5.2 - stroke, 17.1, 2], [-2.7, 26.4, 14], "trim"),
            box([18.7, 17.1, 2], [21.2 + stroke, 26.4, 14], "trim"),
            box([4.8, 20.1, 2], [11.2, 23.5, 2.8], "lamp")]


def claws(phase):
    cuff = [box([4.6, -.5, 6.1], [11.4, 4.8, 9.9], "dark"),
            box([4.3, 3, 5.8], [11.7, 8.7, 10.2], "dark"),
            box([3.9, 7.9, 5.5], [12.1, 9.05, 10.5]),
            box([5.1, 8, 5.28], [10.9, 8.7, 5.55], "lamp"),
            box([4, 3.7, 6], [12, 4.7, 10], "trim")]
    for n, x in enumerate((4.9, 6.65, 8.4, 10.15)):
        tip = 15.7 + (.6 if n in (1, 2) else 0) + phase / 3
        cuff.extend((box([x - .12, 8.7, 7.2], [x + 1.07, 10.2, 8.8]),
                     box([x, 9.8, 7.52], [x + .95, tip, 8.48], "trim"),
                     box([x + .22, tip, 7.67], [x + .73, tip + .52, 8.33], "trim")))
    return cuff


def armor(kind):
    if kind == "helmet":
        return [box([3, 6, 3], [13, 13, 13]), box([2.6, 10, 2.6], [13.4, 13.5, 13.4], "trim"),
                box([3, 11, 2.5], [13, 12.7, 4], "dark"),
                box([2.5, 5, 5], [4, 9, 12], "dark"),
                box([12, 5, 5], [13.5, 9, 12], "dark")]
    if kind == "chestplate":
        parts = [box([3, 3, 5], [13, 13, 11]), box([2.5, 9, 4.7], [13.5, 12.7, 11.3], "trim"),
                box([1, 8.5, 5.2], [4, 13, 10.8], "dark"), box([12, 8.5, 5.2], [15, 13, 10.8], "dark"),
                box([5, 5, 4.5], [11, 9.7, 5], "dark"), box([6, 6.5, 4.1], [10, 8.5, 4.6], "lamp"),
                box([3, 2.5, 4.8], [13, 4.5, 11.15], "dark")]
        for part in parts:
            for point in (part["from"], part["to"]):
                if point[1] < 8:
                    point[1] = 8 + (point[1] - 8) * 1.5
        return parts
    if kind == "leggings":
        return [box([2.4, 11, 5], [13.6, 14.5, 11], "dark"), box([3, 2, 5.4], [7.5, 12, 10.6]),
                box([8.5, 2, 5.4], [13, 12, 10.6]), box([2.7, 5, 4.9], [7.7, 8, 5.6], "trim"),
                box([8.3, 5, 4.9], [13.3, 8, 5.6], "trim"), box([6.8, 12, 4.6], [9.2, 14, 5.1], "lamp")]
    return [box([2, 2, 4], [7.5, 8, 11.5]), box([8.5, 2, 4], [14, 8, 11.5]),
            box([1.8, 1.5, 3.7], [7.7, 3.2, 11.8], "dark"), box([8.3, 1.5, 3.7], [14.2, 3.2, 11.8], "dark"),
            box([2.7, 3.2, 3.65], [7, 5.1, 4.2], "trim"), box([9, 3.2, 3.65], [13.3, 5.1, 4.2], "trim"),
            box([2.5, 7, 4.6], [7, 9.5, 10.8], "trim"), box([9, 7, 4.6], [13.5, 9.5, 10.8], "trim")]


def attachments():
    return ([box([3.4, 11.4, 2.4], [12.6, 13.3, 4.6], "dark"),
             box([2.7, 12.3, 3.1], [13.3, 14, 12.9], "trim")],
            [box([3.1, 4, 4.6], [12.9, 12, 6], "dark"), box([3.2, 7, 4], [12.8, 11.3, 4.9]),
             box([5, 6, 3.6], [11, 8.7, 4.25], "trim"), box([6.5, 6.7, 3.3], [9.5, 8.1, 3.75], "lamp")],
            [box([4.7, 7, 4.5], [11.3, 11, 10.8], "trim"), box([4.5, 6, 5], [11.5, 7.5, 10.4], "dark")],
            [box([5.2, 5.1, 4.55], [10.8, 10.5, 6], "dark"), box([5.4, 6, 4.2], [10.6, 9.4, 4.85]),
             box([6.1, 6.1, 3.85], [9.9, 7.4, 4.4], "trim")],
            [box([5.1, 4.4, 3.8], [10.9, 7.8, 9.8]), box([4.9, 4.25, 3.5], [11.1, 5.6, 10.05], "dark"),
             box([5.6, 5.7, 3.5], [10.4, 7.1, 4.1], "trim")])


def crank(handle):
    if handle:
        parts = [box([7.1, 7.1, 3], [8.9, 8.9, 9.6], "trim"),
                 box([6.7, 6.7, 4.9], [9.3, 9.3, 6.3], "dark"),
                 box([6.2, 6.65, 9.1], [9.8, 9.35, 10.55], "trim")]
        for sign in (-1, 1):
            for x1, x2, y1, y2 in ((6, 10, 1.35, 2.65), (5.3, 6.65, 2.65, 5.15),
                                   (9.35, 10.7, 2.65, 5.15), (6, 10, 5.15, 6.5)):
                y = sorted((8 + y1 * sign, 8 + y2 * sign))
                parts.append(box([x1, y[0], 9.2], [x2, y[1], 10.35], "plate"))
        for part in parts:
            start, end = part["from"], part["to"]
            part["from"] = [16 - end[1], start[0], start[2]]
            part["to"] = [16 - start[1], end[0], end[2]]
        return parts
    return [box([4.5, 4.5, 5.1], [11.5, 11.5, 8.8], "dark"),
            box([4.9, 4.9, 8.7], [11.1, 11.1, 9.8]),
            box([6, 6, 9.75], [10, 10, 10.8], "trim"),
            box([6.65, 6.65, 10.7], [9.35, 9.35, 11.8], "dark")]


def tube(x, y, start, end, radius, finish, tint=None):
    bands = (-1, -.84, -.63, -.32, .32, .63, .84, 1)
    parts = []
    for low, high in zip(bands, bands[1:]):
        half_width = sqrt(1 - ((low + high) / 2) ** 2) * radius
        parts.append(box([x - half_width, y + low * radius, start],
                         [x + half_width, y + high * radius, end], finish, tint=tint))
    return parts


def motor(phase):
    return (tube(8, 8, 5.4, 12.4, 4.15, "plate")
            + tube(8, 8, 4.55, 5.4, 4.3, "trim")
            + tube(8, 8, 12.4, 13.1, 3.95, "dark")
            + tube(8, 8, 3.35, 4.55, 2.2, "dark")
            + [rotor_box([7.42, 7.42, .8], [8.58, 8.58, 3.35], "trim", phase * 3),
               box([5.5, 7.2, 13.05], [6.6, 8.7, 14.45], "trim"),
               box([9.4, 7.2, 13.05], [10.5, 8.7, 14.45], "trim")])


def modules(motor_shape, chamber, x, y, z):
    def part(x1, y1, z1, x2, y2, z2, finish, tint=None):
        return box([x + x1, y + y1, z + z1], [x + x2, y + y2, z + z2], finish, tint=tint)

    parts = []
    if motor_shape == 1:
        parts.append(part(-1.4, -.7, -1.6, 1.4, .6, 1.6, "dark"))
        for key in crank(True):
            start, end = key["from"], key["to"]
            # The stem enters the housing from the top, with the key spanning sideways.
            corner = lambda v: [(v[0] - 8) * .54, (v[2] - 3) * .54, (v[1] - 8) * .54]
            a, b = corner(start), corner(end)
            parts.append(part(*a, *b, "neutral", 0))
    elif motor_shape == 2:
        parts.extend(tube(x, y + 1.75, z - 2.1, z + 2.1, 1.82, "neutral", 0))
        parts.extend([part(-.65, 1.08, -2.8, .65, 2.42, -2.06, "trim"),
                      part(-1.05, .45, 2.08, 1.05, 3.05, 2.45, "dark")])
    if chamber:
        parts.extend([part(-2.56, -.75, 2.25, 2.56, 1.1, 6.35, "dark"),
                      part(-2.34, .75, 2.47, 2.34, 2.46, 6.13, "neutral", 1),
                      part(-1.85, 2.45, 2.7, 1.85, 2.6, 5.95, "dark")])
        for i in range(8):
            u = -1.6 + (i % 4) * .84
            v = 2.95 + (i // 4) * 1.54
            parts.append(part(u, 2.6, v, u + .67, 2.78, v + 1.25, "neutral", i + 2))
    return parts


def indicator(motor_shape, chamber):
    """Mounted on the front of the actual armor, on top of the frame's trim."""
    parts = []
    for part in modules(motor_shape, chamber, 8, 4, 6):
        start, end = part["from"], part["to"]
        part["from"] = [8 + (start[0] - 8) * .69, 8 - (end[2] - 8) * .7, 5 - (end[1] - 4) * .62]
        part["to"] = [8 + (end[0] - 8) * .69, 8 - (start[2] - 8) * .7, 5 - (start[1] - 4) * .62]
        parts.append(part)
    return parts


def helmet_chamber():
    parts = [box([3, 12.4, 2.35], [13, 14.1, 4.1], "dark"),
             box([3.4, 12.7, 2.17], [12.6, 13.85, 2.5], "neutral", tint=1)]
    for i in range(8):
        x = 4.05 + i * 1.03
        parts.append(box([x, 13, 1.99], [x + .74, 13.55, 2.2], "neutral", tint=i + 2))
    return parts


def rear_module(motor_shape):
    # Mount the tool drive at the center of the chestplate's back.
    parts = modules(motor_shape, False, 8, 7.8, 8)
    for part in parts:
        a, b = part["from"], part["to"]
        part["from"] = [a[0], 7.8 - (b[2] - 8), 11 + (a[1] - 7.8)]
        part["to"] = [b[0], 7.8 - (a[2] - 8), 11 + (b[1] - 7.8)]
    return parts


def component(kind, phase):
    if kind == "motor":
        return motor(phase)
    if kind == "crank":
        return crank(True)
    return [box([3, 3, 4], [13, 13, 12], "dark"), box([3.4, 3.4, 4], [12.6, 12.6, 5], "trim"),
            box([4.6, 4.6, 3.5], [11.4, 11.4, 4.6]), box([5, 7, 3.2], [11, 9, 3.7], "lamp"),
            box([4.8, 11.5, 5.5], [11.2, 13.3, 10.5])]


def pose(rotation, translation, scale):
    return {"rotation": rotation, "translation": translation, "scale": [scale] * 3}


def display(kind):
    scale, y = {"hammer": (.38, -1), "drill": (.73, 0), "claws": (.8, -1.2)}.get(kind, (.79, 0))
    hand = {"drill": ([-12, 28, 3], [-1, 1.8, 3.8], .96),
            "hammer": ([8, 72, 8], [0, 2.05, 1.5], .78),
            "claws": ([-90, 0, 0], [0, -2, 1], .55)}.get(kind, ([5, -25, 5], [0, 1.6, 0], .68))
    first_person = {
        "drill": ([3, -7, 0], [.6, 1.25, 0], .72),
        "hammer": ([7, 72, 8], [0, 1.45, 0], .52),
        "claws": ([-90, 0, 0], [0, -2, 2], .55),
    }.get(kind, hand)
    gui = [5, 15, -35] if kind == "crank" else [22, 35, 0] if kind == "motor" else [25, 135, 0]
    return {"gui": pose(gui, [0, y, 0], scale), "ground": pose([0, 0, 0], [0, 2, 0], .42),
            "fixed": pose([0, 180, 0], [0, 0, 0], .72), "thirdperson_righthand": pose(*hand),
            "firstperson_righthand": pose(*first_person)}


def flat_icon(resources, name, palette):
    dark, plate, edge, light = palette[1], palette[0], palette[2], palette[3]
    pixels = {}
    if name == "diamond_gear":
        for x in range(16):
            for y in range(16):
                distance = abs(2 * x - 15) + abs(2 * y - 15)
                if 4 <= distance <= 14:
                    pixels[x, y] = (dark if distance == 14 else edge if distance == 6 else
                                    light if distance == 4 else plate)
    elif name == "rope":
        for x in range(16):
            for y in range(16):
                distance = ((x - 7.3) / 5.4) ** 2 + ((y - 7.6) / 3.8) ** 2
                if .18 < distance < 1.55:
                    pixels[x, y] = dark if distance > 1.15 or distance < .29 else edge if (x + y) % 4 < 2 else plate
        for x, y in ((10, 10), (11, 10), (11, 11), (12, 11), (12, 12), (13, 12), (13, 13), (12, 13)):
            pixels[x, y] = edge if x + y in (20, 22, 24) else plate
    else:
        memory = name == "memory_accessor"
        for x in range(3, 13):
            for y in range(2, 14):
                if (x, y) in ((3, 2), (12, 2), (3, 13), (12, 13)):
                    continue
                pixels[x, y] = dark if x in (3, 12) or y in (2, 13) else edge if y == 3 else plate
        for x in (4, 6, 9, 11):
            pixels[x, 14] = 0xD6A454
        if memory:
            glyph = (".#..#.", ".####.", "##..##", "..##..", ".#..#.")
        elif name.startswith("speed_"):
            glyph = ("..##..", ".####.", "##..##", "..##..", ".####.", "##..##")
        elif name.startswith("fortune_"):
            glyph = ("..##..", ".#..#.", "#.##.#", "#.##.#", ".#..#.", "..##..")
        elif name.startswith("multiply_"):
            glyph = ("#....#", ".#..#.", "..##..", "..##..", ".#..#.", "#....#")
        else:
            icons = {
                "damage": ("....##", "...##.", "..##..", "###...", ".##...", "#..#.."),
                "beheading": (".####.", "##..##", "#.#..#", "#.##.#", ".####.", "..##.."),
                "echo": ("#.....", ".##...", "...#..", "...#..", ".##...", "#....."),
                "air_slash": ("....##", "..###.", "###...", "..###.", "....##", "......"),
                "boon_of_stone": ("..##..", ".####.", "##..##", ".####.", "..##..", "......"),
                "silk_touch": ("#....#", ".#..#.", "..##..", "..##..", ".#..#.", "#....#"),
                "hammer": ("#####.", "#####.", "..#...", "..#...", "..#...", "..#..."),
                "night_vision": ("..##..", ".#..#.", "#.##.#", "#.##.#", ".#..#.", "..##.."),
                "breathing": ("...#..", "..###.", ".#####", ".#####", "..###.", "...#.."),
                "flight": ("#....#", "##..##", "###.##", ".####.", "..##..", "...#.."),
                "feeding": ("..##..", ".####.", "####.#", "######", ".####.", "..##.."),
                "gilded": (".#..#.", "######", "#....#", "######", ".####.", "......"),
                "lava_immunity": ("...#..", "..##..", ".###..", ".####.", "######", ".####."),
                "radiation_shielding": ("..##..", "##..##", "..##..", "..##..", "##..##", "......"),
                "debuff_remover": (".#..#.", "..##..", "##..##", "##..##", "..##..", ".#..#."),
                "phase": ("#.##.#", "#.##.#", "..##..", "..##..", "#.##.#", "#.##.#"),
                "death_protection": ("..##..", ".####.", "######", "..##..", "..##..", ".#..#."),
                "monk": (".####.", "##..##", "#.##.#", "#.##.#", ".####.", "..##.."),
                "health_flat": (".#..#.", "######", "######", ".####.", "..##..", "......"),
                "health_multiply": ("#....#", ".#..#.", "..##..", "..##..", ".#..#.", "#....#"),
                "step_assist": ("....##", "....##", "..####", "..####", "######", "######"),
                "regeneration": ("..##..", "..##..", "######", "######", "..##..", "..##.."),
                "evasion": (".#....", ".##...", ".###..", "...##.", "....#.", "......"),
                "strength": ("..####", "..#..#", "###..#", "######", ".####.", "......"),
                "luck": (".#..#.", "..##..", "##..##", "##..##", "..##..", "..#..."),
                "reach": ("#.....", ".#....", "..#...", "...###", "....##", "...#.#"),
                "smelter": ("######", "#....#", "#.##.#", "#....#", "#.##.#", "######"),
                "magnet": ("##..##", "##..##", "##..##", "#....#", ".####.", "..##.."),
                "solar": ("..##..", "#.##.#", ".####.", ".####.", "#.##.#", "..##.."),
                "trash": ("..##..", "######", ".#..#.", ".#..#.", ".#..#.", ".####."),
            }
            damage_glyphs = {
                "igneous": icons["lava_immunity"], "cryogenic": icons["silk_touch"],
                "electric": ("...##.", "..##..", ".####.", "..##..", ".##...", "##...."),
                "arcane": ("..##..", "#....#", ".####.", ".####.", "#....#", "..##.."),
                "necrotic": icons["beheading"], "explosive": ("#....#", ".#..#.", ".####.", ".####.", ".#..#.", "#....#"),
                "sonic": icons["echo"], "piercing": icons["reach"], "corrosive": icons["breathing"],
                "gravitational": ("..##..", "..##..", "..##..", "######", ".####.", "..##.."),
                "soul": icons["arcane"] if "arcane" in icons else ("..##..", ".####.", "######", "##..##", ".####.", "..##.."),
            }
            if name.startswith("damage_type_"):
                glyph = damage_glyphs.get(name[len("damage_type_"):], icons["damage"])
            else:
                kind = name.rsplit("_", 1)[0]
                glyph = icons.get(kind, ("......", ".####.", ".#..#.", ".#..#.", ".####.", "......"))
        for y, row in enumerate(glyph, 5):
            for x, point in enumerate(row, 5):
                pixels[x, y] = light if point == "#" else dark
    rows = bytearray()
    for y in range(16):
        rows.append(0)
        for x in range(16):
            color = pixels.get((x, y))
            rows.extend(((color >> 16) & 255, (color >> 8) & 255, color & 255, 255) if color is not None else (0, 0, 0, 0))
    png(resources / f"assets/soultech/textures/item/rig/icons/{name}.png", 16, 16, rows, True)


def generate_visuals(resources, variants, modern):
    for tier, palette in zip(MATERIALS, PALETTES):
        for finish, color in zip(("plate", "dark", "trim", "lamp"), palette):
            sprite(resources, f"{tier}/{finish}", color, finish == "lamp")
    sprite(resources, "neutral", 0xE4E4E4)
    sprite(resources, "key/plate", 0x92724E)
    sprite(resources, "key/trim", 0xC2965E)
    sprite(resources, "key/dark", 0x463529)
    tinted_models = set()

    def model(name, tier, elements, kind=None):
        textures = {finish: f"soultech:item/rig/{tier}/{finish}" for finish in ("plate", "dark", "trim", "lamp")}
        textures["neutral"] = "soultech:item/rig/neutral"
        data = {"textures": {"particle": textures["plate"], **textures}, "elements": elements}
        if kind is not None:
            data["display"] = display(kind)
        write(resources, f"assets/soultech/models/item/rig/{name}.json", data)
        location = f"soultech:item/rig/{name}"
        if any("tintindex" in part["faces"]["north"] for part in elements):
            tinted_models.add(location)
        return location

    def definition(name, fallback, choices=()):
        if modern:
            def ref(value):
                result = {"type": "minecraft:model", "model": value}
                if value in tinted_models:
                    result["tints"] = [{"type": "soultech:component", "slot": i} for i in range(len(TINTS))]
                return result
            value = ref(fallback)
            if choices:
                value = {"type": "minecraft:range_dispatch", "property": "soultech:motion", "fallback": value,
                         "entries": [{"threshold": index, "model": ref(m)} for index, m in choices]}
            write(resources, f"assets/soultech/items/{name}.json", {"model": value})
        else:
            value = {"parent": fallback}
            if choices:
                value["overrides"] = [{"predicate": {"soultech:appearance": index}, "model": m} for index, m in choices]
            write(resources, f"assets/soultech/models/item/{name}.json", value)

    entries = []
    for index, variant in enumerate(variants):
        material, kind = variant.split("_", 1)
        meshes = {"drill": drill, "hammer": hammer, "claws": claws}
        count = POSES if kind == "drill" else 4 if kind in meshes else 1
        bare = None
        base = [meshes[kind](phase) if kind in meshes else armor(kind) for phase in range(count)]
        for mode in range(6):
            motor_shape, chamber = divmod(mode, 2)
            if kind == "drill":
                addon = modules(motor_shape, chamber, 8, 10.55, 9.9)
            elif kind == "hammer":
                addon = modules(motor_shape, chamber, 8, 26.25, 6.2)
            elif kind == "helmet":
                addon = helmet_chamber() if chamber else []
            elif kind == "chestplate":
                addon = rear_module(motor_shape) + (indicator(0, True) if chamber else [])
            elif kind in ("leggings", "boots"):
                addon = indicator(0, chamber)
            else:
                addon = indicator(motor_shape, chamber)
            for phase, geometry in enumerate(base):
                suffix = str(phase) if mode == 0 else f"{mode}_{phase}"
                name = model(f"{variant}/{suffix}", material, geometry + addon, kind)
                if mode == phase == 0:
                    bare = name
                entries.append((1 + index * GEAR_STRIDE + mode * POSES + phase, name))
        definition(variant + "_frame", bare)
        definition(variant, bare)

    for i, tier in enumerate(MATERIALS):
        for j, geometry in enumerate(attachments()):
            entries.append((WORN + i * 8 + j, model(f"worn/{tier}/{j}", tier, geometry)))
    for i, tier in enumerate(("wooden", "stone")):
        entries.append((CRANK + i * 2, model(f"pack/{tier}", tier, crank(False))))
        entries.append((CRANK + i * 2 + 1, model(f"pack/{tier}_handle", "key" if i == 0 else tier, crank(True))))
    for i, tier in enumerate(MATERIALS[2:], 3):
        entries.append((CRANK + 8 + i, model(f"pack/{tier}_motor", tier, motor(0))))
    entries.append((HELMET_CHAMBER, model("worn/helmet_chamber", "iron", helmet_chamber())))
    definition("assembled_equipment", entries[0][1], entries)

    motors = ("wooden_crank", "stone_crank", "iron_motor", "golden_motor", "diamond_motor", "netherite_motor", "soul_motor")
    for tier, name in zip(MATERIALS, motors):
        kind = "crank" if name.endswith("_crank") else "motor"
        phases = [model(f"{name}/{i}", "key" if name == "wooden_crank" else tier, component(kind, i), kind)
                  for i in range(1 if kind == "crank" else 4)]
        definition(name, phases[0], list(enumerate(phases))[1:])
    for tier in ("stone", "iron", "diamond", "netherite", "soul"):
        name = tier + "_chamber"
        definition(name, model(name, tier, component("chamber", 0), "chamber"))
    parts = {"rope": "wooden", "diamond_gear": "diamond", "memory_accessor": "golden", "upgrade_base": "iron",
             "dropless_protection": "stone", "speed_stone": "stone", "speed_iron": "iron", "speed_gold": "golden", "speed_netherite": "netherite",
             "speed_soul": "soul", "fortune_soul": "soul", "multiply_iron": "iron"}
    from upgrades import definitions, material_tier
    parts.update({entry[0]: material_tier(entry[-1]) for entry in definitions()})
    parts.update({"addon_upgrade": "soul", "addon_part": "netherite"})
    for name, tier in parts.items():
        flat_icon(resources, name, PALETTES[MATERIALS.index(tier)])
        write(resources, f"assets/soultech/models/item/rig/icons/{name}.json",
              {"parent": "minecraft:item/generated", "textures": {"layer0": f"soultech:item/rig/icons/{name}"}})
        definition(name, f"soultech:item/rig/icons/{name}")
