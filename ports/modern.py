"""Generate release-specific Java and shader sources from the 26.2 workspace."""
from pathlib import Path
import re
import sys

def spring(s):
    s = s.replace('pass.draw(3,1,0,0)', 'pass.draw(0,3)')
    s = s.replace('.gui.screen()', '.screen').replace('.gui.hud.', '.gui.')
    s = s.replace('.gui.setScreen(', '.setScreen(').replace('.gameRenderer.mainRenderTarget()', '.getMainRenderTarget()')
    s = s.replace('.mainCamera()', '.getMainCamera()')
    s = s.replace('import com.mojang.blaze3d.PrimitiveTopology;', 'import com.mojang.blaze3d.vertex.*;')
    s = s.replace('.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)', '.withVertexFormat(DefaultVertexFormat.EMPTY,VertexFormat.Mode.TRIANGLES)')
    s = re.sub(r'\.withBindGroupLayout\(BindGroupLayout\.builder\(\)(.+?)\.build\(\)\)',r'\1',s)
    s = s.replace('var layout=BindGroupLayout.builder().withSampler("Scene");','var builder=RenderPipeline.builder().withSampler("Scene");')
    s = s.replace(' layout.withSampler',' builder.withSampler').replace('        var builder=RenderPipeline.builder()\n','        builder\n')
    s = s.replace('.withBindGroupLayout(layout.withUniform("Settings", UniformType.UNIFORM_BUFFER).build())','.withUniform("Settings", UniformType.UNIFORM_BUFFER)')
    s = re.sub(r',false,.*?\.getColorTexture\(\)\.getFormat\(\)\);',',false);',s)
    s = s.replace('Optional.empty())) {','java.util.OptionalInt.empty())) {')
    s = re.sub(r'        var out=texture.getPixels\(\).*?texture.upload\(\);','''        var pixels=texture.getPixels();
        int[] data=((DataBufferInt)buffer.getRaster().getDataBuffer()).getData();
        for(int i=0;i<data.length;i++) pixels.setPixel(i%buffer.getWidth(),i/buffer.getWidth(),data[i]);
        texture.upload();''',s,flags=re.S)
    s = s.replace('gui.Hud;', 'gui.Gui;').replace('@Mixin(Hud.class)','@Mixin(Gui.class)')
    s = s.replace('client/gui/Hud;isHidden','client/Options;hideGui')
    s = s.replace('lambda$grab$2','lambda$grab$0').replace('lambda$grab$3','lambda$grab$1')
    return re.sub('Lcom/mojang/blaze3d/systems/GpuSurface;blitFromTexture.*?V"', 'Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V"', s)

def pearl(s, winter):
    s = re.sub(r'\.withSampler\(("[^"]+")\)', r'.withUniform(\1,UniformType.COMBINED_IMAGE_SAMPLER)', s)
    s = s.replace('com.mojang.blaze3d.PrimitiveTopology','com.mojang.renderpearl.api.pipeline.PrimitiveTopology')
    s = s.replace('com.mojang.blaze3d.shaders.UniformType','com.mojang.renderpearl.api.pipeline.UniformType')
    s = s.replace('com.mojang.blaze3d.pipeline.*;', 'com.mojang.blaze3d.pipeline.*;\nimport com.mojang.renderpearl.api.pipeline.*;')
    for sep in ['/', '.']:
        for a,b in [('textures','textures'),('buffers','buffers'),('systems/GpuSurface','device/GpuSurface'),('systems/CommandEncoder','commands/CommandEncoder')]:
            s = s.replace(('com/mojang/blaze3d/'+a).replace('/',sep),('com/mojang/renderpearl/api/'+b).replace('/',sep))
    s = re.sub(r',false,(.*?\.getColorTexture\(\)\.getFormat\(\))\);',r',\1,null);',s)
    subpass = ',pass.activeSubpass()' if winter else ''
    if not winter:
        s = s.replace('RenderPipeline.builder()', 'RenderPipeline.builder().withColorTargetState(ColorTargetState.DEFAULT)')
    s = re.sub(r'pass.setPipeline\((.+?)\);',r'pass.setPipeline(com.mojang.blaze3d.systems.RenderSystem.getCompiledPipeline(\1'+subpass+'));',s)
    s = s.replace('pass.bindTexture(', 'pass.setUniform(')
    s = s.replace('import org.lwjgl.glfw.GLFW;', 'import com.mojang.blaze3d.platform.InputConstants;')
    s = s.replace('GLFW.GLFW_KEY_UNKNOWN','InputConstants.UNKNOWN.getValue()').replace('GLFW.GLFW_KEY_', 'InputConstants.KEY_')
    s = s.replace('KEY_RIGHT_SHIFT','KEY_RSHIFT').replace('KEY_ENTER','KEY_RETURN')
    s = s.replace('(e.modifiers()&2)!=0', 'e.hasControlDown()')
    for num,key in [(256,'ESCAPE'),(257,'RETURN'),(335,'NUMPADENTER'),(259,'BACKSPACE'),(263,'LEFT'),(262,'RIGHT'),(86,'V'),(65,'A')]:
        s = s.replace('e.key()=='+str(num),'e.key()==com.mojang.blaze3d.platform.InputConstants.KEY_'+key)
    s = s.replace('import org.lwjgl.util.tinyfd.TinyFileDialogs;','')
    s = re.sub(r'TinyFileDialogs.tinyfd_selectFolderDialog\(.*?;', 'PortFiles.choose(start,true);',s)
    s = re.sub(r'TinyFileDialogs.tinyfd_openFileDialog\(.*?;', 'PortFiles.choose(Cube.folder,false);',s)
    s = s.replace('net.minecraft.util.Util.getPlatform().openPath(', 'PortFiles.open(')
    if winter:
        s = s.replace('import net.minecraft.client.renderer.texture.DynamicTexture;','')
        s = s.replace('"core/screenquad"','"core/screentriangle"')
        s = re.sub(r'(\.createRenderPass\(\(\)->"[^"]+",)',r'\1net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY,',s)
        s = s.replace('GuiGraphicsExtractor gui,net.minecraft.client.DeltaTracker time,','GuiGraphicsExtractor gui,')
        s = s.replace('super.extractRenderState(g,x,y,t);','super.extractRenderState(g);')
        s = re.sub(r'(extractBackground\(GuiGraphicsExtractor \w+),int x,int y,float t',r'\1',s)
        s = re.sub(r'extractRenderState\(GuiGraphicsExtractor (\w+),int (\w+),int (\w+),float t\) \{',r'extractRenderState(GuiGraphicsExtractor \1) {\n        int \2=\1.mouseX(),\3=\1.mouseY();',s)
    return s

def generate(v,out):
    winter=v.startswith('26.4')
    modern=winter or v.startswith('26.3')
    for p in Path('src/main').rglob('*'):
        if not p.is_file(): continue
        dest=out/p.relative_to('src/main')
        dest.parent.mkdir(exist_ok=True, parents=True)
        if p.suffix=='.java':
            source=p.read_text(encoding='utf8')
            s=pearl(source,winter) if modern else spring(source)
            dest.write_text(s,encoding='utf8')
        elif p.suffix=='.fsh' and modern:
            s=p.read_text().replace('#version 330','#version 330\n#extension GL_ARB_separate_shader_objects : require')
            for field in ['in vec2 texCoord;', 'out vec4 fragColor;']:
                s=s.replace(field,'layout(location = 0) '+field)
            dest.write_text(s)
        else:
            dest.write_bytes(p.read_bytes())
    if modern:
        for name in ['PortFiles']+(['DynamicTexture'] if winter else []):
            src=Path(__file__).parent/(name+'.java')
            (out/'java/dev/pixelshop'/src.name).write_bytes(src.read_bytes())

if __name__=='__main__':
    generate(sys.argv[1],Path(sys.argv[2]))
