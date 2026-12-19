"""
COMPACT 5-DOOR ELECTRIC HATCHBACK — BLENDER AUTOMATION SCRIPT (create_vehicle.py)
=================================================================================
Builds the production 3.65m x 1.68m x 1.52m compact car from real procedural mesh
geometry using Blender Python API (bpy), sets up PBR materials for all 4 color
variants, organizes the VEHICLE_ROOT hierarchy, saves compact_car.blend, and
exports compact_car.glb plus all 4 variant GLBs.

Coordinate System:
  - X: Vehicle width (Right = +X, Left = -X)
  - Y: Vehicle length (Front = +Y, Rear = -Y)
  - Z: Vehicle height (Up = +Z, Ground = 0.0)
  - Scale: 1 Blender Unit = 1 Meter

Usage:
  blender --background --python output/create_vehicle.py -- --output ./output
"""

import math
import os
import sys
import bpy
import bmesh
from mathutils import Vector, Matrix


# ---------------------------------------------------------------------------
# DIMENSIONS (Exact Spec: 3.65m x 1.68m x 1.52m)
# ---------------------------------------------------------------------------

LENGTH = 3.65
HALF_L = 1.825
WIDTH = 1.68
HALF_W = 0.84
HEIGHT = 1.52
CLEARANCE = 0.175
WHEEL_R = 0.32
WHEEL_W = 0.21
RIM_R = 0.215
ARCH_R = 0.378
FRONT_AXLE_Y = 1.22
REAR_AXLE_Y = -1.24
TRACK_HALF_X = 0.725

PAINT_VARIANTS = {
    "blue":   ("CAR_PAINT_BLUE",   "#1D6FD8", 0.24, 0.25, 0.90),
    "orange": ("CAR_PAINT_ORANGE", "#E67912", 0.22, 0.26, 0.88),
    "red":    ("CAR_PAINT_RED",    "#D61D17", 0.22, 0.24, 0.92),
    "silver": ("CAR_PAINT_SILVER", "#A9AEB5", 0.48, 0.25, 0.85),
}

DEFAULT_HEX = "#1D6FD8"

INSPECTION_CAMERAS = [
    ("CAM_FRONT_RIGHT", (4.400, 4.650, 2.150), (0.000, 0.040, 0.560)),
    ("CAM_FRONT", (0.000, 5.900, 0.900), (0.000, 0.000, 0.560)),
    ("CAM_REAR", (0.000, -5.900, 0.950), (0.000, 0.000, 0.580)),
    ("CAM_LEFT", (-6.150, 0.000, 0.900), (0.000, 0.000, 0.560)),
    ("CAM_RIGHT", (6.150, 0.000, 0.900), (0.000, 0.000, 0.560)),
    ("CAM_TOP", (0.000, 0.050, 7.200), (0.000, 0.000, 0.450)),
    ("CAM_FRONT_LEFT", (-4.400, 4.650, 2.150), (0.000, 0.040, 0.560)),
    ("CAM_REAR_LEFT", (-4.350, -4.650, 2.020), (0.000, -0.040, 0.580)),
]


def hex_to_rgba(hex_str: str):
    h = hex_str.lstrip("#")
    return (
        int(h[0:2], 16) / 255.0,
        int(h[2:4], 16) / 255.0,
        int(h[4:6], 16) / 255.0,
        1.0,
    )


def smoothstep(e0: float, e1: float, x: float) -> float:
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3.0 - 2.0 * t)


def clear_scene() -> None:
    bpy.ops.wm.read_factory_settings(use_empty=True)


def set_smooth(obj: bpy.types.Object) -> None:
    if obj.type == "MESH":
        for p in obj.data.polygons:
            p.use_smooth = True


def add_subsurf(obj: bpy.types.Object, levels=1, render_levels=2) -> None:
    sub = obj.modifiers.new(name="Subsurf", type="SUBSURF")
    sub.subdivision_type = "CATMULL_CLARK"
    sub.levels = levels
    sub.render_levels = render_levels


def create_empty(name: str, parent=None) -> bpy.types.Object:
    e = bpy.data.objects.new(name, None)
    bpy.context.scene.collection.objects.link(e)
    if parent is not None:
        e.parent = parent
    return e


def parent_obj(obj: bpy.types.Object, parent: bpy.types.Object) -> None:
    obj.parent = parent


# ---------------------------------------------------------------------------
# PROFILE MATH
# ---------------------------------------------------------------------------

def eval_beltline_z(y: float) -> float:
    yc = max(-HALF_L, min(HALF_L, y))
    if yc >= 0.78:
        u = (yc - 0.78) / (HALF_L - 0.78)
        return 0.895 - 0.08 * u - 0.14 * (u ** 2.25)
    if yc >= -1.32:
        u = (0.78 - yc) / 2.10
        return 0.895 + 0.05 * (u ** 0.9)
    u = (-1.32 - yc) / (HALF_L - 1.32)
    return 0.945 - 0.075 * (u ** 2.1)


def eval_plan_width(y: float) -> float:
    ay = abs(y)
    if ay <= 1.28:
        return 1.0
    u = min(1.0, (ay - 1.28) / (HALF_L - 1.28))
    return max(0.56, 1.0 - (0.34 if y >= 0 else 0.28) * (u ** (2.15 if y >= 0 else 2.35)))


def eval_sill_z(y: float) -> float:
    if y > 1.44:
        u = min(1.0, (y - 1.44) / (HALF_L - 1.44))
        return CLEARANCE + 0.055 * (u ** 1.8)
    if y < -1.42:
        u = min(1.0, (-1.42 - y) / (HALF_L - 1.42))
        return CLEARANCE + 0.075 * (u ** 1.75)
    return CLEARANCE


def eval_wheel_arch_z(y: float):
    for axle_y in (FRONT_AXLE_Y, REAR_AXLE_Y):
        dy = abs(y - axle_y)
        if dy < ARCH_R:
            return WHEEL_R + math.sqrt(max(0.0, ARCH_R * ARCH_R - dy * dy))
    return None


def eval_side_x(z: float, y: float) -> float:
    base_half = 0.822 * eval_plan_width(y)
    belt_z = eval_beltline_z(y)
    sill_z = eval_sill_z(y)
    t = max(0.0, min(1.0, (z - sill_z) / max(0.05, belt_z - sill_z)))
    lower_tuck = -0.044 * (max(0.0, 1.0 - t * 2.6) ** 2.0)
    mid_belly = 0.020 * math.sin(t * math.pi)
    top_tuck = -0.036 * (max(0.0, (t - 0.62) / 0.38) ** 1.85)
    flare = 0.0
    for axle_y in (FRONT_AXLE_Y, REAR_AXLE_Y):
        d = math.hypot(y - axle_y, z - WHEEL_R)
        if d < ARCH_R + 0.13:
            flare = max(flare, 0.022 * (1.0 - smoothstep(ARCH_R - 0.02, ARCH_R + 0.13, d)))
    return base_half + lower_tuck + mid_belly + top_tuck + flare


def eval_roof_z(y: float) -> float:
    u = max(-1.0, min(1.0, (y - (-0.44)) / 0.94))
    return HEIGHT - 0.068 * (abs(u) ** 2.15) - (0.02 * u if y > 0 else 0.0)


def get_hull_cap_y(direction: int, x: float, z: float) -> float:
    n = min(1.0, abs(x) / 0.78)
    if direction > 0:
        vr = -0.044 * (((0.31 - z) / 0.14) ** 1.8) if z < 0.31 else (-0.068 * (((z - 0.60) / 0.16) ** 1.7) if z > 0.60 else 0.0)
        return (HALF_L - 0.255 * (n ** 2.3)) + vr
    vr = 0.040 * (((0.32 - z) / 0.14) ** 1.8) if z < 0.32 else (0.058 * (((z - 0.80) / 0.16) ** 1.6) if z > 0.80 else 0.0)
    return (-1.805 + 0.22 * (n ** 2.4)) + vr


# ---------------------------------------------------------------------------
# PBR MATERIALS
# ---------------------------------------------------------------------------

def make_mat(name, color, metallic=0.0, roughness=0.5, coat=0.0, coat_r=0.14, emission=None, emission_str=0.0, alpha=1.0):
    m = bpy.data.materials.new(name=name)
    m.use_nodes = True
    bsdf = m.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = color
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = roughness
    if coat > 0.0:
        if "Coat Weight" in bsdf.inputs:
            bsdf.inputs["Coat Weight"].default_value = coat
            bsdf.inputs["Coat Roughness"].default_value = coat_r
        elif "Clearcoat" in bsdf.inputs:
            bsdf.inputs["Clearcoat"].default_value = coat
            bsdf.inputs["Clearcoat Roughness"].default_value = coat_r
    if "Alpha" in bsdf.inputs:
        bsdf.inputs["Alpha"].default_value = alpha
    if emission is not None and emission_str > 0.0:
        if "Emission Color" in bsdf.inputs:
            bsdf.inputs["Emission Color"].default_value = emission
        elif "Emission" in bsdf.inputs:
            bsdf.inputs["Emission"].default_value = emission
        if "Emission Strength" in bsdf.inputs:
            bsdf.inputs["Emission Strength"].default_value = emission_str
    if alpha < 1.0 and hasattr(m, "blend_method"):
        m.blend_method = "BLEND"
    return m


def create_materials():
    paints = {}
    for key, (name, hx, met, rough, coat) in PAINT_VARIANTS.items():
        paints[key] = make_mat(name, hex_to_rgba(hx), metallic=met, roughness=rough, coat=coat)
    return {
        "paints": paints,
        "glass": make_mat("GLASS_TINTED", (0.06, 0.08, 0.11, 1.0), metallic=0.08, roughness=0.06, coat=1.0, coat_r=0.04, alpha=0.80),
        "tire": make_mat("TIRE_RUBBER", (0.05, 0.055, 0.065, 1.0), metallic=0.02, roughness=0.85),
        "wheel": make_mat("WHEEL_SILVER", (0.76, 0.80, 0.85, 1.0), metallic=0.26, roughness=0.38),
        "trim": make_mat("TRIM_BLACK", (0.07, 0.08, 0.095, 1.0), metallic=0.06, roughness=0.76),
        "mirror": make_mat("MIRROR_BLACK", (0.08, 0.09, 0.11, 1.0), metallic=0.14, roughness=0.56),
        "led_front": make_mat("LED_FRONT", (0.97, 0.99, 1.0, 1.0), roughness=0.16, emission=(0.94, 0.97, 1.0, 1.0), emission_str=5.5),
        "taillight": make_mat("TAILLIGHT_RED", (0.85, 0.08, 0.08, 1.0), roughness=0.18, emission=(0.95, 0.10, 0.08, 1.0), emission_str=4.5),
        "interior": make_mat("INTERIOR_DARK", (0.05, 0.06, 0.075, 1.0), metallic=0.02, roughness=0.88),
    }


# ---------------------------------------------------------------------------
# GEOMETRY HELPERS
# ---------------------------------------------------------------------------

def build_loft(name, rings, closed_ring=True, cap_ends=False):
    mesh = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bm_rings = [[bm.verts.new(p) for p in r] for r in rings]
    n = len(bm_rings[0])
    j_max = n if closed_ring else n - 1
    for i in range(len(bm_rings) - 1):
        for j in range(j_max):
            jn = (j + 1) % n
            bm.faces.new((bm_rings[i][j], bm_rings[i][jn], bm_rings[i + 1][jn], bm_rings[i + 1][j]))
    if cap_ends and closed_ring:
        bm.faces.new(bm_rings[0][::-1])
        bm.faces.new(bm_rings[-1])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    set_smooth(obj)
    return obj


def build_curve_strip(name, points, radius, mat, parent):
    cd = bpy.data.curves.new(name=f"{name}_C", type="CURVE")
    cd.dimensions = "3D"
    cd.bevel_depth = radius
    cd.bevel_resolution = 4
    sp = cd.splines.new("POLY")
    sp.points.add(len(points) - 1)
    for i, p in enumerate(points):
        sp.points[i].co = (p[0], p[1], p[2], 1.0)
    tmp = bpy.data.objects.new(name, cd)
    bpy.context.scene.collection.objects.link(tmp)
    bpy.ops.object.select_all(action="DESELECT")
    tmp.select_set(True)
    bpy.context.view_layer.objects.active = tmp
    bpy.ops.object.convert(target="MESH")
    obj = bpy.context.active_object
    obj.data.materials.append(mat)
    set_smooth(obj)
    parent_obj(obj, parent)
    return obj


def revolve_x_profile(name, profile_rx, steps=32):
    bm = bmesh.new()
    verts = [bm.verts.new(Vector((x, r, 0.0))) for (r, x) in profile_rx]
    for i in range(len(verts) - 1):
        bm.edges.new((verts[i], verts[i + 1]))
    bmesh.ops.spin(bm, geom=bm.verts[:] + bm.edges[:], angle=2.0 * math.pi, steps=steps, axis=(1.0, 0.0, 0.0), cent=(0.0, 0.0, 0.0))
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-4)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new(name)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    set_smooth(obj)
    return obj


# ---------------------------------------------------------------------------
# BUILDERS FOR VEHICLE_ROOT HIERARCHY
# ---------------------------------------------------------------------------

def build_body(body_root, mats):
    painted_objs = []
    # 1. Main_Body lofted shell
    ys = []
    for a, b, n in ((-HALF_L, REAR_AXLE_Y - ARCH_R, 8), (REAR_AXLE_Y - ARCH_R, REAR_AXLE_Y + ARCH_R, 16), (REAR_AXLE_Y + ARCH_R, FRONT_AXLE_Y - ARCH_R, 10), (FRONT_AXLE_Y - ARCH_R, FRONT_AXLE_Y + ARCH_R, 16), (FRONT_AXLE_Y + ARCH_R, HALF_L, 8)):
        for i in range(n + 1):
            t = 0.5 - 0.5 * math.cos(math.pi * i / n)
            ys.append(a + (b - a) * t)
    ys = sorted(set(round(v, 5) for v in ys))
    rings = []
    n_side, n_top = 10, 7
    for y in ys:
        belt_z, sill_z = eval_beltline_z(y), eval_sill_z(y)
        arch_z = eval_wheel_arch_z(y)
        bot_z = max(sill_z, arch_z) if arch_z is not None else sill_z
        hw = max(0.12, eval_side_x(belt_z, y))
        ring = []
        for i in range(n_top + 1):
            u = i / n_top
            ring.append(Vector((hw * 0.94 * u, y, belt_z + (0.042 if y > 0.72 else 0.022) * math.cos(u * math.pi * 0.5))))
        for i in range(n_side - 1, -1, -1):
            s = i / n_side
            z = bot_z + (belt_z - bot_z) * s
            x = eval_side_x(z, y) - (0.052 * ((s - 0.72) / 0.28) ** 2 if s > 0.72 else 0.0)
            ring.append(Vector((max(0.02, x), y, z)))
        ux = min(0.52, hw * 0.64)
        ring.extend([Vector((ux, y, sill_z)), Vector((0.0, y, sill_z)), Vector((-ux, y, sill_z))])
        for i in range(n_side):
            s = i / n_side
            z = bot_z + (belt_z - bot_z) * s
            x = eval_side_x(z, y) - (0.052 * ((s - 0.72) / 0.28) ** 2 if s > 0.72 else 0.0)
            ring.append(Vector((-max(0.02, x), y, z)))
        for i in range(n_top, 0, -1):
            u = i / n_top
            ring.append(Vector((-hw * 0.94 * u, y, belt_z + (0.042 if y > 0.72 else 0.022) * math.cos(u * math.pi * 0.5))))
        rings.append(ring)

    main_body = build_loft("Main_Body", rings, closed_ring=True, cap_ends=True)
    main_body.data.materials.append(mats["paints"]["blue"])
    add_subsurf(main_body, levels=1, render_levels=2)
    parent_obj(main_body, body_root)
    painted_objs.append(main_body)

    # 2. Separate Hood panel
    hood_rings = []
    for zi in range(9):
        vz = zi / 8.0
        y = 0.80 + (1.68 - 0.80) * vz
        bz = eval_beltline_z(y)
        hw = (0.72 - 0.14 * (vz ** 2.1)) * eval_plan_width(y)
        hood_rings.append([
            Vector(((-1.0 + 2.0 * xi / 10.0) * hw, min(y, get_hull_cap_y(1, (-1.0 + 2.0 * xi / 10.0) * hw, bz) - 0.01), bz + 0.042 * math.cos(abs(-1.0 + 2.0 * xi / 10.0) * math.pi * 0.5) + 0.0025))
            for xi in range(11)
        ])
    hood = build_loft("Hood", hood_rings, closed_ring=False, cap_ends=False)
    hood.data.materials.append(mats["paints"]["blue"])
    parent_obj(hood, body_root)
    painted_objs.append(hood)

    # 3. Welded monocoque Roof & Pillars cage with tight corner support loops
    def lerp_col(a, b, u):
        return tuple(a[i] + (b[i] - a[i]) * u for i in range(4))

    cols_pts, open_flags = [], []
    def push_span(a, b, is_open, sub_u):
        cols_pts.append(a); open_flags.append(is_open)
        for u in sub_u:
            cols_pts.append(lerp_col(a, b, u)); open_flags.append(is_open)

    r_ap_out, r_ap_in = (0.775, 0.76, 0.618, 0.14), (0.692, 0.805, 0.550, 0.195)
    l_ap_in, l_ap_out = (-0.692, 0.805, -0.550, 0.195), (-0.775, 0.76, -0.618, 0.14)
    l_dlo_f, l_dlo_r = (-0.788, 0.64, -0.616, 0.06), (-0.794, -1.06, -0.616, -0.92)
    l_cp_r, l_h_in = (-0.730, -1.56, -0.574, -1.24), (-0.562, -1.66, -0.464, -1.32)
    r_h_in, r_cp_r = (0.562, -1.66, 0.464, -1.32), (0.730, -1.56, 0.574, -1.24)
    r_dlo_r, r_dlo_f = (0.794, -1.06, 0.616, -0.92), (0.788, 0.64, 0.616, 0.06)

    push_span(r_ap_out, r_ap_in, False, [])
    push_span(r_ap_in, l_ap_in, True, (0.09, 0.5, 0.91))
    push_span(l_ap_in, l_ap_out, False, [])
    push_span(l_ap_out, l_dlo_f, False, [])
    push_span(l_dlo_f, l_dlo_r, True, (0.08, 0.5, 0.92))
    push_span(l_dlo_r, l_cp_r, False, (0.5,))
    push_span(l_cp_r, l_h_in, False, [])
    push_span(l_h_in, r_h_in, True, (0.10, 0.5, 0.90))
    push_span(r_h_in, r_cp_r, False, [])
    push_span(r_cp_r, r_dlo_r, False, (0.5,))
    push_span(r_dlo_r, r_dlo_f, True, (0.08, 0.5, 0.92))
    push_span(r_dlo_f, r_ap_out, False, [])

    n_c = len(cols_pts)
    level_t = (0.0, 0.06, 0.14, 0.50, 0.82, 0.89, 1.0)
    open_rows = {1, 2, 3, 4}

    def gpt(ci, t, inset=0.0):
        xb, yb, xt, yt = cols_pts[ci]
        x0, y0 = xb + (xt - xb) * t, yb + (yt - yb) * t
        zb, zt = eval_beltline_z(y0) - 0.028, eval_roof_z(y0)
        sx = 1.0 if x0 >= 0 else -1.0
        ysign = 1.0 if y0 >= 0 else -1.0
        return Vector((x0 + sx * math.sin(t * math.pi) * 0.017 - sx * inset, y0 - ysign * inset * 0.5 + (-0.018 * ysign if t == 1.0 else 0.0), zb + (zt - zb) * t - (inset * 0.44 if t == 1.0 else 0.0)))

    bm = bmesh.new()
    outer = [[bm.verts.new(gpt(c, level_t[r], 0.0)) for c in range(n_c)] for r in range(len(level_t))]
    inner = [[bm.verts.new(gpt(c, level_t[r], 0.042)) for c in range(n_c)] for r in range(len(level_t))]
    is_h = lambda r, c: (r in open_rows) and open_flags[c]
    for r in range(len(level_t) - 1):
        for c in range(n_c):
            if is_h(r, c):
                continue
            cn = (c + 1) % n_c
            bm.faces.new((outer[r][c], outer[r][cn], outer[r + 1][cn], outer[r + 1][c]))
            bm.faces.new((inner[r][cn], inner[r][c], inner[r + 1][c], inner[r + 1][cn]))
    for r in range(len(level_t) - 1):
        for c in range(n_c):
            if not is_h(r, c):
                continue
            cn, cp = (c + 1) % n_c, (c - 1 + n_c) % n_c
            if r == 0 or not is_h(r - 1, c): bm.faces.new((outer[r][c], outer[r][cn], inner[r][cn], inner[r][c]))
            if r == len(level_t) - 2 or not is_h(r + 1, c): bm.faces.new((outer[r + 1][cn], outer[r + 1][c], inner[r + 1][c], inner[r + 1][cn]))
            if not is_h(r, cp): bm.faces.new((outer[r + 1][c], outer[r][c], inner[r][c], inner[r + 1][c]))
            if not is_h(r, cn): bm.faces.new((outer[r][cn], outer[r + 1][cn], inner[r + 1][cn], inner[r][cn]))

    tr = len(level_t) - 1
    sys_sp = [0.19 + (-1.31 - 0.19) * (s / 4.0) for s in range(5)]
    ro = [bm.verts.new(Vector((0.0, sys_sp[s], eval_roof_z(sys_sp[s]) + 0.018 + math.sin(s * math.pi / 4.0) * 0.032))) for s in range(5)]
    ri = [bm.verts.new(Vector((0.0, sys_sp[s], eval_roof_z(sys_sp[s]) - 0.026 + math.sin(s * math.pi / 4.0) * 0.027))) for s in range(5)]
    pick = lambda ci: min(range(5), key=lambda s: abs(cols_pts[ci][3] - sys_sp[s]))
    for c in range(n_c):
        cn = (c + 1) % n_c
        s0, s1 = pick(c), pick(cn)
        if s0 == s1:
            bm.faces.new((outer[tr][c], outer[tr][cn], ro[s0]))
            bm.faces.new((inner[tr][cn], inner[tr][c], ri[s0]))
        else:
            bm.faces.new((outer[tr][c], outer[tr][cn], ro[s1], ro[s0]))
            bm.faces.new((inner[tr][cn], inner[tr][c], ri[s0], ri[s1]))

    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    rm = bpy.data.meshes.new("Roof")
    bm.to_mesh(rm)
    bm.free()
    roof = bpy.data.objects.new("Roof", rm)
    bpy.context.scene.collection.objects.link(roof)
    roof.data.materials.append(mats["paints"]["blue"])
    set_smooth(roof)
    add_subsurf(roof, levels=1, render_levels=2)
    parent_obj(roof, body_root)
    painted_objs.append(roof)

    # 4. Front_Bumper & Rear_Bumper matte black skirts
    for is_f in (True, False):
        d = 1 if is_f else -1
        h = 0.155 if is_f else 0.175
        br = []
        for hi in range(7):
            v = hi / 6.0
            proud = -0.008 + 0.034 * math.sin(v * math.pi * 0.9 + 0.1)
            br.append([Vector(((-1.0 + 2.0 * i / 28.0) * 0.778, get_hull_cap_y(d, (-1.0 + 2.0 * i / 28.0) * 0.778, (0.195 if is_f else 0.205) + h * v) + d * proud, (0.195 if is_f else 0.205) + h * v)) for i in range(29)])
        b_obj = build_loft("Front_Bumper" if is_f else "Rear_Bumper", br, closed_ring=False)
        b_obj.data.materials.append(mats["trim"])
        parent_obj(b_obj, body_root)

    # 5. Side_Panels matte black rocker cladding & wheel arches
    sp_root = create_empty("Side_Panels", body_root)
    ys0, ys1 = REAR_AXLE_Y + ARCH_R - 0.03, FRONT_AXLE_Y - ARCH_R + 0.03
    for side, tag in ((1, "R"), (-1, "L")):
        ym = 0.5 * (ys0 + ys1)
        bpy.ops.mesh.primitive_cube_add(size=1.0, location=(side * (eval_side_x(0.25, ym) + 0.015), ym, 0.255))
        rk = bpy.context.active_object
        rk.name = f"Rocker_Cladding_{tag}"
        rk.scale = (0.068, ys1 - ys0, 0.155)
        bpy.ops.object.transform_apply(scale=True)
        bv = rk.modifiers.new("Bevel", "BEVEL"); bv.width = 0.02; bv.segments = 3
        rk.data.materials.append(mats["trim"])
        set_smooth(rk)
        parent_obj(rk, sp_root)

    return painted_objs


def build_windows(win_root, mats):
    # Windshield
    ws_r = []
    for ti in range(7):
        t = ti / 6.0
        yc = 0.795 - 0.595 * (t ** 0.96)
        hw = 0.688 - 0.138 * t
        ws_r.append([Vector(((-1.0 + 2.0 * xi / 12.0) * hw, yc - 0.08 * ((-1.0 + 2.0 * xi / 12.0) ** 2), eval_beltline_z(yc) + 0.005 + (eval_roof_z(yc) - 0.064 - eval_beltline_z(yc) - 0.005) * t)) for xi in range(13)])
    ws = build_loft("Windshield", ws_r, closed_ring=False)
    ws.data.materials.append(mats["glass"])
    parent_obj(ws, win_root)

    # Rear_Glass
    rg_r = []
    for ti in range(7):
        t = ti / 6.0
        yc = -1.645 + 0.335 * (t ** 0.94)
        hw = 0.558 - 0.095 * t
        rg_r.append([Vector(((-1.0 + 2.0 * xi / 10.0) * hw, yc + 0.06 * ((-1.0 + 2.0 * xi / 10.0) ** 2), eval_beltline_z(yc) + 0.008 + (eval_roof_z(yc) - 0.068 - eval_beltline_z(yc) - 0.008) * t)) for xi in range(11)])
    rg = build_loft("Rear_Glass", rg_r, closed_ring=False)
    rg.data.materials.append(mats["glass"])
    parent_obj(rg, win_root)

    # Side_Glass (4 individual panes + B-pillar seals)
    sg_root = create_empty("Side_Glass", win_root)
    for side, tag in ((1, "R"), (-1, "L")):
        for yb0, yf0, yb1, yf1, nm in ((-0.15, 0.65, -0.22, 0.07, f"Side_Glass_Front_{tag}"), (-1.05, -0.15, -0.92, -0.22, f"Side_Glass_Rear_{tag}")):
            sr = []
            for ti in range(6):
                t = ti / 5.0
                yb, yf = yb0 + (yb1 - yb0) * t, yf0 + (yf1 - yf0) * t
                row = []
                for zi in range(7):
                    y = yb + (yf - yb) * (zi / 6.0)
                    hw = max(0.43, 0.76 * eval_plan_width(y) - 0.145 * (t ** 0.92))
                    zb, zt = eval_beltline_z(y) + 0.004, eval_roof_z(y) - 0.064
                    row.append(Vector((side * hw, y, zb + (zt - zb) * t)))
                sr.append(row)
            pane = build_loft(nm, sr, closed_ring=False)
            pane.data.materials.append(mats["glass"])
            parent_obj(pane, sg_root)


def build_doors(doors_root, mats):
    for name, side, hy, hz in (
        ("Front_Left_Door", -1, 0.02, 0.785),
        ("Front_Right_Door", 1, 0.02, 0.785),
        ("Rear_Left_Door", -1, -0.82, 0.805),
        ("Rear_Right_Door", 1, -0.82, 0.805),
    ):
        d = create_empty(name, doors_root)
        hx = side * (eval_side_x(hz, hy) + 0.008)
        bpy.ops.mesh.primitive_cube_add(size=1.0, location=(hx, hy, hz))
        h = bpy.context.active_object
        h.name = f"{name}_Handle"
        h.scale = (0.030, 0.165, 0.042)
        bpy.ops.object.transform_apply(scale=True)
        bv = h.modifiers.new("Bevel", "BEVEL"); bv.width = 0.014; bv.segments = 3
        h.data.materials.append(mats["trim"])
        set_smooth(h)
        parent_obj(h, d)


def build_wheels(wheels_root, mats):
    hw = WHEEL_W * 0.5
    half_prof = [
        (RIM_R - 0.008, hw - 0.016, "bead"),
        (RIM_R + 0.004, hw - 0.004, "bead"),
        (RIM_R + 0.011, hw + 0.006, "bead"),
        (RIM_R + 0.018, hw + 0.006, "bead"),
        (RIM_R + 0.024, hw - 0.002, "sidewall"),
        (RIM_R + 0.034, hw - 0.010, "sidewall"),
        (RIM_R + 0.048, hw - 0.014, "sidewall"),
        (RIM_R + 0.059, hw - 0.012, "sidewall"),
        (RIM_R + 0.063, hw - 0.0075, "sidewall"),
        (RIM_R + 0.067, hw - 0.011, "sidewall"),
        (WHEEL_R - 0.028, hw - 0.005, "sidewall"),
        (WHEEL_R - 0.017, hw + 0.003, "shoulder"),
        (WHEEL_R - 0.008, hw + 0.001, "shoulder"),
        (WHEEL_R - 0.002, hw - 0.010, "shoulder"),
        (WHEEL_R - 0.0004, 0.088, "tread"),
        (WHEEL_R, 0.0615, "tread"),
        (WHEEL_R - 0.0085, 0.0585, "groove"),
        (WHEEL_R - 0.0085, 0.0515, "groove"),
        (WHEEL_R, 0.0485, "tread"),
        (WHEEL_R, 0.0255, "tread"),
        (WHEEL_R - 0.0085, 0.0225, "groove"),
        (WHEEL_R - 0.0085, 0.0155, "groove"),
        (WHEEL_R, 0.0125, "tread"),
    ]
    tire_prof_full = [(r, -ax, z) for (r, ax, z) in half_prof] + [(WHEEL_R, 0.0, "tread")] + [(r, ax, z) for (r, ax, z) in reversed(half_prof)]

    def tread_depth(theta, ax, r, zone):
        if zone in ("bead", "sidewall", "groove"):
            return 0.0
        abs_ax = abs(ax)
        phase = ((theta / (2.0 * math.pi)) * 24.0) % 1.0
        def pdist(a, b):
            d = abs((a % 1.0) - (b % 1.0))
            return min(d, 1.0 - d)
        def win(d, hw_u, f_u):
            t = max(0.0, min(1.0, (hw_u - d) / f_u))
            return t * t * (3.0 - 2.0 * t)
        if abs_ax >= 0.060 and r >= WHEEL_R - 0.022:
            shift = 0.0 if ax >= 0.0 else 0.14
            center = 0.28 + shift + (abs_ax - 0.060) * 1.45
            rf = max(0.0, min(1.0, (r - (WHEEL_R - 0.022)) / 0.015))
            return max(win(pdist(phase, center), 0.14, 0.055), win(pdist(phase, center + 0.5), 0.065, 0.035) * 0.45) * rf * 0.0056
        if 0.025 <= abs_ax <= 0.049:
            return win(pdist(phase, 0.22 + (abs_ax - 0.025) * 6.2), 0.13, 0.05) * 0.0044
        if abs_ax <= 0.013:
            return win(pdist(phase, 0.45 + (0.0 if ax >= 0.0 else 0.5) + abs_ax * 8.0), 0.11, 0.045) * 0.0032
        return 0.0

    for name, loc, side in (
        ("Wheel_FL", (-TRACK_HALF_X, FRONT_AXLE_Y, WHEEL_R), -1),
        ("Wheel_FR", (TRACK_HALF_X, FRONT_AXLE_Y, WHEEL_R), 1),
        ("Wheel_RL", (-TRACK_HALF_X, REAR_AXLE_Y, WHEEL_R), -1),
        ("Wheel_RR", (TRACK_HALF_X, REAR_AXLE_Y, WHEEL_R), 1),
    ):
        bm = bmesh.new()
        steps = 96
        rings = []
        for s_i in range(steps):
            theta = (s_i / steps) * 2.0 * math.pi
            ct, st = math.cos(theta), math.sin(theta)
            row = []
            for (r0, ax, zone) in tire_prof_full:
                r = r0 - tread_depth(theta, ax, r0, zone)
                row.append(bm.verts.new(Vector((ax, ct * r, st * r))))
            rings.append(row)
        n_p = len(tire_prof_full)
        for s_i in range(steps):
            sn = (s_i + 1) % steps
            for p_i in range(n_p - 1):
                bm.faces.new((rings[s_i][p_i], rings[sn][p_i], rings[sn][p_i + 1], rings[s_i][p_i + 1]))
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        mesh = bpy.data.meshes.new(name)
        bm.to_mesh(mesh)
        bm.free()
        tire = bpy.data.objects.new(name, mesh)
        bpy.context.scene.collection.objects.link(tire)
        set_smooth(tire)
        tire.location = loc
        tire.data.materials.append(mats["tire"])
        parent_obj(tire, wheels_root)
        cover_prof = [(0.0, side * 0.044), (0.092, side * 0.038), (0.132, side * 0.014), (0.172, side * 0.036), (RIM_R - 0.012, side * 0.022), (RIM_R - 0.006, side * 0.006), (0.0, side * 0.006)]
        cap = revolve_x_profile(f"{name}_Hubcap", cover_prof, steps=42)
        cap.location = (side * (hw - 0.030), 0.0, 0.0)
        cap.data.materials.append(mats["wheel"])
        parent_obj(cap, tire)


def build_lights(lights_root, mats):
    f_pts = [
        (
            u * 0.720,
            get_hull_cap_y(1, u * 0.720, 0.598 + 0.072 * (abs(u) ** 2.85) + 0.012 * (abs(u) ** 5.2))
            - 0.022 * (abs(u) ** 3.2)
            + 0.020,
            0.598 + 0.072 * (abs(u) ** 2.85) + 0.012 * (abs(u) ** 5.2),
        )
        for u in [(-1.0 + 2.0 * i / 56.0) for i in range(57)]
    ]
    build_curve_strip("Front_LED", f_pts, 0.024, mats["led_front"], lights_root)
    for side, name in ((-1, "Rear_Left_Light"), (1, "Rear_Right_Light")):
        pts = [(side * (0.505 + 0.195 * i / 10.0), get_hull_cap_y(-1, side * (0.505 + 0.195 * i / 10.0), 0.805 + 0.018 * i / 10.0) - 0.022, 0.805 + 0.018 * i / 10.0) for i in range(11)]
        build_curve_strip(name, pts, 0.040, mats["taillight"], lights_root)


def build_mirrors(mirrors_root, mats):
    for side, name in ((-1, "Mirror_Left"), (1, "Mirror_Right")):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=18, ring_count=14, radius=0.086, location=(side * 0.925, 0.56, 0.925))
        m = bpy.context.active_object
        m.name = name
        m.scale = (1.18, 0.72, 0.85)
        m.data.materials.append(mats["mirror"])
        set_smooth(m)
        parent_obj(m, mirrors_root)


def build_interior(int_root, mats):
    bpy.ops.mesh.primitive_cylinder_add(vertices=18, radius=0.17, depth=1.22, location=(0.0, 0.44, 0.88), rotation=(0.0, math.pi * 0.5, 0.0))
    dash = bpy.context.active_object; dash.name = "Dashboard"; dash.data.materials.append(mats["interior"]); set_smooth(dash); parent_obj(dash, int_root)
    bpy.ops.mesh.primitive_torus_add(major_radius=0.135, minor_radius=0.018, location=(-0.28, 0.24, 0.93), rotation=(1.15, 0.0, 0.0))
    sw = bpy.context.active_object; sw.name = "Steering_Wheel"; sw.data.materials.append(mats["trim"]); set_smooth(sw); parent_obj(sw, int_root)
    seats = create_empty("Seats", int_root)
    for sx, tg in ((-0.28, "L"), (0.28, "R")):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=14, ring_count=10, radius=0.18, location=(sx, -0.18, 0.98))
        bk = bpy.context.active_object; bk.name = f"Seat_{tg}"; bk.scale = (1.0, 0.42, 1.38); bk.data.materials.append(mats["interior"]); set_smooth(bk); parent_obj(bk, seats)
    bpy.ops.mesh.primitive_cube_add(size=1.0, location=(0.0, -0.26, 0.66))
    con = bpy.context.active_object; con.name = "Console"; con.scale = (1.24, 1.98, 0.44); bpy.ops.object.transform_apply(scale=True); con.data.materials.append(mats["interior"]); parent_obj(con, int_root)


def export_glb(filepath: str) -> None:
    bpy.ops.export_scene.gltf(filepath=filepath, export_format="GLB", export_yup=True, export_apply=True, export_materials="EXPORT")
    print(f"[EXPORT] {filepath}")


def main():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    out_dir = argv[argv.index("--output") + 1] if "--output" in argv else os.path.join(os.getcwd(), "output")
    os.makedirs(out_dir, exist_ok=True)

    clear_scene()
    mats = create_materials()
    root = create_empty("VEHICLE_ROOT")
    body_r = create_empty("BODY", root)
    win_r = create_empty("WINDOWS", root)
    doors_r = create_empty("DOORS", root)
    wheels_r = create_empty("WHEELS", root)
    lights_r = create_empty("LIGHTS", root)
    mirrors_r = create_empty("MIRRORS", root)
    int_r = create_empty("INTERIOR", root)

    painted_objs = build_body(body_r, mats)
    build_windows(win_r, mats)
    build_doors(doors_r, mats)
    build_wheels(wheels_r, mats)
    build_lights(lights_r, mats)
    build_mirrors(mirrors_r, mats)
    build_interior(int_r, mats)

    # Save native .blend project (default Blue)
    blend_path = os.path.join(out_dir, "compact_car.blend")
    bpy.ops.wm.save_as_mainfile(filepath=blend_path)
    print(f"[SAVE] {blend_path}")

    # Export default & all 4 color variant GLBs sharing identical geometry
    export_glb(os.path.join(out_dir, "compact_car.glb"))
    for key in ("blue", "orange", "red", "silver"):
        for obj in painted_objs:
            obj.data.materials[0] = mats["paints"][key]
        export_glb(os.path.join(out_dir, f"compact_car_{key}.glb"))


if __name__ == "__main__":
    main()
