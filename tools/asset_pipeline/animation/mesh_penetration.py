"""Measure signed penetration against evaluated skin and garment surfaces."""
import re

import bpy
from mathutils.bvhtree import BVHTree

from invariants import bone_name, facial_bone

HAIR = re.compile(r"hair|scalp|beard|moustache|mustache|cutout[-_]locks", re.I)
HEAD = re.compile(r"(?:^|[^a-z])(head|face)(?:$|[^a-z])", re.I)
SKIN = re.compile(r"skin|body", re.I)
CLOTHING = re.compile(r"cloth|garment|jacket|shirt|blouse|sando|sleeve|dress|shorts|pants|"
                      r"trouser|boho_top|skirt|sarong|wrap|apron|sandal|shoe|towel|hat|brim|cap\b|"
                      r"cuff|placket|pocket", re.I)
HAND = re.compile(r"^(hand|wrist|thumb|index|middle|ring|pinky)(_|\b)")


def labels(obj, pattern):
    return bool(pattern.search(obj.name) or pattern.search(obj.data.name)), {
        index for index, material in enumerate(obj.data.materials)
        if material and pattern.search(material.name)
    }


def plan_meshes(meshes):
    """Classify bind vertices and surfaces once, then evaluate coordinates per sample."""
    plans = []
    for obj in meshes:
        groups = [bone_name(group.name) for group in obj.vertex_groups]
        head_groups = {i for i, name in enumerate(groups) if name == "head" or facial_bone(name)}
        hand_groups = {i for i, name in enumerate(groups) if HAND.match(name)}
        hand, head = set(), set()
        for vertex in obj.data.vertices:
            if sum(g.weight for g in vertex.groups if g.group in head_groups) >= .5:
                head.add(vertex.index)
            if sum(g.weight for g in vertex.groups if g.group in hand_groups) >= .5:
                hand.add(vertex.index)
        head_object, head_materials = labels(obj, HEAD)
        hair_object, hair_materials = labels(obj, HAIR)
        skin_object, skin_materials = labels(obj, SKIN)
        cloth_object, cloth_materials = labels(obj, CLOTHING)
        plans.append((obj, hand, head, head_object or hair_object, head_materials | hair_materials,
                      skin_object, skin_materials, cloth_object, cloth_materials))
    return plans


def penetration_depth(points, vertices, triangles, padding=0, outward=False):
    """Use the nearest oriented surface, including on open hair and garment meshes."""
    if not points or not triangles:
        return None
    indices = {index for triangle in triangles for index in triangle}
    low = [min(vertices[i][axis] for i in indices) - padding for axis in range(3)]
    high = [max(vertices[i][axis] for i in indices) + padding for axis in range(3)]
    tree = BVHTree.FromPolygons(vertices, triangles, all_triangles=True)
    maximum = 0.0
    direction = 1 if outward else -1
    for point in points:
        if not all(low[axis] <= point[axis] <= high[axis] for axis in range(3)):
            continue
        nearest, normal, _, distance = tree.find_nearest(point)
        if nearest is not None and distance > maximum and direction * (point - nearest).dot(normal) > .9 * distance:
            maximum = distance
    return maximum


def sample_penetration(plans, check_garments):
    depsgraph = bpy.context.evaluated_depsgraph_get()
    hands, skin, heads, clothes = [], [], [], []
    for obj, hand, head, all_head, head_material, all_skin, skin_material, all_cloth, cloth_material in plans:
        if not (hand or head or all_head or head_material or
                (check_garments and (all_skin or skin_material or all_cloth or cloth_material))):
            continue
        evaluated = obj.evaluated_get(depsgraph)
        mesh = evaluated.data
        if len(mesh.vertices) != len(obj.data.vertices) and (hand or (head and not all_head)):
            raise ValueError(f"Penetration QA requires stable skin vertex indices on {obj.name}")
        vertices = [evaluated.matrix_world @ vertex.co for vertex in mesh.vertices]
        mesh.calc_loop_triangles()
        hands.extend(vertices[index] for index in hand)
        head_faces, cloth_faces = [], []
        skin_indices = set()
        for triangle in mesh.loop_triangles:
            indices = tuple(triangle.vertices)
            material = triangle.material_index
            cloth = all_cloth or material in cloth_material
            if all_head or material in head_material or (not cloth and head.issuperset(indices)):
                head_faces.append(indices)
            if check_garments:
                if cloth:
                    cloth_faces.append(indices)
                elif all_skin or material in skin_material:
                    skin_indices.update(indices)
        heads.append((obj.name, vertices, head_faces))
        if check_garments:
            clothes.append((obj.name, vertices, cloth_faces))
            skin.extend(vertices[index] for index in skin_indices)

    measurements = {}
    for name, points, surfaces in (("hand_head", hands, heads), ("skin_garment", skin, clothes)):
        # Covered skin is behind the garment. Skin on its outward side pokes through.
        garment = name == "skin_garment"
        padding = .03 if garment else 0
        results = [(penetration_depth(points, vertices, faces, padding=padding, outward=garment), obj)
                   for obj, vertices, faces in surfaces]
        available = [(depth, obj) for depth, obj in results if depth is not None]
        measurements[name] = max(available, default=(None, None))
    return measurements
