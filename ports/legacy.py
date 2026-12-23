"""Adapt the shared editor to Fabric's intermediary names and the OpenGL renderer."""
from pathlib import Path
import json
import os
import re
import shutil
import subprocess
import zipfile

families={
    '1.19':['1.19','1.19.1','1.19.2'],
    '1.19.3':['1.19.3','1.19.4'],
    '1.20':['1.20','1.20.1'],
    '1.20.2':['1.20.2','1.20.3','1.20.4','1.20.5','1.20.6','1.21','1.21.1','1.21.2','1.21.3','1.21.4'],
    '1.21.5':['1.21.5','1.21.6','1.21.7','1.21.8'],
    '1.21.9':['1.21.9','1.21.10','1.21.11']
}

def mapped(v,out):
    from build import cache,fetch
    hashes=json.loads(Path('ports/clients.json').read_text())[v]
    jar=fetch(v+'.jar','https://piston-data.mojang.com/v1/objects/'+hashes[0]+'/client.jar',hashes[0])
    mappings=fetch(f'intermediary-{v}.jar',f'https://maven.fabricmc.net/net/fabricmc/intermediary/{v}/intermediary-{v}-v2.jar',hashes[1])
    dest=cache/f'mapped-{v}.jar'
    if not dest.exists():
        tiny=out/'mappings.tiny'
        with zipfile.ZipFile(mappings) as z:
            tiny.write_bytes(z.read('mappings/mappings.tiny'))
        cp=Path('build/ports/remapper.txt').read_text().strip()
        subprocess.run(['java','-Xmx480m','-XX:ActiveProcessorCount=2','-cp',cp,'net.fabricmc.tinyremapper.Main',
                        str(jar),str(out/'mapped.jar'),str(tiny),'official','intermediary'],check=True)
        shutil.move(out/'mapped.jar',dest)
    return str(dest)

def events(v):
    params='class_4587' if v.startswith('1.19') else 'class_332'
    result='    @Override public void method_25394('+params+' gui,int x,int y,float tick){}\n'
    if v=='1.21.9':
        result+='''    @Override public boolean method_25402(class_11909 e,boolean twice){return mouseClicked(event(e),twice);}
    @Override public boolean method_25403(class_11909 e,double dx,double dy){return mouseDragged(event(e),dx,dy);}
    @Override public boolean method_25406(class_11909 e){return mouseReleased(event(e));}
    @Override public boolean method_25404(class_11908 e){return keyPressed(new KeyEvent(e.comp_4795(),e.comp_4797()));}
    @Override public boolean method_25400(class_11905 e){return charTyped(new CharacterEvent(e.comp_4793()));}
    private MouseButtonEvent event(class_11909 e){return new MouseButtonEvent(e.comp_4798(),e.comp_4799(),e.method_74245());}
'''
    else:
        result+='''    @Override public boolean method_25402(double x,double y,int b){return click(x,y,b);}
    @Override public boolean method_25403(double x,double y,int b,double dx,double dy){return mouseDragged(new MouseButtonEvent(x,y,b),dx,dy);}
    @Override public boolean method_25406(double x,double y,int b){return mouseReleased(new MouseButtonEvent(x,y,b));}
    @Override public boolean method_25404(int key,int scan,int mods){return keyPressed(new KeyEvent(key,mods));}
    @Override public boolean method_25400(char c,int mods){return charTyped(new CharacterEvent(c));}
'''
    if v in ('1.19','1.19.3','1.20'):
        return result+'    @Override public boolean method_25401(double x,double y,double dy){return mouseScrolled(x,y,0,dy);}'
    return result+'    @Override public boolean method_25401(double x,double y,double dx,double dy){return mouseScrolled(x,y,dx,dy);}'

def graphics(s,name):
    if name=='Library':
        s=s.replace('record Look(int[] values,int[] fx,String lut) {}','''static final class Look {
        int[] values,fx;
        String lut;
        Look() {}
        Look(int[] values,int[] fx,String lut) {this.values=values;this.fx=fx;this.lut=lut;}
    }''')
    if name=='Canvas':
        s=re.sub(r'        var out=texture.*?texture.upload\(\);','''        int[] data=((DataBufferInt)buffer.getRaster().getDataBuffer()).getData();
        System.arraycopy(data,0,texture.getPixels().pixels,0,data.length);
        texture.upload();''',s,flags=re.S)
        s=re.sub(r'        gui.blit\(.*?;', '        gui.paint(texture.id,0,0,w,h,false);',s,flags=re.S)
    if name=='Editor':
        s=re.sub(r'        var small=new .*?        Pixelshop.pass.apply', '''        var small=new RenderTarget(92,76);
        Pixelshop.pass.blit(small,scene.id,"photo",true);
        Pixelshop.pass.apply''',s,flags=re.S)
        s=re.sub(r'                gui.blit\(.*?;', '                gui.paint(previews.get(i).id,u*width/W,v*height/H,23*width/W,19*height/H,true);',s,flags=re.S)
        s=s.replace('window.getWidth()', 'window.method_4489()').replace('window.getHeight()','window.method_4506()')
    if name=='ExtremeConfirm':
        s=re.sub(r'        gui.pose.*?gui.pose\(\).popMatrix\(\);','        gui.paint(ui.texture.id,x,y,w,h,false);',s,flags=re.S)
    if name=='PhotoEdit':
        s=re.sub(r'    static final RenderPipeline.*?    final Photos.Entry', '    final Photos.Entry',s,flags=re.S)
        s=re.sub(r'        target=new TextureTarget.*?;', '        target=new RenderTarget(a,b);',s)
        s=s.replace('TextureTarget target','RenderTarget target')
        s=re.sub(r'            var sampler=.*?            if\(!Pixelshop.compare\)', '''            Pixelshop.pass.blit(target,texture.id,"photo",false);
            if(!Pixelshop.compare)''',s,flags=re.S)
        s=re.sub(r'            gui.blit.*?;', '            gui.paint(target.id,x,y,a,b,true);',s)
        s=s.replace('Minecraft.getInstance().font','Overlay.font')
    if name=='Gallery':
        s=s.replace('Thread.ofPlatform().daemon().name("pixelshop previews").factory()', 'r->{var t=new Thread(r,"pixelshop previews");t.setDaemon(true);return t;}')
        s=re.sub(r'        addRenderableWidget.*?;', '        widget(label,x,y,w,action);',s)
        s=re.sub(r'                name=addRenderableWidget.*?setInitialFocus\(name\);','''                name=edit(7,bottom,width-139);
                name.setValue(selected.stem());
                name.selected=true;''',s,flags=re.S)
        s=re.sub(r'            g.blit.*?;', '            g.paint(texture.id,u,v,w,h,false);',s,flags=re.S)
    if name=='Feedback':
        s=s.replace('mc.gameRenderer.mainCamera().getFov()', 'mc.field_1690.method_41808().method_41753().floatValue()')
        s=s.replace('mc.font,mc.getFps()', 'Overlay.font,Pixelshop.fps')
        s=s.replace('.getGuiScaledWidth()', '.method_4486()').replace('.getGuiScaledHeight()', '.method_4502()')
    return s

def capture(s,v):
    s=re.sub(r'^.*(previousInput|player.input=).*\n','',s,flags=re.M)
    s=s.replace('LocalPlayer','class_746').replace('Vec3 position','double[] position')
    s=s.replace('position=player.position();','position=new double[]{player.method_23317(),player.method_23318(),player.method_23321()};')
    s=s.replace('position.distanceToSqr(player.position())','Math.pow(position[0]-player.method_23317(),2)+Math.pow(position[1]-player.method_23318(),2)+Math.pow(position[2]-player.method_23321(),2)')
    s=s.replace('player.hurtTime','player.field_6235').replace('.isPublished()', '.method_3860()')
    s=s.replace('minecraft.isPaused()','minecraft.method_1493()')
    s=re.sub(r'player.sendSystemMessage.*?\.append\(link\("Open folder".*?;', 'player.method_7353(Pixelshop.saved(saved),false);',s,flags=re.S)
    s=re.sub(r'    private static Component link.*?    @Override public boolean isPauseScreen', '    @Override public boolean isPauseScreen',s,flags=re.S)
    if v=='1.19':
        s=s.replace('import org.joml.Matrix4f;', '').replace('Matrix4f','class_1159')
        s=s.replace('return new class_1159().translation(tx,ty,0).scale(scale,scale,1).mul(frozen);','''var result=class_1159.method_24021(tx,ty,0);
        result.method_22672(class_1159.method_24019(scale,scale,1));
        result.method_22672(frozen);
        return result;''')
    return s

def common(s):
    s=re.sub(r'^import (net\.minecraft\.|com\.mojang\.).*?\n','',s,flags=re.M)
    s=s.replace('package dev.pixelshop;', 'package dev.pixelshop;\n\nimport net.minecraft.*;')
    s=re.sub(r'    @Override public void extractBackground.*?\n','',s)
    s=s.replace('net.minecraft.util.Util.getPlatform().openPath(', 'PortFiles.open(')
    s=s.replace('net.minecraft.network.chat.Component.literal','Component.literal')
    s=s.replace('net.minecraft.client.Minecraft','Minecraft').replace('Minecraft.getInstance()', 'class_310.method_1551()')
    s=s.replace('Minecraft mc','class_310 mc').replace('GuiGraphicsExtractor','Overlay')
    s=s.replace('com.mojang.blaze3d.pipeline.RenderTarget','RenderTarget').replace('com.mojang.blaze3d.pipeline.TextureTarget','RenderTarget')
    s=re.sub(r'[\w.()]+\.gameRenderer\.mainRenderTarget\(\)','Pixelshop.target()',s)
    s=re.sub(r'[\w.()]+\.gui.hud.setOverlayMessage\(Component.literal\((.*?)\),false\)',r'Pixelshop.notifyUser(\1)',s)
    s=s.replace('mc.gui.hud.setOverlayMessage(Component.empty(),false)','Pixelshop.notifyUser("")')
    s=s.replace('Component.literal(', '(')
    for a,b in {
        '.gui.setScreen(':'.method_1507(', '.gui.screen()':'.field_1755',
        '.gameDirectory':'.field_1697','.keyboardHandler.getClipboard()':'.field_1774.method_1460()',
        '.getWindow()':'.method_22683()', '.level':'.field_1687', '.player':'.field_1724',
        '.blockPosition()':'.method_24515()', '.getYRot()':'.method_36454()', '.toShortString()':'.method_23854()',
        '.getBiome(':'.method_23753(','.unwrapKey()':'.method_40230()', '.identifier()':'.method_29177()',
        '.dimension()':'.method_27983()', '.getPath()':'.method_12832()', '.getCurrentServer()':'.method_1558()',
        '.getSingleplayerServer()':'.method_1576()', '.getWorldData()':'.method_27728()', '.getLevelName()':'.method_150()',
        '.isThundering()':'.method_8546()', '.isRaining()':'.method_8419()', '.getOverworldClockTime()':'.method_8532()',
        '.method_1558().ip':'.method_1558().field_3761', 'Math.clamp(':'Compat.clamp(', 'Math.ceilDiv(':'Compat.ceilDiv(',
        '.getFirst()':'.get(0)'
    }.items():
        s=s.replace(a,b)
    return s

def generate(v,out,deps):
    from build import fetch
    if v not in families:
        raise ValueError('Unknown release group '+v)
    key='1.1.7+4fc5413f3e'
    deps.insert(0,str(fetch('key.jar','https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-key-binding-api-v1/'+key+
                           '/fabric-key-binding-api-v1-'+key+'.jar','d2745bab1ce19186fd46f4fe6ec62111e7b2b4057f70fc0527528e8b3a6dee37')))
    deps.insert(0,mapped(v,out))
    base=Path('src/main')
    package=out/'java/dev/pixelshop'
    package.mkdir(parents=True)
    for p in (base/'java/dev/pixelshop').glob('*.java'):
        name=p.stem
        if name in ['Menu','Pixelshop','Pass','Preview']:continue
        s=graphics(p.read_text(encoding='utf8'),name)
        if name=='Capture':s=capture(s,v)
        (package/p.name).write_text(common(s),encoding='utf8')
    for p in Path('ports/legacy').glob('*.java'):
        s=p.read_text(encoding='utf8')
        s=s.replace('    // Input signatures are generated for each Minecraft family.',events(v))
        if v=='1.19':
            s=s.replace('org.joml.Matrix4f','class_1159')
        if v in ('1.21.5','1.21.9'):
            for method in ['30277','30278']:
                call='f.method_'+method+'()'
                s=s.replace(call,'('+call+'==null?0:((class_10868)'+call+').method_68427())')
            s=s.replace('new class_2558(class_2558.class_2559.field_11746,p.toAbsolutePath().toString())',
                        'new class_2558.class_10607(p.toAbsolutePath())')
        if v=='1.21.9':
            s=s.replace('var category="key.category.pixelshop.controls";',
                        'var category=class_304.class_11900.method_74698(class_2960.method_60655("pixelshop","controls"));')
        (package/p.name).write_text(s,encoding='utf8')
    shutil.copy('ports/PortFiles.java',package)
    res=out/'resources'
    shutil.copytree(base/'resources',res)
    config=json.loads((res/'fabric.mod.json').read_text())
    del config['entrypoints']['modmenu']
    config.pop('suggests',None)
    del config['depends']['fabric-api']
    config['depends'].update({'minecraft':families[v],'java':'>=17','fabric-key-binding-api-v1':'*'})
    mixin={'required':True,'package':'dev.pixelshop.mixin','compatibilityLevel':'JAVA_17',
           'client':['Renderer','Client','Hud','Photos'],'injectors':{'defaultRequire':1}}
    (res/'pixelshop.mixins.json').write_text(json.dumps(mixin,indent=2))
    return config,'17'
