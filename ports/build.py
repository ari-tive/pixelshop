"""Build client ports. Run gradlew portClasspath first, then python ports/build.py."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import urllib.request
import zipfile
import modern

targets = {
    '26.1': ('0.145.1','191771837687b766537a8c4607cb6fad79c533a1','f80ee0909d820649d5b1b31c74f2ebd503530a0ed163447a4a5779b9fbe8716e'),
    '26.1.1': ('0.145.4','377031a9e733ba8ab4d355959a8f6fb8eb707556','e4f2cb1d89efb61896eb407c3c02a46d4931e5aad64350e2d8ba2981e3f95a79'),
    '26.1.2': ('0.155.5','4e618f09a0c649dde3fdf829df443ce0b8831e65','3cc16f548efd65e5adfd3e842f46ae927ee87cd01e702fad890c3975209395bd'),
    '26.3': ('0.170.0','e877b6a07acd633fb3bb475002175cec036e7b87','b09d2387498d66f1abaf68a88ad7d26e9f59d2a3eb75e6f7c4cd25b4972ce63b'),
    '26.4': ('0.169.4','4c2bf9e253762186ec9d85a4583ace96caa2a82e','789eaeb483dc47eb26946550e3df675c44051d92f7c5d1658a585e9c5fcc29a7'),
    '26.4.1': ('0.170.1','c51ee711a01fe08367403248f57ab6be85b372ac','f12968c58ba86ada3840f3cab59db7e695974498b7aa85f7b8c759201a1f977b'),
}
root = Path('build/ports')
cache = Path(os.environ.get('PIXELSHOP_CACHE', root/'cache'))
version = '1.0.0-gamma'

def fetch(filename, url, digest):
    cache.mkdir(parents=True, exist_ok=True)
    path = cache/filename
    if not path.exists():
        with urllib.request.urlopen(url,timeout=90) as response:
            data = response.read()
    else:
        data = path.read_bytes()
    algorithm = hashlib.sha1 if len(digest)==40 else hashlib.sha256
    if algorithm(data).hexdigest()!=digest:
        raise ValueError('Checksum mismatch for '+filename)
    if not path.exists():
        path.write_bytes(data)
    return path

def build(v):
    deps = (root/'classpath.txt').read_text().splitlines()
    with tempfile.TemporaryDirectory(dir=root) as tmp:
        out = Path(tmp)
        classes = out/'classes'
        resources = out/'resources'
        if v in targets:
            api, sha, api_sha = targets[v]
            coords = api+'+'+v
            cached = Path.home()/'.gradle/caches/fabric-loom'/v/'minecraft-client.jar'
            if cached.exists() and hashlib.sha1(cached.read_bytes()).hexdigest()==sha:
                deps.insert(0,str(cached))
            else:
                client = fetch(v+'.jar',f'https://piston-data.mojang.com/v1/objects/{sha}/client.jar',sha)
                deps.insert(0,str(client))
            api_jar = fetch('api-'+coords+'.jar',
                f'https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{coords}/fabric-api-{coords}.jar',api_sha)
            with zipfile.ZipFile(api_jar) as api_file:
                for name in api_file.namelist():
                    if name.endswith('.jar') and any(x in name for x in ('fabric-api-base','key-mapping','lifecycle-events')):
                        module = out/Path(name).name
                        module.write_bytes(api_file.read(name))
                        deps.insert(0,str(module))
            modern.generate(v,out)
            metadata = json.loads((resources/'fabric.mod.json').read_text())
            metadata['depends']['minecraft']=v
            metadata['depends']['fabric-api']='>='+coords
            metadata['suggests']={'modmenu':'*'}
            release='25'
        else:
            import legacy
            metadata,release=legacy.generate(v,out,deps)
        metadata['version']=version
        (resources/'fabric.mod.json').write_text(json.dumps(metadata,indent=2))
        args=out/'compile.args'
        args.write_text('-cp "'+os.pathsep.join(deps).replace('\\','/')+'"\n'+'\n'.join(
            p.as_posix() for p in sorted((out/'java').rglob('*.java'))))
        subprocess.run(['javac','-J-XX:ActiveProcessorCount=2','-proc:none','--release',release,
                        '-encoding','UTF-8','-d',str(classes),'@'+str(args)],check=True)
        name=f'pixelshop-{v}-{version}.jar'
        with zipfile.ZipFile(out/name,'w',zipfile.ZIP_DEFLATED) as jar:
            for notice in ('LICENSE', 'COPYING'):
                jar.write(notice)
            for folder in [resources,classes]:
                for f in sorted(folder.rglob('*')):
                    if f.is_file():
                        jar.write(f,f.relative_to(folder).as_posix())
        dest=Path('build/libs')/name
        dest.parent.mkdir(exist_ok=True,parents=True)
        (out/name).replace(dest)
        print(dest,flush=True)

if __name__=='__main__':
    for target in sys.argv[1:] or targets:
        build(target)
