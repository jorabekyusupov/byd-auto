"""Builds the parts the Sketchfab car lacks: traction battery, drive unit, inverter, 12 V battery.

Run headless:  blender --background --factory-startup --python powertrain.py -- out.glb [out.blend]

Everything is placed in the car's own axes (x left, y up, z front, metres), so the GLB drops
straight into the car model. The shapes follow how such parts are generally built; they are not
measured from BYD drawings.
"""
import math
import sys
from pathlib import Path

import bmesh
import bpy
from mathutils import Matrix, Vector

argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
OUT_GLB = Path(argv[0]).resolve()
OUT_BLEND = Path(argv[1]).resolve() if len(argv) > 1 else None

# Where things sit in the car (measured from the car model).
AXLE_Y, FRONT_AXLE_Z, HUB_X = 0.345, 1.405, 0.70
PACK = dict(x=0.67, y0=0.20, y1=0.325, z0=-0.92, z1=0.98)


def P(x, y, z):
    """Car axes -> Blender axes (Blender is z-up, and its -y is the car's front)."""
    return Vector((x, -z, y))


def S(sx, sy, sz):
    return Vector((sx, sz, sy))


for block in (bpy.data.objects, bpy.data.meshes, bpy.data.materials, bpy.data.curves):
    for item in list(block):
        block.remove(item)


def material(name, color, metallic, roughness, emission=None):
    m = bpy.data.materials.new(name)
    if m.node_tree is None:
        m.use_nodes = True
    bsdf = m.node_tree.nodes["Principled BSDF"]
    bsdf.inputs["Base Color"].default_value = (*color, 1)
    bsdf.inputs["Metallic"].default_value = metallic
    bsdf.inputs["Roughness"].default_value = roughness
    if emission:
        bsdf.inputs["Emission Color"].default_value = (*emission, 1)
        bsdf.inputs["Emission Strength"].default_value = 1.0
    return m


M = dict(
    cast=material("PT_Cast_Aluminium", (0.56, 0.57, 0.58), 1.0, 0.48),
    machined=material("PT_Machined_Aluminium", (0.78, 0.79, 0.80), 1.0, 0.26),
    cover=material("PT_Black_Composite", (0.035, 0.037, 0.04), 0.0, 0.62),
    plastic=material("PT_Black_Plastic", (0.02, 0.02, 0.022), 0.0, 0.45),
    rubber=material("PT_Rubber", (0.012, 0.012, 0.012), 0.0, 0.85),
    steel=material("PT_Steel", (0.42, 0.43, 0.45), 1.0, 0.36),
    zinc=material("PT_Bolt_Zinc", (0.66, 0.64, 0.56), 1.0, 0.42),
    orange=material("PT_HV_Orange", (0.95, 0.30, 0.02), 0.0, 0.50),
    copper=material("PT_Copper", (0.80, 0.42, 0.22), 1.0, 0.30),
    cell=material("PT_Blade_Cell", (0.12, 0.17, 0.26), 0.6, 0.38),
    yellow=material("PT_Label_Yellow", (0.95, 0.76, 0.03), 0.0, 0.55),
    red=material("PT_Terminal_Red", (0.70, 0.03, 0.03), 0.0, 0.45),
    white=material("PT_Label_White", (0.86, 0.87, 0.88), 0.0, 0.50),
    grey=material("PT_Connector_Grey", (0.22, 0.23, 0.25), 0.0, 0.50),
)

parts = {}   # part name -> list of (object, material key)


def finish(bm, name, part, mat, bevel=0.0, smooth=True):
    bmesh.ops.recalc_face_normals(bm, faces=list(bm.faces))
    mesh = bpy.data.meshes.new(name)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    mesh.materials.append(M[mat])
    if bevel:
        mod = obj.modifiers.new("Bevel", "BEVEL")
        mod.width, mod.segments, mod.limit_method, mod.angle_limit = bevel, 2, "ANGLE", math.radians(40)
        mod.harden_normals = False
        wn = obj.modifiers.new("WeightedNormal", "WEIGHTED_NORMAL")
        wn.keep_sharp = True
    for poly in mesh.polygons:
        poly.use_smooth = smooth
    if smooth:
        mesh.set_sharp_from_angle(angle=math.radians(40))
    parts.setdefault(part, []).append((obj, mat))
    return obj


def box(part, mat, center, size, bevel=0.004, rot=None):
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1.0)
    mat4 = Matrix.Translation(P(*center)) @ (rot or Matrix.Identity(4)) @ Matrix.Diagonal((*S(*size), 1))
    bmesh.ops.transform(bm, matrix=mat4, verts=bm.verts)
    return finish(bm, f"{part}_box", part, mat, bevel)


AXIS = {  # rotation taking Blender's z (a new cylinder's axis) onto a car axis
    "x": Matrix.Rotation(math.radians(90), 4, "Y"),
    "y": Matrix.Identity(4),
    "z": Matrix.Rotation(math.radians(90), 4, "X"),
}


def cyl(part, mat, center, radius, length, axis="x", verts=32, bevel=0.0, radius2=None, smooth=True):
    bm = bmesh.new()
    bmesh.ops.create_cone(bm, cap_ends=True, segments=verts, radius1=radius,
                          radius2=radius if radius2 is None else radius2, depth=length)
    bmesh.ops.transform(bm, matrix=Matrix.Translation(P(*center)) @ AXIS[axis], verts=bm.verts)
    return finish(bm, f"{part}_cyl", part, mat, bevel, smooth)


def bolt(part, center, axis="y", radius=0.007, height=0.007, mat="zinc"):
    return cyl(part, mat, center, radius, height, axis, verts=6, smooth=False)


def tube(part, mat, points, radius, resolution=5):
    """A hose or cable through the given car-axis points."""
    curve = bpy.data.curves.new(f"{part}_tube", "CURVE")
    curve.dimensions, curve.bevel_depth, curve.bevel_resolution, curve.resolution_u = "3D", radius, 2, resolution
    curve.use_fill_caps = True
    spline = curve.splines.new("NURBS")
    spline.points.add(len(points) - 1)
    for sp, pt in zip(spline.points, points):
        sp.co = (*P(*pt), 1)
    spline.use_endpoint_u, spline.order_u = True, min(4, len(points))
    tmp = bpy.data.objects.new("tmp", curve)
    bpy.context.scene.collection.objects.link(tmp)
    mesh = bpy.data.meshes.new_from_object(tmp.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    bpy.data.objects.remove(tmp)
    bpy.data.curves.remove(curve)
    obj = bpy.data.objects.new(f"{part}_tube", mesh)
    bpy.context.scene.collection.objects.link(obj)
    mesh.materials.clear()
    mesh.materials.append(M[mat])
    for poly in mesh.polygons:
        poly.use_smooth = True
    parts.setdefault(part, []).append((obj, mat))
    return obj


def hull(part, mat, circles, x0, x1, bevel=0.006, verts=40):
    """A casing wrapped around circles given as (y, z, radius), spanning x0..x1."""
    bm = bmesh.new()
    for cy, cz, r in circles:
        for x in (x0, x1):
            for i in range(verts):
                a = 2 * math.pi * i / verts
                bm.verts.new(P(x, cy + r * math.sin(a), cz + r * math.cos(a)))
    bmesh.ops.convex_hull(bm, input=list(bm.verts))
    bmesh.ops.dissolve_limit(bm, angle_limit=math.radians(1), verts=list(bm.verts), edges=list(bm.edges))
    return finish(bm, f"{part}_hull", part, mat, bevel)


def warning_plate(part, center, normal="y", size=0.09):
    """Yellow high-voltage plate with a black triangle, lying on a face."""
    x, y, z = center
    if normal == "y":
        box(part, "yellow", (x, y, z), (size * 1.4, 0.0015, size), bevel=0)
        bm = bmesh.new()
        h = size * 0.34
        pts = [(0, h), (-h, -h * 0.75), (h, -h * 0.75)]
        top = [bm.verts.new(P(x + px, y + 0.0022, z + pz)) for px, pz in pts]
        bot = [bm.verts.new(P(x + px, y + 0.0008, z + pz)) for px, pz in pts]
        bm.faces.new(top)
        bm.faces.new(bot[::-1])
        for i in range(3):
            bm.faces.new([top[i], top[(i + 1) % 3], bot[(i + 1) % 3], bot[i]])
        finish(bm, f"{part}_triangle", part, "plastic", smooth=False)


# --------------------------------------------------------------------------- traction battery
def build_battery():
    x, y0, y1, z0, z1 = PACK["x"], PACK["y0"], PACK["y1"], PACK["z0"], PACK["z1"]
    zc, length, width = (z0 + z1) / 2, z1 - z0, 2 * PACK["x"]
    tray_top = y0 + 0.092

    # Tray: a tub of floor plate and extruded walls, open at the top so the cells show.
    box("hv_battery", "cast", (0, y0 + 0.006, zc), (width, 0.012, length), bevel=0.004)
    for sx in (-1, 1):
        box("hv_battery", "cast", (sx * (x - 0.015), y0 + 0.046, zc), (0.03, 0.092, length), bevel=0.004)
        # Outer mounting rail with lugs that bolt to the body sills.
        box("hv_battery", "cast", (sx * (x + 0.022), y0 + 0.03, zc), (0.044, 0.036, length - 0.10), bevel=0.006)
        for i in range(8):
            lz = z0 + 0.14 + i * (length - 0.28) / 7
            box("hv_battery", "cast", (sx * (x + 0.058), y0 + 0.058, lz), (0.05, 0.016, 0.07), bevel=0.005)
            bolt("hv_battery", (sx * (x + 0.062), y0 + 0.070, lz), radius=0.011, height=0.010)
    for z in (z0 + 0.015, z1 - 0.015):
        box("hv_battery", "cast", (0, y0 + 0.046, z), (width - 0.06, 0.092, 0.03), bevel=0.004)
    # Underside skid ribs.
    for i in range(6):
        rz = z0 + 0.20 + i * (length - 0.40) / 5
        box("hv_battery", "cast", (0, y0 - 0.004, rz), (width - 0.10, 0.008, 0.035), bevel=0.003)
    # Cross members that split the cell bays.
    for z in (zc - 0.30, zc + 0.33):
        box("hv_battery", "cast", (0, y0 + 0.05, z), (width - 0.06, 0.076, 0.018), bevel=0.002)

    # Blade cells: long thin prisms lying across the car, stacked front to back.
    bays = [(z0 + 0.04, zc - 0.315), (zc - 0.285, zc + 0.315), (zc + 0.345, z1 - 0.04)]
    pitch, cell_len = 0.0152, width - 0.14
    for b0, b1 in bays:
        count = int((b1 - b0) / pitch)
        start = (b0 + b1) / 2 - (count - 1) * pitch / 2
        for i in range(count):
            box("hv_battery_cells", "cell", (0, y0 + 0.052, start + i * pitch), (cell_len, 0.074, 0.0128), bevel=0)
        # Busbars joining the cell terminals down both sides, with sense-wire covers.
        for sx in (-1, 1):
            box("hv_battery_cells", "copper", (sx * (cell_len / 2 - 0.02), y0 + 0.0905, (b0 + b1) / 2), (0.028, 0.003, b1 - b0 - 0.01), bevel=0)
            box("hv_battery_cells", "orange", (sx * (cell_len / 2 - 0.055), y0 + 0.091, (b0 + b1) / 2), (0.012, 0.004, b1 - b0 - 0.02), bevel=0.001)

    # Cover: a pressed composite lid with a bolted flange and stiffening ribs.
    box("hv_battery_cover", "cover", (0, tray_top + 0.003, zc), (width + 0.012, 0.006, length + 0.012), bevel=0.002)
    box("hv_battery_cover", "cover", (0, tray_top + 0.017, zc), (width - 0.09, 0.026, length - 0.09), bevel=0.012)
    for i in range(11):
        rz = z0 + 0.14 + i * (length - 0.28) / 10
        box("hv_battery_cover", "cover", (0, tray_top + 0.0315, rz), (width - 0.24, 0.007, 0.045), bevel=0.003)
    for sx in (-1, 1):
        box("hv_battery_cover", "cover", (sx * 0.30, tray_top + 0.0315, zc), (0.035, 0.007, length - 0.22), bevel=0.003)
    n_side, n_end = 16, 9
    for i in range(n_side):
        bz = z0 + 0.03 + i * (length - 0.06) / (n_side - 1)
        for sx in (-1, 1):
            bolt("hv_battery_cover", (sx * (x - 0.012), tray_top + 0.008, bz), radius=0.006, height=0.006)
    for i in range(1, n_end - 1):
        bx = -x + 0.012 + i * (width - 0.024) / (n_end - 1)
        for z in (z0 + 0.012, z1 - 0.012):
            bolt("hv_battery_cover", (bx, tray_top + 0.008, z), radius=0.006, height=0.006)
    warning_plate("hv_battery_cover", (0.36, tray_top + 0.0355, zc + 0.52))
    box("hv_battery_cover", "white", (-0.34, tray_top + 0.0355, zc + 0.52), (0.20, 0.0015, 0.10), bevel=0)
    # Pressure-relief valves.
    for sx in (-1, 1):
        cyl("hv_battery_cover", "plastic", (sx * 0.50, tray_top + 0.034, z0 + 0.10), 0.022, 0.008, "y", verts=20, bevel=0.002)

    # Junction box on the front wall: contactors, fuse and the connectors.
    jz = z1 + 0.055
    box("hv_junction", "cast", (0, y0 + 0.052, jz), (0.46, 0.085, 0.11), bevel=0.008)
    box("hv_junction", "plastic", (0, y0 + 0.098, jz), (0.40, 0.008, 0.085), bevel=0.003)
    for bx in (-0.19, -0.065, 0.065, 0.19):
        for bz in (-0.036, 0.036):
            bolt("hv_junction", (bx, y0 + 0.104, jz + bz), radius=0.005, height=0.005)
    for sx in (-1, 1):  # DC+ and DC- to the inverter
        cyl("hv_junction", "orange", (sx * 0.06, y0 + 0.055, jz + 0.075), 0.026, 0.05, "z", verts=24, bevel=0.003)
        cyl("hv_junction", "plastic", (sx * 0.06, y0 + 0.055, jz + 0.103), 0.021, 0.012, "z", verts=24)
    cyl("hv_junction", "orange", (-0.17, y0 + 0.055, jz + 0.07), 0.020, 0.04, "z", verts=20, bevel=0.003)   # charger
    box("hv_junction", "grey", (0.17, y0 + 0.055, jz + 0.065), (0.06, 0.035, 0.03), bevel=0.004)            # signal plug
    # Manual service disconnect.
    box("hv_junction", "orange", (0, y0 + 0.108, jz), (0.07, 0.014, 0.045), bevel=0.004)
    # Coolant in and out for the cold plate.
    for i, sx in enumerate((0.36, 0.43)):
        cyl("hv_junction", "machined", (sx, y0 + 0.045, z1 + 0.02), 0.012, 0.05, "z", verts=16)
        tube("coolant_hoses", "rubber", [(sx, y0 + 0.045, z1 + 0.04), (sx, y0 + 0.06, z1 + 0.14), (sx + 0.03, 0.42, 1.22),
                                           (0.30 + i * 0.03, 0.56 + i * 0.03, 1.30), (0.18, 0.60 + i * 0.035, 1.44)], 0.011)


# --------------------------------------------------------------------------- drive unit
MOTOR_Y, MOTOR_Z = 0.50, 1.565          # motor axis, above and ahead of the axle line
MOTOR_X0, MOTOR_X1 = -0.34, 0.02        # motor body along the car's width
GEAR_X0, GEAR_X1 = 0.02, 0.17


def build_drive_unit():
    mx = (MOTOR_X0 + MOTOR_X1) / 2
    cyl("drive_unit", "cast", (mx, MOTOR_Y, MOTOR_Z), 0.132, MOTOR_X1 - MOTOR_X0, "x", verts=48, bevel=0.006)
    # Cooling-jacket ribs around the stator housing.
    for i in range(13):
        rx = MOTOR_X0 + 0.035 + i * 0.022
        cyl("drive_unit", "cast", (rx, MOTOR_Y, MOTOR_Z), 0.140, 0.007, "x", verts=48, bevel=0.0015)
    # End bell with its bolt circle and the resolver cover.
    cyl("drive_unit", "cast", (MOTOR_X0 - 0.012, MOTOR_Y, MOTOR_Z), 0.126, 0.024, "x", verts=48, bevel=0.006)
    cyl("drive_unit", "machined", (MOTOR_X0 - 0.034, MOTOR_Y, MOTOR_Z), 0.058, 0.022, "x", verts=32, bevel=0.004)
    cyl("drive_unit", "plastic", (MOTOR_X0 - 0.050, MOTOR_Y, MOTOR_Z), 0.032, 0.012, "x", verts=24, bevel=0.002)
    for i in range(10):
        a = 2 * math.pi * i / 10
        bolt("drive_unit", (MOTOR_X0 - 0.027, MOTOR_Y + 0.108 * math.sin(a), MOTOR_Z + 0.108 * math.cos(a)), "x", 0.007, 0.008)
    # Reduction gearbox and differential in one casing, split by a bolted flange.
    circles = [(MOTOR_Y, MOTOR_Z, 0.118), ((MOTOR_Y + AXLE_Y) / 2 + 0.02, (MOTOR_Z + FRONT_AXLE_Z) / 2 - 0.075, 0.085), (AXLE_Y, FRONT_AXLE_Z, 0.148)]
    hull("drive_unit", "cast", circles, GEAR_X0, GEAR_X1, bevel=0.012)
    flange = [(cy, cz, r + 0.014) for cy, cz, r in circles]
    hull("drive_unit", "cast", flange, GEAR_X0 + 0.062, GEAR_X0 + 0.078, bevel=0.002)
    for (cy, cz, r), arc in zip(flange, ((-20, 150, 6), (150, 250, 3), (190, 380, 8))):
        a0, a1, n = arc
        for i in range(n):
            a = math.radians(a0 + (a1 - a0) * i / max(n - 1, 1))
            bolt("drive_unit", (GEAR_X0 + 0.084, cy + (r - 0.008) * math.sin(a), cz + (r - 0.008) * math.cos(a)), "x", 0.006, 0.012)
    # Stiffening webs on the gearbox face.
    for dy in (-0.05, 0.0, 0.05):
        box("drive_unit", "cast", (GEAR_X1 + 0.004, (MOTOR_Y + AXLE_Y) / 2 + dy, (MOTOR_Z + FRONT_AXLE_Z) / 2 + dy * 0.8), (0.008, 0.012, 0.16),
            bevel=0.002, rot=Matrix.Rotation(math.radians(42), 4, "X"))
    # Output flanges, oil plugs and the breather.
    for sx, fx in ((1, GEAR_X1 + 0.018), (-1, GEAR_X0 - 0.018)):
        cyl("drive_unit", "machined", (fx, AXLE_Y, FRONT_AXLE_Z), 0.052, 0.036, "x", verts=32, bevel=0.004)
    bolt("drive_unit", (GEAR_X1 + 0.006, AXLE_Y - 0.10, FRONT_AXLE_Z + 0.02), "x", 0.012, 0.012)
    bolt("drive_unit", (GEAR_X1 + 0.006, AXLE_Y + 0.06, FRONT_AXLE_Z - 0.09), "x", 0.012, 0.012)
    cyl("drive_unit", "plastic", (0.09, MOTOR_Y + 0.125, MOTOR_Z - 0.02), 0.012, 0.03, "y", verts=16, bevel=0.002)
    # Mounts: cast arms ending in rubber bushes that sit on the subframe.
    for cx, cz in ((MOTOR_X0 + 0.05, MOTOR_Z + 0.20), (GEAR_X1 - 0.03, FRONT_AXLE_Z - 0.20), (mx, FRONT_AXLE_Z - 0.17)):
        mid_z = (cz + (MOTOR_Z if cz > MOTOR_Z else FRONT_AXLE_Z)) / 2
        box("drive_unit", "cast", (cx, 0.40, mid_z), (0.06, 0.05, abs(cz - mid_z) * 2 + 0.03), bevel=0.008)
        cyl("drive_unit", "steel", (cx, 0.40, cz), 0.042, 0.07, "x", verts=28, bevel=0.003)
        cyl("drive_unit", "rubber", (cx, 0.40, cz), 0.032, 0.074, "x", verts=28)
        cyl("drive_unit", "zinc", (cx, 0.40, cz), 0.011, 0.09, "x", verts=6, smooth=False)
    # Coolant ports on the stator jacket.
    cyl("drive_unit", "machined", (mx - 0.08, MOTOR_Y + 0.14, MOTOR_Z + 0.02), 0.013, 0.04, "y", verts=16)
    cyl("drive_unit", "machined", (mx + 0.10, MOTOR_Y + 0.02, MOTOR_Z + 0.145), 0.013, 0.04, "z", verts=16)

    # Half shafts with ribbed boots over the joints.
    def shaft(x_in, x_out):
        s = 1 if x_out > x_in else -1
        cyl("half_shafts", "steel", ((x_in + x_out) / 2, AXLE_Y, FRONT_AXLE_Z), 0.015, abs(x_out - x_in), "x", verts=20)
        for x_joint, toward in ((x_in + s * 0.035, s), (x_out - s * 0.05, -s)):
            cyl("half_shafts", "steel", (x_joint - toward * 0.012, AXLE_Y, FRONT_AXLE_Z), 0.046, 0.05, "x", verts=28, bevel=0.004)
            for i, r in enumerate((0.044, 0.037, 0.040, 0.031, 0.034, 0.024)):
                cyl("half_shafts", "rubber", (x_joint + toward * (0.022 + i * 0.013), AXLE_Y, FRONT_AXLE_Z), r, 0.013, "x", verts=24,
                    radius2=(0.037, 0.040, 0.031, 0.034, 0.024, 0.019)[i])
            cyl("half_shafts", "zinc", (x_joint + toward * 0.018, AXLE_Y, FRONT_AXLE_Z), 0.0455, 0.005, "x", verts=28)
        cyl("half_shafts", "steel", (x_out + s * 0.02, AXLE_Y, FRONT_AXLE_Z), 0.022, 0.05, "x", verts=20)

    shaft(GEAR_X1 + 0.036, HUB_X)
    shaft(GEAR_X0 - 0.036, -HUB_X)


# --------------------------------------------------------------------------- inverter
INV = dict(x=-0.13, y=0.725, z=1.545, sx=0.42, sy=0.105, sz=0.30)


def build_inverter():
    x, y, z, sx, sy, sz = (INV[k] for k in ("x", "y", "z", "sx", "sy", "sz"))
    box("inverter", "cast", (x, y, z), (sx, sy, sz), bevel=0.010)
    # Finned lid, bolted down all round.
    top = y + sy / 2
    box("inverter", "cast", (x, top + 0.005, z), (sx - 0.02, 0.010, sz - 0.02), bevel=0.003)
    for i in range(12):
        fz = z - sz / 2 + 0.04 + i * (sz - 0.08) / 11
        box("inverter", "cast", (x - 0.04, top + 0.017, fz), (sx - 0.16, 0.016, 0.007), bevel=0.0015)
    for i in range(6):
        bx = x - sx / 2 + 0.022 + i * (sx - 0.044) / 5
        for bz in (z - sz / 2 + 0.018, z + sz / 2 - 0.018):
            bolt("inverter", (bx, top + 0.013, bz), radius=0.006, height=0.006)
    warning_plate("inverter", (x + sx / 2 - 0.065, top + 0.0105, z), size=0.075)
    # Feet that bolt the inverter onto the motor housing.
    for fx in (x - 0.13, x + 0.10):
        for fz in (z - 0.10, z + 0.10):
            box("inverter", "cast", (fx, y - sy / 2 - 0.012, fz), (0.05, 0.03, 0.04), bevel=0.006)
    # Three-phase link down into the motor terminal box.
    box("inverter", "cast", (MOTOR_X0 + 0.07, MOTOR_Y + 0.135, MOTOR_Z - 0.02), (0.10, 0.05, 0.16), bevel=0.008)
    for i in range(3):
        cyl("inverter", "orange", (MOTOR_X0 + 0.07, MOTOR_Y + 0.165, MOTOR_Z - 0.07 + i * 0.05), 0.017, 0.035, "y", verts=20, bevel=0.002)
    # DC input from the battery, on the face toward the cabin.
    back = z - sz / 2
    for i, dx in enumerate((-0.05, 0.05)):
        cyl("inverter", "orange", (x + 0.10 + dx, y, back - 0.022), 0.025, 0.045, "z", verts=24, bevel=0.003)
        cyl("inverter", "plastic", (x + 0.10 + dx, y, back - 0.048), 0.020, 0.012, "z", verts=24)
        jx = (-0.06, 0.06)[i]
        tube("hv_cables", "orange", [(x + 0.10 + dx, y, back - 0.05), (x + 0.10 + dx, y - 0.01, back - 0.13), (jx * 1.2, 0.56, 1.22),
                                      (jx, 0.36, 1.17), (jx, PACK["y0"] + 0.055, 1.125), (jx, PACK["y0"] + 0.055, PACK["z1"] + 0.11)], 0.016)
    # Signal plug and the DC-DC output stud that feeds the 12 V system.
    box("inverter", "grey", (x - 0.12, y + 0.01, back - 0.014), (0.07, 0.04, 0.028), bevel=0.004)
    cyl("inverter", "copper", (x + sx / 2 + 0.012, y + 0.02, z - 0.08), 0.008, 0.024, "x", verts=12)
    cyl("inverter", "red", (x + sx / 2 + 0.02, y + 0.02, z - 0.08), 0.016, 0.02, "x", verts=20, bevel=0.003)
    # Coolant: in at the inverter, on through the motor jacket, out toward the radiator.
    for dz in (0.04, 0.10):
        cyl("inverter", "machined", (x + sx / 2 + 0.018, y - 0.01, z + dz), 0.012, 0.036, "x", verts=16)
    mx = (MOTOR_X0 + MOTOR_X1) / 2
    tube("coolant_hoses", "rubber", [(x + sx / 2 + 0.03, y - 0.01, z + 0.10), (x + sx / 2 + 0.09, y - 0.03, z + 0.14), (mx + 0.16, MOTOR_Y + 0.08, MOTOR_Z + 0.20),
                                       (mx + 0.10, MOTOR_Y + 0.02, MOTOR_Z + 0.17)], 0.011)
    tube("coolant_hoses", "rubber", [(mx - 0.08, MOTOR_Y + 0.16, MOTOR_Z + 0.02), (mx - 0.08, MOTOR_Y + 0.20, MOTOR_Z + 0.10), (mx - 0.02, 0.66, 1.80), (mx + 0.04, 0.62, 1.90)], 0.011)
    tube("coolant_hoses", "rubber", [(x + sx / 2 + 0.03, y - 0.01, z + 0.04), (x + sx / 2 + 0.10, y, z + 0.02), (0.26, 0.66, 1.62), (0.24, 0.62, 1.90)], 0.011)
    # Hose clamps.
    for cx, cy, cz, ax in ((x + sx / 2 + 0.034, y - 0.01, z + 0.10, "x"), (x + sx / 2 + 0.034, y - 0.01, z + 0.04, "x")):
        cyl("coolant_hoses", "zinc", (cx, cy, cz), 0.0125, 0.008, ax, verts=16)


# --------------------------------------------------------------------------- 12 V battery
AUX = dict(x=0.50, y=0.78, z=1.25)


def build_aux_battery():
    x, y, z = AUX["x"], AUX["y"], AUX["z"]
    w, h, d = 0.21, 0.165, 0.135
    box("aux_battery", "plastic", (x, y - h / 2 - 0.006, z), (w + 0.03, 0.012, d + 0.03), bevel=0.004)      # tray
    box("aux_battery", "plastic", (x, y, z), (w, h, d), bevel=0.008)                                         # case
    box("aux_battery", "grey", (x, y + h / 2 + 0.008, z), (w + 0.006, 0.022, d + 0.006), bevel=0.006)        # lid
    for i in range(5):                                                                                       # case ribs
        box("aux_battery", "plastic", (x - w / 2 + 0.03 + i * (w - 0.06) / 4, y - 0.01, z - d / 2 - 0.002), (0.012, h - 0.05, 0.004), bevel=0.001)
    box("aux_battery", "white", (x, y + 0.01, z + d / 2 + 0.0008), (w - 0.05, 0.075, 0.0016), bevel=0)        # label
    box("aux_battery", "red", (x, y + 0.035, z + d / 2 + 0.0018), (w - 0.05, 0.012, 0.0016), bevel=0)
    top = y + h / 2 + 0.019
    for sx, cover in ((-1, "red"), (1, "plastic")):                                                          # posts and clamps
        px = x + sx * (w / 2 - 0.035)
        cyl("aux_battery", "steel", (px, top + 0.010, z - 0.03), 0.0095, 0.020, "y", verts=16, bevel=0.001)
        box("aux_battery", "copper", (px, top + 0.006, z - 0.03), (0.032, 0.008, 0.026), bevel=0.002)
        bolt("aux_battery", (px + sx * 0.012, top + 0.013, z - 0.03), "y", 0.005, 0.006)
        if cover == "red":
            box("aux_battery", "red", (px, top + 0.012, z - 0.028), (0.05, 0.03, 0.046), bevel=0.006)
    # Hold-down bar on two threaded rods.
    box("aux_battery", "steel", (x, top + 0.004, z + 0.035), (w + 0.05, 0.005, 0.02), bevel=0.0015)
    for sx in (-1, 1):
        cyl("aux_battery", "zinc", (x + sx * (w / 2 + 0.016), y, z + 0.035), 0.003, h + 0.05, "y", verts=8)
        bolt("aux_battery", (x + sx * (w / 2 + 0.016), top + 0.010, z + 0.035), "y", 0.006, 0.006)
    # Positive lead to the DC-DC output on the inverter, negative lead to the body.
    inv_x = INV["x"] + INV["sx"] / 2 + 0.03
    tube("aux_battery", "red", [(x - w / 2 + 0.035, top + 0.014, z - 0.05), (x - w / 2, top + 0.02, z - 0.02), (0.30, 0.84, 1.36),
                                 (inv_x + 0.06, INV["y"] + 0.04, INV["z"] - 0.08), (inv_x, INV["y"] + 0.02, INV["z"] - 0.08)], 0.007)
    tube("aux_battery", "plastic", [(x + w / 2 - 0.035, top + 0.012, z - 0.03), (x + w / 2 + 0.03, top + 0.01, z - 0.02), (x + w / 2 + 0.07, y, z - 0.01),
                                     (x + w / 2 + 0.08, y - 0.08, z - 0.01)], 0.007)
    bolt("aux_battery", (x + w / 2 + 0.08, y - 0.09, z - 0.01), "y", 0.008, 0.008)


build_battery()
build_drive_unit()
build_inverter()
build_aux_battery()

# One mesh per material inside each part, parented to an empty named after the part.
bpy.context.view_layer.update()
depsgraph = bpy.context.evaluated_depsgraph_get()
report = {}
for part, items in parts.items():
    root = bpy.data.objects.new(part, None)
    bpy.context.scene.collection.objects.link(root)
    by_mat = {}
    for obj, mat in items:
        by_mat.setdefault(mat, []).append(obj)
    tris = 0
    for mat, objs in by_mat.items():
        bm = bmesh.new()
        for obj in objs:
            mesh = bpy.data.meshes.new_from_object(obj.evaluated_get(depsgraph))
            mesh.transform(obj.matrix_world)
            bm.from_mesh(mesh)
            bpy.data.meshes.remove(mesh)
        merged = bpy.data.meshes.new(f"{part}_{M[mat].name}")
        bm.to_mesh(merged)
        bm.free()
        merged.materials.append(M[mat])
        merged.calc_loop_triangles()
        tris += len(merged.loop_triangles)
        joined = bpy.data.objects.new(f"{part}_{M[mat].name}", merged)
        bpy.context.scene.collection.objects.link(joined)
        joined.parent = root
    for obj, _ in items:
        bpy.data.objects.remove(obj)
    report[part] = tris
print("POWERTRAIN", report, "total", sum(report.values()))

if OUT_BLEND:
    bpy.ops.wm.save_as_mainfile(filepath=str(OUT_BLEND), compress=True)
bpy.ops.export_scene.gltf(filepath=str(OUT_GLB), export_format="GLB", export_apply=True, export_yup=True)
