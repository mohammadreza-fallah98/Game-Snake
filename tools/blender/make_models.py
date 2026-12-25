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
    columns = 5
    for index, collection in enumerate(collections):
        x = (index % columns - (columns - 1) / 2) * 1.55
        z = (1 - index // columns) * 1.75
        for obj in collection.objects:
            obj.location = (x, 0, z - 0.4)
            obj.rotation_euler = (0, 0, math.radians(148))
    camera = bpy.data.cameras.new("preview_camera")
    camera.type = "ORTHO"
    camera.ortho_scale = 8.2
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
    scene.render.resolution_y = 960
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
