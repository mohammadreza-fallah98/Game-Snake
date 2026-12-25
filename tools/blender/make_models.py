"""Builds every 3D model of the game and exports it to the app's compact mesh format.

Usage:
  blender -b --factory-startup -P tools/blender/make_models.py -- <assets_dir> <blend_file> <preview_png>

Blender space: +Y forward, +Z up. Exported (OpenGL) space: -Z forward, +Y up. One unit is one grid cell.
Vertex alpha is not opacity: it is how strongly the in-game tint colors that vertex (1 = fully, 0 = never).
"""

import math
import os
import random
import struct
import sys

import bmesh
import bpy
from mathutils import Vector

args = sys.argv[sys.argv.index("--") + 1:]
ASSETS_DIR, BLEND_PATH, PREVIEW_PATH = (os.path.abspath(a) for a in args)

random.seed(7)


# ---------------------------------------------------------------- geometry

class Part:
    def __init__(self, verts, faces, color, smooth=True, fix_normals=True):
        self.verts = [Vector(v) for v in verts]
        self.faces = faces
        self.colors = [color(v) if callable(color) else color for v in self.verts]
        self.smooth = smooth
        self.fix_normals = fix_normals


def rgba(r, g, b, tint=0.0):
    return (r, g, b, tint)


def ellipsoid(center, radii, color, segments=20, rings=12, deform=None, smooth=True):
    """Closed UV sphere; deform(unit_direction, point) may move each point."""
    cx, cy, cz = center
    rx, ry, rz = radii

    def point(lat, lon):
        d = Vector((math.cos(lat) * math.cos(lon), math.cos(lat) * math.sin(lon), math.sin(lat)))
        p = Vector((cx + d.x * rx, cy + d.y * ry, cz + d.z * rz))
        return deform(d, p) if deform else p

    verts = [point(-math.pi / 2, 0)]
    for i in range(1, rings):
        lat = -math.pi / 2 + math.pi * i / rings
        verts += [point(lat, 2 * math.pi * j / segments) for j in range(segments)]
    verts.append(point(math.pi / 2, 0))
    top = len(verts) - 1

    faces = []
    for j in range(segments):
        k = (j + 1) % segments
        faces.append((0, 1 + k, 1 + j))
        base = 1 + (rings - 2) * segments
        faces.append((top, base + j, base + k))
    for i in range(rings - 2):
        a = 1 + i * segments
        b = a + segments
        for j in range(segments):
            k = (j + 1) % segments
            faces.append((a + j, a + k, b + k, b + j))
    return Part(verts, faces, color, smooth)


def tube(points, radii, color, segments=10, smooth=True):
    """Closed tube following a polyline, with a radius per point."""
    points = [Vector(p) for p in points]
    verts, faces = [], []
    normal = None
    for i, p in enumerate(points):
        tangent = (points[min(i + 1, len(points) - 1)] - points[max(i - 1, 0)]).normalized()
        if normal is None:
            helper = Vector((0, 0, 1)) if abs(tangent.z) < 0.9 else Vector((1, 0, 0))
            normal = tangent.cross(helper).normalized()
        else:
            normal = (normal - tangent * normal.dot(tangent)).normalized()
        binormal = tangent.cross(normal)
        for j in range(segments):
            a = 2 * math.pi * j / segments
            verts.append(p + (normal * math.cos(a) + binormal * math.sin(a)) * radii[i])
    for i in range(len(points) - 1):
        a, b = i * segments, (i + 1) * segments
        for j in range(segments):
            k = (j + 1) % segments
            faces.append((a + j, a + k, b + k, b + j))
    start = len(verts)
    verts.append(points[0])
    verts.append(points[-1])
    last = (len(points) - 1) * segments
    for j in range(segments):
        k = (j + 1) % segments
        faces.append((start, k, j))
        faces.append((start + 1, last + j, last + k))
    return Part(verts, faces, color, smooth)


def blade(base, tip, side, color, bulge=0.0):
    """Thin double-sided leaf or petal from base to tip; side is its half-width vector."""
    base, tip, side = Vector(base), Vector(tip), Vector(side)
    mid = base.lerp(tip, 0.45)
    lift = Vector((0, 0, bulge))
    outline = [base, mid + side, tip, mid - side]
    verts = outline + [mid + lift] + outline + [mid + lift]
    faces = []
    for i in range(4):
        j = (i + 1) % 4
        faces.append((i, j, 4))
        faces.append((5 + j, 5 + i, 9))
    return Part(verts, faces, color, smooth=False, fix_normals=False)


def tilt(parts, degrees):
    """Leans a standing model back around X so it also reads from the top view, then rests it on the ground."""
    angle = math.radians(degrees)
    verts = [v for part in parts for v in part.verts]
    middle = sum(v.z for v in verts) / len(verts)
    for v in verts:
        y, z = v.y, v.z - middle
        v.y = y * math.cos(angle) - z * math.sin(angle)
        v.z = y * math.sin(angle) + z * math.cos(angle) + middle
    lowest = min(v.z for v in verts)
    for v in verts:
        v.z += 0.08 - lowest
    return parts


def prism(outline, y_front, y_back, color):
    """Extrudes a convex outline given as (x, z) pairs along Y. Flat shaded."""
    n = len(outline)
    verts = [(x, y_front, z) for x, z in outline] + [(x, y_back, z) for x, z in outline]
    faces = [tuple(range(n)), tuple(range(2 * n - 1, n - 1, -1))]
    for i in range(n):
        j = (i + 1) % n
        faces.append((i, i + n, j + n, j))
    return Part(verts, faces, color, smooth=False)


# ---------------------------------------------------------------- snake

SKIN = rgba(0.96, 0.96, 0.96, 1.0)
BELLY = rgba(1.0, 0.92, 0.62, 0.2)
GOLD = rgba(1.0, 0.80, 0.18)
BLACK = rgba(0.04, 0.03, 0.06)
WHITE = rgba(1.0, 1.0, 1.0)


def skin_color(center_z, half_width, scales=True):
    def color(v):
        if v.z < center_z - 0.09:
            return BELLY
        shade = 1.0
        if v.z > center_z + 0.12 and abs(v.x) < half_width * 0.3:
            shade = 0.62
        if scales and (int(math.floor(v.x * 11)) + int(math.floor(v.y * 9)) + int(math.floor(v.z * 11))) % 2 == 0:
            shade *= 0.88
        return rgba(SKIN[0] * shade, SKIN[1] * shade, SKIN[2] * shade, 1.0)
    return color


def head_shape(d, p):
    cy, cz = 0.02, 0.33
    t = max(0.0, (p.y - cy) / 0.54)
    p.x *= 1.0 - 0.34 * t * t
    p.z = cz + (p.z - cz) * (1.0 - 0.34 * t * t)
    if p.z < cz:
        p.z = cz + (p.z - cz) * 0.78
    return p


def head_surface(azimuth, elevation, inflate=1.0):
    """Point on the skull: azimuth 0 is straight ahead, positive turns to +X."""
    d = Vector((math.cos(elevation) * math.sin(azimuth), math.cos(elevation) * math.cos(azimuth), math.sin(elevation)))
    p = Vector((d.x * 0.42 * inflate, 0.02 + d.y * 0.54 * inflate, 0.33 + d.z * 0.31 * inflate))
    return head_shape(d, p)


def snake_head():
    parts = [ellipsoid((0, 0.02, 0.33), (0.42, 0.54, 0.31), skin_color(0.33, 0.42), 32, 22, head_shape)]

    mouth = [head_surface(math.radians(a), math.radians(-17), 1.015) for a in range(-105, 106, 15)]
    parts.append(tube(mouth, [0.017] * len(mouth), rgba(0.25, 0.04, 0.08), 6))

    for s in (-1, 1):
        eye = Vector((s * 0.235, 0.17, 0.535))
        parts.append(ellipsoid(eye, (0.135, 0.135, 0.135), WHITE, 18, 12))
        look = Vector((s * 0.30, 0.82, 0.48)).normalized()
        # eyelid: skin over the back of the eyeball, so the eyes read well from behind
        parts.append(ellipsoid(eye - look * 0.035, (0.141, 0.141, 0.141), skin_color(0.0, 0.0, False), 18, 12))
        parts.append(ellipsoid(eye + look * 0.092, (0.072, 0.072, 0.072), BLACK, 14, 10))
        glint = eye + look * 0.158 + Vector((-s * 0.012, 0, 0.032))
        parts.append(ellipsoid(glint, (0.021, 0.021, 0.021), WHITE, 8, 6))

        nostril = head_surface(math.radians(s * 17), math.radians(20), 1.0)
        parts.append(ellipsoid(nostril, (0.028, 0.028, 0.022), BLACK, 8, 6))

        horn = [(s * 0.17, -0.20, 0.55), (s * 0.23, -0.30, 0.72), (s * 0.27, -0.45, 0.80)]
        parts.append(tube(horn, [0.072, 0.045, 0.004], GOLD, 10))
    return parts


def snake_tongue():
    red = rgba(1.0, 0.18, 0.35)
    parts = [tube([(0, 0, 0), (0, 0.12, 0.006), (0, 0.23, 0)], [0.028, 0.025, 0.022], red, 8)]
    for s in (-1, 1):
        parts.append(tube([(0, 0.22, 0), (s * 0.045, 0.30, 0), (s * 0.085, 0.37, 0.012)], [0.020, 0.013, 0.003], red, 6))
    return parts


def snake_body(spot=False):
    parts = [ellipsoid((0, 0, 0.30), (0.335, 0.34, 0.285), skin_color(0.30, 0.335), 20, 14)]
    if spot:
        top = 0.590
        verts = [(0, 0.14, top - 0.018), (0.095, 0, top - 0.022), (0, -0.14, top - 0.018), (-0.095, 0, top - 0.022),
                 (0, 0, top + 0.018)]
        faces = [(0, 4, 1), (1, 4, 2), (2, 4, 3), (3, 4, 0), (0, 1, 2, 3)]
        parts.append(Part(verts, faces, GOLD, smooth=False))
    return parts


def snake_tail():
    steps = 12
    points, radii = [], []
    for i in range(steps + 1):
        t = i / steps
        points.append((0, 0.12 - 1.0 * t, 0.30 - 0.20 * t))
        radii.append(0.315 * (1 - t) ** 0.9 + 0.012)
    return [tube(points, radii, skin_color(0.24, 0.3), 18)]


# ---------------------------------------------------------------- food

def apple_parts(skin):
    def dimple(d, p):
        if d.z > 0.8:
            p.z -= (d.z - 0.8) * 0.55
        if d.z < -0.85:
            p.z += (-d.z - 0.85) * 0.5
        return p

    stem = rgba(0.38, 0.22, 0.10)
    leaf = rgba(0.22, 0.80, 0.30)
    return [
        ellipsoid((0, 0, 0.40), (0.37, 0.37, 0.35), skin, 24, 16, dimple),
        tube([(0, 0, 0.64), (0.015, 0, 0.76), (0.06, 0.01, 0.86)], [0.028, 0.025, 0.02], stem, 8),
        blade((0.02, 0, 0.74), (0.30, 0.04, 0.88), (0, 0.11, 0), leaf, 0.035),
    ]


def apple():
    def skin(v):
        warm = max(0.0, min(1.0, (v.x * 0.9 - v.y * 0.6) * 1.8))
        return rgba(0.90, 0.07 + 0.50 * warm, 0.10 + 0.02 * warm)
    return apple_parts(skin)


def golden_apple():
    def skin(v):
        shine = max(0.0, min(1.0, (v.z - 0.2) * 1.6))
        return rgba(1.0, 0.66 + 0.26 * shine, 0.05 + 0.35 * shine)

    parts = apple_parts(skin)
    star = []
    for i in range(10):
        a = math.pi / 2 + i * math.pi / 5
        r = 0.17 if i % 2 == 0 else 0.075
        star.append((r * math.cos(a), 1.10 + r * math.sin(a)))
    for i in range(10):
        parts.append(prism([(0, 1.10), star[i], star[(i + 1) % 10]], 0.035, -0.035, rgba(1.0, 0.98, 0.55)))
    return parts


def cherry():
    red = rgba(0.80, 0.03, 0.18)
    green = rgba(0.30, 0.55, 0.15)
    joint = Vector((0.02, 0, 0.80))
    parts = []
    for x, y in ((-0.21, -0.03), (0.21, 0.05)):
        parts.append(ellipsoid((x, y, 0.25), (0.22, 0.22, 0.21), red, 20, 14))
        parts.append(ellipsoid((x - 0.07, y - 0.15, 0.33), (0.045, 0.045, 0.045), rgba(1.0, 0.75, 0.80), 8, 6))
        parts.append(tube([(x, y, 0.44), (x * 0.65, y * 0.6, 0.66), joint], [0.022, 0.022, 0.022], green, 8))
    parts.append(blade(joint, (0.36, 0.02, 0.92), (0, 0.11, 0), rgba(0.22, 0.80, 0.30), 0.03))
    return parts


def banana():
    steps = 16
    points, radii = [], []
    for i in range(steps + 1):
        a = math.radians(-72 + 144 * i / steps)
        points.append((0.50 * math.sin(a), 0, 0.68 - 0.50 * math.cos(a)))
        radii.append(0.035 + 0.12 * max(0.0, math.cos(a * 1.18)) ** 0.7)

    def color(v):
        a = math.atan2(v.x, 0.68 - v.z)
        if abs(a) > math.radians(65):
            return rgba(0.40, 0.25, 0.08)
        return rgba(1.0, 0.86, 0.12)

    return tilt([tube(points, radii, color, 12)], -48)


def strawberry():
    center = (0, 0, 0.45)
    radii = (0.33, 0.33, 0.36)

    def taper(d, p):
        if d.z < 0:
            k = 1.0 - 0.55 * (-d.z) ** 1.6
            p.x *= k
            p.y *= k
        return p

    parts = [ellipsoid(center, radii, rgba(0.94, 0.06, 0.16), 22, 16, taper)]
    for row, lat in enumerate((-58, -36, -14, 8, 30)):
        count = 5 + min(row, 3) * 2
        for j in range(count):
            lon = 2 * math.pi * (j + 0.5 * (row % 2)) / count
            la = math.radians(lat)
            d = Vector((math.cos(la) * math.cos(lon), math.cos(la) * math.sin(lon), math.sin(la)))
            p = taper(d, Vector((d.x * radii[0], d.y * radii[1], center[2] + d.z * radii[2])))
            parts.append(ellipsoid(p, (0.022, 0.022, 0.028), rgba(1.0, 0.88, 0.35), 6, 4))
    leaf = rgba(0.20, 0.72, 0.24)
    for i in range(6):
        a = 2 * math.pi * i / 6
        out = Vector((math.cos(a), math.sin(a), 0))
        side = Vector((-math.sin(a), math.cos(a), 0)) * 0.085
        parts.append(blade((0, 0, 0.82), out * 0.30 + Vector((0, 0, 0.77)), side, leaf, 0.045))
    parts.append(tube([(0, 0, 0.80), (0.02, 0, 0.95)], [0.035, 0.025], leaf, 8))
    return parts


def watermelon():
    apex = (0.0, 0.92)

    def arc(r, i, n):
        a = math.radians(-44 + 88 * i / n)
        return (apex[0] + r * math.sin(a), apex[1] - r * math.cos(a))

    parts = []
    n = 10
    for i in range(n):
        parts.append(prism([apex, arc(0.66, i, n), arc(0.66, i + 1, n)], -0.10, 0.10, rgba(1.0, 0.18, 0.28)))
        for inner, outer, color in ((0.66, 0.73, rgba(0.90, 0.98, 0.78)), (0.73, 0.83, rgba(0.08, 0.55, 0.16))):
            quad = [arc(inner, i, n), arc(outer, i, n), arc(outer, i + 1, n), arc(inner, i + 1, n)]
            parts.append(prism(quad, -0.11, 0.11, color))
    for x, z in ((-0.17, 0.47), (0.0, 0.40), (0.17, 0.47), (-0.08, 0.60), (0.09, 0.62)):
        for y in (-0.105, 0.105):
            parts.append(ellipsoid((x, y, z), (0.027, 0.014, 0.045), BLACK, 8, 6))
    return tilt(parts, -40)


# ---------------------------------------------------------------- scenery

def crystal():
    parts = []
    for x, y, height, radius, color in (
            (0.0, 0.0, 1.55, 0.22, rgba(0.35, 0.90, 1.0)),
            (0.27, 0.08, 0.95, 0.15, rgba(0.75, 0.45, 1.0)),
            (-0.24, -0.10, 0.75, 0.14, rgba(0.95, 0.45, 0.90))):
        lean = Vector((x * 0.55, y * 0.55, 1)).normalized()
        base = Vector((x, y, -0.05))
        points = [base, base + lean * height * 0.72, base + lean * height]
        parts.append(tube(points, [radius * 0.85, radius, 0.005], color, 6, smooth=False))
    return parts


def mushroom():
    def cap_shape(d, p):
        if p.z < 0.30:
            p.z = 0.30 - (0.30 - p.z) * 0.12
        return p

    parts = [
        tube([(0, 0, 0), (0.01, 0, 0.16), (0, 0, 0.32)], [0.075, 0.055, 0.065], rgba(0.98, 0.93, 0.80), 10),
        ellipsoid((0, 0, 0.30), (0.22, 0.22, 0.18), rgba(0.95, 0.20, 0.45), 18, 12, cap_shape),
    ]
    for lon, lat in ((20, 45), (140, 38), (260, 50), (80, 70), (320, 30), (200, 25)):
        a, b = math.radians(lon), math.radians(lat)
        p = (0.22 * math.cos(b) * math.cos(a), 0.22 * math.cos(b) * math.sin(a), 0.30 + 0.18 * math.sin(b))
        parts.append(ellipsoid(p, (0.032, 0.032, 0.022), WHITE, 8, 6))
    return parts


def grass():
    parts = []
    for i in range(7):
        a = 2 * math.pi * i / 7 + random.uniform(-0.3, 0.3)
        base = Vector((math.cos(a) * 0.07, math.sin(a) * 0.07, 0))
        tip = Vector((math.cos(a) * 0.19, math.sin(a) * 0.19, random.uniform(0.17, 0.30)))
        side = Vector((-math.sin(a), math.cos(a), 0)) * 0.028
        parts.append(blade(base, tip, side, rgba(0.18, 0.62 + random.uniform(-0.08, 0.14), 0.45)))
    return parts


def flower():
    parts = [tube([(0, 0, 0), (0.015, 0, 0.14), (0, 0, 0.24)], [0.015, 0.013, 0.012], rgba(0.20, 0.65, 0.35), 6)]
    for i in range(6):
        a = 2 * math.pi * i / 6
        out = Vector((math.cos(a), math.sin(a), 0))
        side = Vector((-math.sin(a), math.cos(a), 0)) * 0.052
        top = Vector((0, 0, 0.245))
        parts.append(blade(top, top + out * 0.15 + Vector((0, 0, 0.035)), side, rgba(0.96, 0.96, 1.0, 1.0)))
    parts.append(ellipsoid((0, 0, 0.26), (0.045, 0.045, 0.032), GOLD, 10, 6))
    return parts


# ---------------------------------------------------------------- magic bottles (shape and colour tell them apart)

CORK = rgba(0.66, 0.45, 0.24)


def glass(r, g, b):
    """Liquid colour with a lighter band near the top, which reads as glass."""
    def color(v):
        lift = 0.22 if 0.40 < v.z < 0.47 else 0.0
        return rgba(min(1, r + lift), min(1, g + lift), min(1, b + lift))
    return color


def neck(bottom, top, radius, color):
    return [
        tube([(0, 0, bottom), (0, 0, top)], [radius, radius], color, 12),
        tube([(0, 0, top - 0.02), (0, 0, top + 0.035)], [radius * 1.35, radius * 1.35], rgba(0.92, 0.96, 1.0), 12,
             smooth=False),
        tube([(0, 0, top + 0.03), (0, 0, top + 0.14)], [radius * 0.95, radius * 0.82], CORK, 10, smooth=False),
    ]


def shine(x, y, z):
    return ellipsoid((x, y, z), (0.04, 0.04, 0.07), WHITE, 8, 6)


def flat_shape(outline, color, depth=0.06, center=None):
    """An emblem standing in the XZ plane, built as a fan of prisms so it may be concave."""
    if center is None:
        center = (sum(p[0] for p in outline) / len(outline), sum(p[1] for p in outline) / len(outline))
    return [prism([center, outline[i], outline[(i + 1) % len(outline)]], depth / 2, -depth / 2, color)
            for i in range(len(outline))]


def potion_ghost():
    violet = glass(0.55, 0.25, 0.95)
    parts = [ellipsoid((0, 0, 0.34), (0.31, 0.31, 0.29), violet, 22, 16), shine(-0.12, -0.26, 0.42)]
    parts += neck(0.58, 0.72, 0.09, violet)
    white = rgba(0.96, 0.95, 1.0)
    parts.append(ellipsoid((0, 0, 1.12), (0.15, 0.11, 0.17), white, 14, 10))
    for x in (-0.09, 0.0, 0.09):
        parts.append(ellipsoid((x, 0, 0.98), (0.047, 0.05, 0.055), white, 8, 6))
    for s in (-1, 1):
        for y in (-0.105, 0.105):
            parts.append(ellipsoid((s * 0.055, y, 1.15), (0.028, 0.014, 0.038), BLACK, 8, 6))
    return parts


def potion_shield():
    blue = glass(0.12, 0.50, 1.0)
    square = [(-0.25, 0.06), (0.25, 0.06), (0.30, 0.12), (0.30, 0.55), (0.22, 0.63), (-0.22, 0.63), (-0.30, 0.55),
              (-0.30, 0.12)]
    parts = [prism(square, 0.19, -0.19, blue), shine(-0.18, -0.19, 0.45)]
    parts += neck(0.60, 0.74, 0.085, blue)
    crest = [(-0.17, 1.27), (0.17, 1.27), (0.16, 1.10), (0.0, 0.93), (-0.16, 1.10)]
    parts += flat_shape(crest, rgba(0.85, 0.94, 1.0))
    parts += flat_shape([(-0.09, 1.21), (0.09, 1.21), (0.08, 1.11), (0.0, 1.02), (-0.08, 1.11)],
                        rgba(0.15, 0.45, 0.95), 0.085)
    return parts


def potion_slow():
    green = glass(0.15, 0.80, 0.45)
    parts = [tube([(0, 0, 0.05), (0, 0, 0.12), (0, 0, 0.38), (0, 0, 0.46), (0, 0, 0.50)],
                  [0.27, 0.36, 0.36, 0.27, 0.14], green, 18), shine(-0.15, -0.31, 0.34)]
    parts += neck(0.48, 0.58, 0.13, green)
    sand = rgba(1.0, 0.90, 0.55)
    parts.append(tube([(0, 0, 0.90), (0, 0, 1.07)], [0.14, 0.015], sand, 10, smooth=False))
    parts.append(tube([(0, 0, 1.07), (0, 0, 1.24)], [0.015, 0.14], sand, 10, smooth=False))
    for z in (0.88, 1.26):
        parts.append(tube([(0, 0, z - 0.02), (0, 0, z + 0.02)], [0.17, 0.17], rgba(0.55, 0.35, 0.2), 12, smooth=False))
    return parts


def potion_turbo():
    yellow = glass(1.0, 0.78, 0.05)
    parts = [tube([(0, 0, 0.04), (0, 0, 0.09), (0, 0, 0.62), (0, 0, 0.70)], [0.07, 0.17, 0.17, 0.09], yellow, 14),
             shine(-0.07, -0.15, 0.52)]
    parts += neck(0.68, 0.82, 0.075, yellow)
    bolt = [(0.02, 1.45), (-0.17, 1.15), (-0.02, 1.16), (-0.07, 0.95), (0.17, 1.25), (0.02, 1.24), (0.12, 1.45)]
    parts += flat_shape(bolt, rgba(1.0, 0.98, 0.45), 0.08, center=(-0.01, 1.20))
    return parts


def potion_magnet():
    red = glass(0.95, 0.18, 0.20)
    parts = [tube([(0, 0, 0.04), (0, 0, 0.07), (0, 0, 0.18), (0, 0, 0.55)], [0.20, 0.34, 0.33, 0.11], red, 18),
             shine(-0.12, -0.27, 0.22)]
    parts += neck(0.52, 0.70, 0.095, red)
    arc = [(0.15 * math.cos(a), 0, 1.10 + 0.15 * math.sin(a)) for a in [math.radians(d) for d in range(0, 181, 20)]]
    arc = [(0.15, 0, 0.98)] + arc + [(-0.15, 0, 0.98)]
    parts.append(tube(arc, [0.055] * len(arc), rgba(0.95, 0.10, 0.12), 10))
    for x in (-0.15, 0.15):
        parts.append(tube([(x, 0, 0.90), (x, 0, 0.99)], [0.058, 0.058], rgba(0.85, 0.88, 0.95), 10, smooth=False))
    return parts


def heart_outline(cx, cz, size):
    points = []
    for i in range(20):
        t = 2 * math.pi * i / 20
        x = 16 * math.sin(t) ** 3
        z = 13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)
        points.append((cx + x * size / 16, cz + z * size / 16))
    return points


def potion_shrink():
    pink = glass(1.0, 0.40, 0.72)
    parts = flat_shape(heart_outline(0, 0.42, 0.36), pink, 0.30, center=(0, 0.42))
    parts.append(shine(-0.16, -0.15, 0.56))
    parts += neck(0.52, 0.76, 0.08, pink)
    white = rgba(1.0, 0.92, 0.97)
    parts += flat_shape([(-0.17, 1.02), (0.17, 1.02), (0.17, 1.11), (-0.17, 1.11)], white, 0.08)
    return parts


def potion_mystery():
    def rainbow(v):
        hues = ((1.0, 0.35, 0.35), (1.0, 0.75, 0.2), (0.45, 0.9, 0.35), (0.3, 0.75, 1.0), (0.7, 0.4, 1.0))
        r, g, b = hues[int(max(0.0, v.z) * 8) % len(hues)]
        return rgba(r, g, b)

    parts = [ellipsoid((0, 0, 0.28), (0.29, 0.29, 0.24), rainbow, 22, 16),
             ellipsoid((0, 0, 0.56), (0.19, 0.19, 0.17), rainbow, 18, 12), shine(-0.12, -0.24, 0.34)]
    parts += neck(0.68, 0.80, 0.07, rainbow)
    hook = [(-0.11, 0, 1.30), (-0.09, 0, 1.39), (0.02, 0, 1.43), (0.11, 0, 1.37), (0.10, 0, 1.28), (0.0, 0, 1.21),
            (0.0, 0, 1.12)]
    parts.append(tube(hook, [0.042] * len(hook), WHITE, 8))
    parts.append(ellipsoid((0, 0, 1.01), (0.052, 0.052, 0.052), WHITE, 8, 6))
    return parts


def potion_poison():
    murky = glass(0.20, 0.45, 0.08)
    parts = [tube([(0, 0, 0.04), (0, 0, 0.10), (0, 0, 0.48), (0, 0, 0.58)], [0.20, 0.30, 0.30, 0.12], murky, 6,
                  smooth=False)]
    parts += neck(0.55, 0.70, 0.09, murky)
    bone = rgba(0.93, 0.95, 0.86)
    parts.append(ellipsoid((0, 0, 1.14), (0.16, 0.14, 0.15), bone, 14, 10))
    parts.append(prism([(-0.085, 0.93), (0.085, 0.93), (0.085, 1.05), (-0.085, 1.05)], 0.085, -0.085, bone))
    for s in (-1, 1):
        for y in (-0.133, 0.133):
            parts.append(ellipsoid((s * 0.062, y, 1.15), (0.042, 0.018, 0.045), rgba(0.10, 0.22, 0.02), 8, 6))
    return parts


# ---------------------------------------------------------------- hazards

def spikes(center, core, length, radius, color, count):
    """Cones spread evenly over a sphere (Fibonacci), skipping the ones that would sink into the ground."""
    parts = []
    golden_angle = math.pi * (3 - 5 ** 0.5)
    for i in range(count):
        z = 1 - 2 * (i + 0.5) / count
        ring = (1 - z * z) ** 0.5
        d = Vector((math.cos(golden_angle * i) * ring, math.sin(golden_angle * i) * ring, z))
        if center[2] + d.z * (core + length) < 0.0:
            continue
        base = Vector(center) + d * core * 0.85
        parts.append(tube([base, Vector(center) + d * (core + length)], [radius, 0.004], color, 7, smooth=False))
    return parts


def thorn():
    def bush(v):
        return rgba(0.16, 0.34 + 0.12 * ((int(v.x * 20) + int(v.y * 20)) % 2), 0.12)

    parts = [ellipsoid((0, 0, 0.30), (0.27, 0.27, 0.25), bush, 16, 12)]
    parts += spikes((0, 0, 0.30), 0.25, 0.22, 0.055, rgba(0.95, 0.20, 0.18), 30)
    return parts


def bomb():
    parts = [ellipsoid((0, 0, 0.34), (0.32, 0.32, 0.32), rgba(0.09, 0.09, 0.13), 24, 18), shine(-0.14, -0.26, 0.46),
             tube([(0, 0, 0.62), (0, 0, 0.74)], [0.12, 0.12], rgba(0.45, 0.47, 0.55), 12, smooth=False),
             tube([(0, 0, 0.73), (0.05, 0, 0.86), (0.15, 0, 0.92)], [0.028, 0.024, 0.022], rgba(0.75, 0.60, 0.40), 8)]
    star = []
    for i in range(12):
        a = math.pi * i / 6
        r = 0.13 if i % 2 == 0 else 0.05
        star.append((0.18 + r * math.cos(a), 0.95 + r * math.sin(a)))
    parts += flat_shape(star, rgba(1.0, 0.75, 0.10), 0.05, center=(0.18, 0.95))
    return parts


def spike_ball():
    center = (0, 0, 0.45)
    parts = [ellipsoid(center, (0.27, 0.27, 0.27), rgba(0.36, 0.38, 0.50), 18, 14)]
    parts += spikes(center, 0.27, 0.20, 0.07, rgba(0.86, 0.88, 0.96), 22)
    return parts


# ---------------------------------------------------------------- moving prizes (+Y is forward)

def mouse():
    fur = rgba(0.62, 0.60, 0.70)
    pink = rgba(1.0, 0.60, 0.68)

    def snout(d, p):
        if p.y > 0:
            t = min(1.0, p.y / 0.34)
            p.x *= 1 - 0.55 * t * t
            p.z = 0.22 + (p.z - 0.22) * (1 - 0.45 * t * t)
        return p

    parts = [ellipsoid((0, 0, 0.22), (0.22, 0.34, 0.20), fur, 20, 14, snout),
             ellipsoid((0, 0.34, 0.21), (0.04, 0.04, 0.035), pink, 8, 6)]
    for s in (-1, 1):
        parts.append(ellipsoid((s * 0.14, 0.03, 0.43), (0.12, 0.035, 0.12), fur, 12, 10))
        parts.append(ellipsoid((s * 0.14, 0.055, 0.43), (0.075, 0.02, 0.075), pink, 10, 8))
        parts.append(ellipsoid((s * 0.09, 0.22, 0.31), (0.035, 0.035, 0.035), BLACK, 8, 6))
        parts.append(ellipsoid((s * 0.14, 0.14, 0.04), (0.055, 0.08, 0.04), pink, 8, 6))
    tail = [(0, -0.32, 0.18), (0.10, -0.46, 0.12), (0.02, -0.58, 0.10), (-0.10, -0.68, 0.16), (-0.06, -0.77, 0.24)]
    parts.append(tube(tail, [0.040, 0.032, 0.026, 0.020, 0.012], pink, 8))
    return parts


def butterfly():
    body = rgba(0.20, 0.12, 0.30)
    parts = [tube([(0, -0.22, 0.10), (0, 0.0, 0.11), (0, 0.20, 0.10)], [0.02, 0.055, 0.035], body, 8),
             ellipsoid((0, 0.23, 0.11), (0.055, 0.055, 0.055), body, 10, 8)]
    for s in (-1, 1):
        parts.append(tube([(s * 0.02, 0.26, 0.13), (s * 0.12, 0.40, 0.20)], [0.010, 0.010], body, 6))
        parts.append(ellipsoid((s * 0.12, 0.41, 0.205), (0.026, 0.026, 0.026), rgba(1.0, 0.85, 0.3), 8, 6))
        parts.append(blade((s * 0.04, 0.03, 0.12), (s * 0.46, 0.30, 0.16), (s * -0.12, 0.17, 0), rgba(0.20, 0.85, 1.0)))
        parts.append(blade((s * 0.04, -0.04, 0.12), (s * 0.36, -0.32, 0.14), (s * 0.13, 0.12, 0),
                           rgba(0.85, 0.35, 1.0)))
        parts.append(ellipsoid((s * 0.27, 0.17, 0.155), (0.055, 0.055, 0.014), rgba(1.0, 0.92, 0.35), 10, 6))
    return parts


def prize_star():
    outline = []
    for i in range(10):
        a = math.pi / 2 + i * math.pi / 5
        r = 0.46 if i % 2 == 0 else 0.20
        outline.append((r * math.cos(a), 0.50 + r * math.sin(a)))
    parts = flat_shape(outline, rgba(1.0, 0.84, 0.10), 0.17, center=(0, 0.50))
    for s in (-1, 1):
        for y in (-0.095, 0.095):
            parts.append(ellipsoid((s * 0.075, y, 0.55), (0.033, 0.018, 0.055), BLACK, 8, 6))
    return tilt(parts, -40)


# ---------------------------------------------------------------- the rival: a cobra reared up with its hood open

def cobra():
    """Front of the snake, rising from the origin so the game can turn it on the spot toward the player."""
    red = rgba(0.95, 0.07, 0.05)
    black = rgba(0.07, 0.05, 0.09)
    cream = rgba(1.0, 0.85, 0.45)
    lean = math.radians(34)  # the hood leans back so it also reads from above

    def banded(v):
        return red if int(v.z * 9) % 2 == 0 else black

    neck = [(0, -0.22, 0.18), (0, -0.04, 0.25), (0, 0.02, 0.46), (0, 0.01, 0.70), (0, 0.05, 0.95), (0, 0.17, 1.08)]
    parts = [tube(neck, [0.19, 0.18, 0.16, 0.14, 0.13, 0.12], banded, 14)]

    center = Vector((0, 0.0, 0.72))

    def tilted(x, y, z):
        """A point given relative to the hood centre, leaned back around X."""
        return center + Vector((x, y * math.cos(lean) - z * math.sin(lean), y * math.sin(lean) + z * math.cos(lean)))

    def hood_shape(d, p):
        # wide near the top, narrowing into the neck below
        x, y, z = p.x - center.x, p.y - center.y, p.z - center.z
        x *= 1.0 + 0.30 * max(-1.0, min(1.0, z / 0.42))
        return tilted(x, y, z)

    def hood_color(v):
        front = (v - center).dot(Vector((0, math.cos(lean), math.sin(lean)))) > 0
        if abs(v.x) > 0.41:
            return red
        return cream if front and abs(v.x) < 0.25 else black

    parts.append(ellipsoid(center, (0.52, 0.09, 0.45), hood_color, 32, 22, hood_shape))
    for s in (-1, 1):
        # the spectacle marks of a cobra, on both faces
        for y in (-0.10, 0.10):
            parts.append(ellipsoid(tilted(s * 0.24, y, 0.10), (0.095, 0.030, 0.095), cream, 12, 8))
            parts.append(ellipsoid(tilted(s * 0.24, y * 1.25, 0.10), (0.048, 0.022, 0.048), red, 10, 8))

    head = Vector((0, 0.27, 1.10))

    def skull(v):
        return red if v.z > head.z + 0.09 and abs(v.x) < 0.06 else black

    parts.append(ellipsoid(head, (0.20, 0.27, 0.14), skull, 22, 16))
    for s in (-1, 1):
        eye = head + Vector((s * 0.12, 0.12, 0.08))
        parts.append(ellipsoid(eye, (0.065, 0.065, 0.065), rgba(1.0, 0.86, 0.08), 12, 10))
        parts.append(ellipsoid(eye + Vector((s * 0.02, 0.05, 0.015)), (0.016, 0.020, 0.045), BLACK, 8, 8))
        fang = head + Vector((s * 0.08, 0.22, -0.07))
        parts.append(tube([fang, fang + Vector((0, 0.03, -0.13))], [0.028, 0.003], WHITE, 8))
    tongue = rgba(1.0, 0.18, 0.35)
    parts.append(tube([head + Vector((0, 0.26, -0.05)), head + Vector((0, 0.40, -0.07))], [0.020, 0.016], tongue, 6))
    for s in (-1, 1):
        parts.append(tube([head + Vector((0, 0.39, -0.07)), head + Vector((s * 0.055, 0.50, -0.06))],
                          [0.014, 0.003], tongue, 6))
    return parts


# ---------------------------------------------------------------- stage scenery (white parts take the theme tint)

def shade(k=1.0):
    return rgba(k, k, k, 1.0)


def lump(v):
    return shade(0.82 + 0.18 * ((int(v.x * 9) + int(v.y * 9) + int(v.z * 9)) % 2))


def trunk(height, radius, color=rgba(0.42, 0.27, 0.15), lean=0.0):
    return tube([(0, 0, 0), (lean * 0.5, 0, height * 0.55), (lean, 0, height)],
                [radius, radius * 0.8, radius * 0.65], color, 8)


def jagged(amount, seed):
    rng = random.Random(seed)
    jitter = {}

    def deform(d, p):
        key = (round(d.x, 2), round(d.y, 2), round(d.z, 2))
        k = jitter.setdefault(key, 1.0 + rng.uniform(-amount, amount))
        return Vector((p.x * k, p.y * k, max(0.02, p.z * (1.0 + (k - 1.0) * 0.6))))
    return deform


def prop_rock():
    return [ellipsoid((0, 0, 0.26), (0.42, 0.36, 0.30), lump, 9, 7, jagged(0.22, 3), smooth=False),
            ellipsoid((0.30, -0.18, 0.12), (0.18, 0.16, 0.14), lump, 7, 5, jagged(0.2, 4), smooth=False)]


def obstacle_rock():
    return [ellipsoid((0, 0, 0.34), (0.46, 0.44, 0.40), lump, 10, 8, jagged(0.18, 11), smooth=False),
            ellipsoid((0.12, 0.08, 0.68), (0.22, 0.20, 0.18), lump, 8, 6, jagged(0.2, 12), smooth=False),
            ellipsoid((-0.24, -0.20, 0.16), (0.22, 0.20, 0.18), lump, 8, 6, jagged(0.2, 13), smooth=False)]


def obstacle_block():
    def box(half, bottom, top, color):
        square = [(-half, bottom), (half, bottom), (half, top), (-half, top)]
        return prism(square, half, -half, color)

    return [box(0.43, 0.02, 0.72, shade(0.9)), box(0.46, 0.02, 0.12, shade(0.6)), box(0.46, 0.64, 0.76, shade(1.0)),
            box(0.20, 0.76, 0.86, shade(0.7))]


def prop_pine():
    parts = [trunk(0.5, 0.11)]
    for base, radius, top in ((0.35, 0.55, 1.05), (0.75, 0.43, 1.40), (1.12, 0.30, 1.72)):
        parts.append(tube([(0, 0, base), (0, 0, top)], [radius, 0.01], shade(0.85 + base * 0.1), 10, smooth=False))
    return parts


def prop_palm():
    parts = [trunk(1.45, 0.12, lean=0.22)]
    top = Vector((0.22, 0, 1.45))
    for i in range(7):
        a = 2 * math.pi * i / 7
        out = Vector((math.cos(a), math.sin(a), 0))
        side = Vector((-math.sin(a), math.cos(a), 0)) * 0.17
        parts.append(blade(top, top + out * 0.75 + Vector((0, 0, -0.22)), side, shade(0.8 + 0.2 * (i % 2)), 0.18))
    for x, y in ((0.10, 0.08), (-0.08, -0.06)):
        parts.append(ellipsoid(top + Vector((x, y, -0.09)), (0.09, 0.09, 0.09), rgba(0.45, 0.25, 0.10), 8, 6))
    return parts


def prop_cactus():
    parts = [tube([(0, 0, 0), (0, 0, 0.9), (0, 0, 1.25), (0, 0, 1.36)], [0.19, 0.19, 0.17, 0.02], shade(), 9, smooth=False)]
    for s, z in ((-1, 0.55), (1, 0.75)):
        arm = [(0, 0, z), (s * 0.34, 0, z), (s * 0.40, 0, z + 0.40), (s * 0.40, 0, z + 0.50)]
        parts.append(tube(arm, [0.11, 0.12, 0.10, 0.01], shade(0.88), 8, smooth=False))
    parts.append(ellipsoid((0, 0, 1.38), (0.08, 0.08, 0.06), rgba(1.0, 0.35, 0.55), 8, 6))
    return parts


def prop_dead_tree():
    parts = [trunk(1.05, 0.13, shade(0.9), 0.05)]
    for start, end in (((0.02, 0, 0.62), (0.45, 0.05, 1.08)), ((0.03, 0, 0.86), (-0.40, -0.05, 1.30)),
                       ((0.05, 0, 1.02), (0.22, -0.08, 1.55)), ((-0.20, -0.03, 1.08), (-0.45, 0.10, 1.12))):
        parts.append(tube([start, end], [0.055, 0.008], shade(0.8), 6))
    return parts


def prop_blossom():
    parts = [trunk(0.85, 0.12, lean=0.08)]
    for x, y, z, r in ((0.08, 0.0, 1.15, 0.42), (-0.25, 0.12, 1.00, 0.28), (0.38, -0.10, 0.98, 0.26),
                       (0.05, -0.15, 1.46, 0.26)):
        parts.append(ellipsoid((x, y, z), (r, r, r * 0.85), lump, 12, 9, jagged(0.12, int(r * 100))))
    return parts


def prop_lollipop():
    parts = [tube([(0, 0, 0), (0, 0, 0.95)], [0.055, 0.055], rgba(1.0, 0.98, 0.95), 8)]

    def swirl(v):
        a = math.atan2(v.z - 1.30, v.x) + math.hypot(v.x, v.z - 1.30) * 9
        return shade() if int(a * 1.6) % 2 == 0 else rgba(1.0, 0.97, 0.98)

    parts.append(ellipsoid((0, 0, 1.30), (0.42, 0.13, 0.42), swirl, 28, 18))
    return parts


def prop_coral():
    parts = []
    for x, y, height, k in ((0.0, 0.0, 0.95, 1.0), (0.22, 0.10, 0.65, 0.85), (-0.24, -0.05, 0.72, 0.9), (0.05, -0.22, 0.45, 0.75)):
        mid = (x * 1.4, y * 1.4, height * 0.6)
        tip = (x * 1.9 + 0.06, y * 1.9, height)
        parts.append(tube([(x * 0.5, y * 0.5, 0), mid, tip], [0.09, 0.07, 0.055], shade(k), 8))
        parts.append(ellipsoid(tip, (0.085, 0.085, 0.085), shade(1.0), 8, 6))
        parts.append(tube([mid, (mid[0] + 0.16, mid[1] + 0.05, mid[2] + 0.16)], [0.05, 0.035], shade(k), 6))
    return parts


def prop_pillar():
    parts = [tube([(0, 0, 0), (0, 0, 0.14)], [0.34, 0.34], shade(0.7), 8, smooth=False),
             tube([(0, 0, 0.14), (0, 0, 1.25)], [0.21, 0.19], shade(0.95), 10, smooth=False),
             tube([(0, 0, 1.25), (0, 0, 1.42)], [0.30, 0.30], shade(1.0), 8, smooth=False),
             ellipsoid((0, 0, 1.58), (0.15, 0.15, 0.17), rgba(1.0, 0.92, 0.55), 10, 8)]
    return parts


def prop_snowman():
    snow = shade(0.97)
    parts = [ellipsoid((0, 0, 0.33), (0.36, 0.36, 0.34), snow, 16, 12),
             ellipsoid((0, 0, 0.80), (0.25, 0.25, 0.24), snow, 14, 10),
             ellipsoid((0, 0, 1.14), (0.18, 0.18, 0.17), snow, 12, 9),
             tube([(0, 0.15, 1.14), (0, 0.36, 1.11)], [0.04, 0.004], rgba(1.0, 0.50, 0.08), 8),
             tube([(0, 0, 1.27), (0, 0, 1.46)], [0.13, 0.12], rgba(0.75, 0.10, 0.15), 10, smooth=False),
             tube([(0, 0, 1.27), (0, 0, 1.30)], [0.20, 0.20], rgba(0.75, 0.10, 0.15), 10, smooth=False)]
    for s in (-1, 1):
        parts.append(ellipsoid((s * 0.07, 0.16, 1.19), (0.028, 0.028, 0.028), BLACK, 8, 6))
        parts.append(tube([(s * 0.22, 0, 0.84), (s * 0.52, 0, 1.02)], [0.028, 0.012], rgba(0.35, 0.22, 0.12), 6))
    return parts


def prop_pumpkin():
    def ribs(d, p):
        k = 1.0 + 0.09 * math.cos(math.atan2(d.y, d.x) * 8)
        return Vector((p.x * k, p.y * k, p.z))

    return [ellipsoid((0, 0, 0.30), (0.38, 0.38, 0.30), shade(), 32, 14, ribs),
            tube([(0, 0, 0.56), (0.04, 0, 0.74)], [0.055, 0.035], rgba(0.25, 0.50, 0.15), 8)]


# ---------------------------------------------------------------- the honey badger (+Y is forward)

def honey_badger():
    black = rgba(0.09, 0.08, 0.10)
    white = rgba(0.90, 0.90, 0.87)

    def coat(v):
        return white if v.z > 0.45 - max(0.0, v.y - 0.3) * 0.2 else black

    def head_coat(v):
        return white if v.z > 0.52 else black

    def snout(d, p):
        if p.y > 0.45:
            k = min(1.0, (p.y - 0.45) / 0.3)
            p.x *= 1 - 0.45 * k
            p.z = 0.42 + (p.z - 0.42) * (1 - 0.4 * k)
        return p

    parts = [ellipsoid((0, -0.08, 0.39), (0.31, 0.50, 0.24), coat, 24, 18),
             ellipsoid((0, 0.46, 0.45), (0.23, 0.28, 0.19), head_coat, 20, 14, snout),
             ellipsoid((0, 0.73, 0.40), (0.055, 0.04, 0.045), rgba(0.30, 0.18, 0.20), 10, 8),
             tube([(0, -0.52, 0.42), (0, -0.70, 0.52), (0, -0.82, 0.66)], [0.12, 0.085, 0.03], black, 10)]
    for s in (-1, 1):
        parts.append(ellipsoid((s * 0.17, 0.36, 0.62), (0.07, 0.05, 0.07), black, 10, 8))
        parts.append(ellipsoid((s * 0.11, 0.63, 0.50), (0.040, 0.036, 0.040), rgba(1.0, 0.35, 0.15), 10, 8))
        for y in (0.22, -0.36):
            parts.append(tube([(s * 0.20, y, 0.34), (s * 0.27, y + 0.02, 0.05)], [0.105, 0.085], black, 10))
            for c in (-0.05, 0.0, 0.05):
                base = Vector((s * 0.27 + c, y + 0.08, 0.04))
                parts.append(tube([base, base + Vector((0, 0.11, -0.02))], [0.022, 0.003], white, 6))
        parts.append(tube([(s * 0.05, 0.66, 0.36), (s * 0.055, 0.70, 0.28)], [0.022, 0.003], WHITE, 6))
    return parts


MODELS = [
    ("snake_head", snake_head()),
    ("snake_tongue", snake_tongue()),
    ("snake_body", snake_body()),
    ("snake_body_spot", snake_body(spot=True)),
    ("snake_tail", snake_tail()),
    ("food_apple", apple()),
    ("food_cherry", cherry()),
    ("food_banana", banana()),
    ("food_strawberry", strawberry()),
    ("food_watermelon", watermelon()),
    ("food_golden_apple", golden_apple()),
    ("crystal", crystal()),
    ("mushroom", mushroom()),
    ("grass", grass()),
    ("flower", flower()),
    ("potion_ghost", potion_ghost()),
    ("potion_shield", potion_shield()),
    ("potion_slow", potion_slow()),
    ("potion_turbo", potion_turbo()),
    ("potion_magnet", potion_magnet()),
    ("potion_shrink", potion_shrink()),
    ("potion_mystery", potion_mystery()),
    ("potion_poison", potion_poison()),
    ("hazard_thorn", thorn()),
    ("hazard_bomb", bomb()),
    ("hazard_spike_ball", spike_ball()),
    ("prize_mouse", mouse()),
    ("prize_butterfly", butterfly()),
    ("prize_star", prize_star()),
    ("cobra", cobra()),
    ("prop_rock", prop_rock()),
    ("prop_pine", prop_pine()),
    ("prop_palm", prop_palm()),
    ("prop_cactus", prop_cactus()),
    ("prop_dead_tree", prop_dead_tree()),
    ("prop_blossom", prop_blossom()),
    ("prop_lollipop", prop_lollipop()),
    ("prop_coral", prop_coral()),
    ("prop_pillar", prop_pillar()),
    ("prop_snowman", prop_snowman()),
    ("prop_pumpkin", prop_pumpkin()),
    ("obstacle_rock", obstacle_rock()),
    ("obstacle_block", obstacle_block()),
    ("honey_badger", honey_badger()),
]


# ---------------------------------------------------------------- Blender objects and export

def linear(c):
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def make_material():
    material = bpy.data.materials.new("vertex_color")
    material.use_nodes = True
    nodes = material.node_tree.nodes
    attribute = nodes.new("ShaderNodeAttribute")
    attribute.attribute_name = "Col"
    bsdf = nodes.get("Principled BSDF")
    bsdf.inputs["Roughness"].default_value = 0.42
    material.node_tree.links.new(attribute.outputs["Color"], bsdf.inputs["Base Color"])
    return material


def make_object(name, part, collection, material, preview_tint):
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(part.verts, [], part.faces)
    mesh.update()
    if part.fix_normals:
        bm = bmesh.new()
        bm.from_mesh(mesh)
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        bm.to_mesh(mesh)
        bm.free()
    for polygon in mesh.polygons:
        polygon.use_smooth = part.smooth
    layer = mesh.color_attributes.new("Col", "FLOAT_COLOR", "POINT")
    for i, (r, g, b, tint) in enumerate(part.colors):
        shown = [c * (1 - tint) + c * t * tint for c, t in zip((r, g, b), preview_tint)]
        layer.data[i].color = [linear(c) for c in shown] + [1.0]
    mesh.materials.append(material)
    obj = bpy.data.objects.new(name, mesh)
    collection.objects.link(obj)
    return obj


def export_mesh(path, parts, objects):
    vertices, indices, lookup = [], [], {}
    for part, obj in zip(parts, objects):
        mesh = obj.data
        mesh.calc_loop_triangles()
        normals = mesh.corner_normals
        for triangle in mesh.loop_triangles:
            for loop_index in triangle.loops:
                vertex_index = mesh.loops[loop_index].vertex_index
                p = mesh.vertices[vertex_index].co
                n = normals[loop_index].vector
                color = tuple(max(0, min(255, round(c * 255))) for c in part.colors[vertex_index])
                key = (round(p.x, 5), round(p.z, 5), round(-p.y, 5),
                       round(n.x, 3), round(n.z, 3), round(-n.y, 3)) + color
                if key not in lookup:
                    lookup[key] = len(vertices)
                    vertices.append(key)
                indices.append(lookup[key])
    if len(vertices) > 65535:
        raise ValueError(f"{path}: {len(vertices)} vertices do not fit 16-bit indices")
    with open(path, "wb") as out:
        out.write(struct.pack("<4sHHII", b"SMSH", 1, 0, len(vertices), len(indices)))
        for v in vertices:
            out.write(struct.pack("<6f4B", *v))
        out.write(struct.pack(f"<{len(indices)}H", *indices))
    return len(vertices), len(indices) // 3


def render_preview(collections):
    scene = bpy.context.scene
    columns = 7
    for index, collection in enumerate(collections):
        rows = (len(collections) + columns - 1) // columns
        x = (index % columns - (columns - 1) / 2) * 1.55
        z = ((rows - 1) / 2 - index // columns) * 1.75
        for obj in collection.objects:
            obj.location = (x, 0, z - 0.4)
            obj.rotation_euler = (0, 0, math.radians(148))
    camera = bpy.data.cameras.new("preview_camera")
    camera.type = "ORTHO"
    camera.ortho_scale = 14.0
    cam = bpy.data.objects.new("preview_camera", camera)
    scene.collection.objects.link(cam)
    cam.location = (0, -10, 4.2)
    cam.rotation_euler = (math.radians(68), 0, 0)
    scene.camera = cam
    for name, energy, rotation in (("key", 3.0, (48, 12, 28)), ("fill", 1.2, (62, 0, -55))):
        light = bpy.data.lights.new(name, "SUN")
        light.energy = energy
        obj = bpy.data.objects.new(name, light)
        obj.rotation_euler = tuple(math.radians(a) for a in rotation)
        scene.collection.objects.link(obj)
    world = bpy.data.worlds.new("preview_world")
    world.use_nodes = True
    background = world.node_tree.nodes.get("Background")
    background.inputs["Color"].default_value = (0.06, 0.04, 0.12, 1)
    background.inputs["Strength"].default_value = 1.0
    scene.world = world
    scene.view_settings.view_transform = "Standard"
    scene.render.engine = "CYCLES"
    scene.cycles.samples = 24
    scene.render.resolution_x = 1500
    scene.render.resolution_y = 1400
    scene.render.filepath = PREVIEW_PATH
    bpy.ops.render.render(write_still=True)


def main():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    os.makedirs(ASSETS_DIR, exist_ok=True)
    os.makedirs(os.path.dirname(BLEND_PATH), exist_ok=True)
    material = make_material()
    collections = []
    for name, parts in MODELS:
        collection = bpy.data.collections.new(name)
        bpy.context.scene.collection.children.link(collection)
        collections.append(collection)
        tint = (0.20, 0.85, 0.55) if name.startswith("snake") else (1.0, 0.55, 0.80)
        objects = [make_object(f"{name}_{i}", part, collection, material, tint) for i, part in enumerate(parts)]
        vertex_count, triangle_count = export_mesh(os.path.join(ASSETS_DIR, f"{name}.mesh"), parts, objects)
        print(f"MESH {name}: {vertex_count} vertices, {triangle_count} triangles")
    render_preview(collections)
    bpy.ops.wm.save_as_mainfile(filepath=BLEND_PATH)


main()
