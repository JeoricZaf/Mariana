"""Run inside Blender after opening source/sardine.blend."""
import bpy

meshes = [o for o in bpy.context.scene.objects if o.type == "MESH" and not o.hide_render]
assert meshes and all(o.data.uv_layers.active for o in meshes)
assert all(not o.modifiers for o in meshes)
assert all(p.material_index < len(o.data.materials) and
           o.data.materials[p.material_index].name.startswith("real-")
           for o in meshes for p in o.data.polygons)
images = [i for i in bpy.data.images if i.source == "FILE"]
for image in images:
    print("IMAGE", image.name, image.filepath, bool(image.packed_file), image.colorspace_settings.name, flush=True)
assert len(images) == 9
assert all(i.packed_file and i.filepath.replace("\\", "/").startswith("//../textures/") for i in images)
assert not [o for o in bpy.context.scene.objects if o.type in ("CAMERA", "LIGHT")]
print("SOURCE_VALIDATED mesh_objects=%d packed_images=%d" % (len(meshes), len(images)), flush=True)
