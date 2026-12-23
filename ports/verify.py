"""Check the intermediary IDs and descriptors referenced by each legacy build."""
import re
import zipfile
from pathlib import Path
from build import version,fetch
from legacy import families
import json

def table(v):
    path=fetch(f'intermediary-{v}.jar',f'https://maven.fabricmc.net/net/fabricmc/intermediary/{v}/intermediary-{v}-v2.jar',digests[v])
    with zipfile.ZipFile(path) as z:
        lines=z.read('mappings/mappings.tiny').decode().splitlines()
    classes={}
    methods={}
    for row in lines:
        if row.startswith('c\t'):
            _,key,name=row.split('\t')
            classes[key]=name
    for row in lines:
        if row.startswith(('\tm\t','\tf\t')):
            _,_,sig,_,name=row.split('\t')
            if name in references:
                methods[name]=re.sub('L([^;]+);',lambda m:'L'+classes.get(m[1],m[1])+';',sig)
    return methods

digests=json.loads(Path('ports/mappings.json').read_text())
errors=[]
for base,versions in families.items():
    with zipfile.ZipFile(f'build/libs/pixelshop-{base}-{version}.jar') as jar:
        references={s.decode() for f in jar.namelist() if f.endswith('.class')
                    for s in re.findall(rb'(?:method|field|comp)_\d+',jar.read(f))}
    original=table(base)
    for v in versions:
        check=table(v)
        for name in references:
            if name not in check or original.get(name)!=check.get(name):
                if name in ('method_3188','method_3192','method_3172','method_1753') and check.get(name,'').endswith(')V'):
                    continue
                if name=='method_22973' and check.get(name,'').endswith(')Lorg/joml/Matrix4f;'):
                    continue
                errors.append((v,name,original.get(name),check.get(name)))
    print(base,len(references),'mapped names checked across',len(versions),'versions')
for error in errors:print(*error)
if errors:raise SystemExit(1)
