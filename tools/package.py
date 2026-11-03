#!/usr/bin/env python3
"""Package the runnable Java application, offline dependencies, source and evidence."""
from pathlib import Path
import hashlib, json, zipfile

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT.parent / 'output'
OUT.mkdir(exist_ok=True)
ARCHIVE = OUT / 'Fifth_Tide_Java_Game.zip'
TOP_FILES = ['README.md','THIRD_PARTY_NOTICES.md','DEPENDENCIES.json','build.gradle','settings.gradle',
             'play.sh','play.command','play.bat','fifth-tide.jar']
DIRECTORIES = ['src','lib','tools','docs','third-party-licenses','third-party-sources','previews']
files=[]
for name in TOP_FILES:
    path=ROOT/name
    if path.is_file(): files.append(path)
for name in DIRECTORIES:
    path=ROOT/name
    if path.is_dir():
        files.extend(p for p in path.rglob('*') if p.is_file() and '__pycache__' not in p.parts and p.suffix not in ['.pyc','.class'] and not p.name.startswith('lwjgl-opengl-'))
packaged={p.relative_to(ROOT).as_posix():p for p in sorted(files)}
packaged['play.bat']=ROOT/'tools/distribution/play.bat'
manifest={
    'title':'Fifth Tide', 'status':'Playable Java/LibGDX class-project prototype',
    'java_release':17,'libgdx':'1.14.2','lwjgl':'3.3.3',
    'proposal':'docs/reference/Fisherman_Game_Proposal_draft1.pdf',
    'jar_sha256':hashlib.sha256((ROOT/'fifth-tide.jar').read_bytes()).hexdigest(),
    'files':{name:hashlib.sha256(p.read_bytes()).hexdigest() for name,p in packaged.items()}
}
with zipfile.ZipFile(ARCHIVE,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
    for name,path in packaged.items(): z.write(path,'Fifth_Tide/'+name)
    z.writestr('Fifth_Tide/BUILD_MANIFEST.json',json.dumps(manifest,indent=2)+'\n')
with zipfile.ZipFile(ARCHIVE) as z:
    bad=z.testzip()
    if bad:raise RuntimeError('Archive validation failed: '+bad)
print(json.dumps({'archive':str(ARCHIVE),'bytes':ARCHIVE.stat().st_size,'files':len(files)+1,'jar_sha256':manifest['jar_sha256']},indent=2))
