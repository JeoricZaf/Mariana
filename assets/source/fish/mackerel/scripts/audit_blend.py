"""Check that the editable source carries its own UV and texture data."""
from pathlib import Path
import bpy

root = Path(__file__).resolve().parents[1]
bpy.ops.wm.open_mainfile(filepath=str(root / "source/mackerel.blend"))
meshes = [o for o in bpy.context.scene.objects if o.type == "MESH" and not o.hide_render]
assert meshes
for obj in meshes:
    assert obj.data.uv_layers.active, obj.name
    assert obj.matrix_world.determinant() > 0, obj.name
    assert all(obj.data.materials[p.material_index].name.startswith("real-") for p in obj.data.polygons), obj.name
images = [i for i in bpy.data.images if i.source == "FILE"]
assert len(images) == 9, [i.name for i in images]
for img in images:
    assert img.packed_file and img.filepath.replace("\\", "/").startswith("//../textures/"), img.name
print(f"SOURCE_AUDIT_PASS meshes={len(meshes)} packed_images={len(images)}")
