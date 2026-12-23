package dev.pixelshop;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.lwjgl.opengl.GL33C.*;

final class Pass {
    private static final String VERTEX="""
        #version 330
        out vec2 texCoord;
        uniform int Flip;
        void main(){
            vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);
            gl_Position=vec4(2.*p-1.,0.,1.);
            texCoord=vec2(p.x,Flip==0?p.y:1.-p.y);
        }
        """;
    private final Map<String,Integer> programs=new HashMap<>();
    private final int[] defaults=Grade.controls.stream().mapToInt(Grade.Control::start).toArray();
    private final float[] data=new float[192];
    private int vao,fbo;
    private RenderTarget scratch,table;
    private int[] baked;
    private String label="Bypass";
    String label(){return label;}
    private int shader(int type,String source) {
        int id=glCreateShader(type);
        glShaderSource(id,source);
        glCompileShader(id);
        if(glGetShaderi(id,GL_COMPILE_STATUS)==0) throw new IllegalStateException(glGetShaderInfoLog(id));
        return id;
    }
    private int program(String name) {
        return programs.computeIfAbsent(name,n->{
            String[] parts=n.split(":");
            String path="/assets/pixelshop/shaders/core/"+parts[0]+".fsh";
            try(var stream=Pass.class.getResourceAsStream(path)) {
                String source=new String(Objects.requireNonNull(stream).readAllBytes(),StandardCharsets.UTF_8).replace("\r","");
                String define=parts.length>1?"#define "+parts[1]+"\n":"";
                source=source.replace("#version 330","#version 330\n"+define)
                    .replace("layout(std140) uniform Settings {","")
                    .replace("vec4 fx[6];\n};","vec4 fx[6];")
                    .replace("vec4 controls[40];","uniform vec4 controls[40];")
                    .replace("vec4 enabled;","uniform vec4 enabled;")
                    .replace("vec4 region;","uniform vec4 region;")
                    .replace("vec4 fx[6];","uniform vec4 fx[6];");
                int v=shader(GL_VERTEX_SHADER,VERTEX),f=shader(GL_FRAGMENT_SHADER,source.replace("\r",""));
                int id=glCreateProgram();
                glAttachShader(id,v);glAttachShader(id,f);glLinkProgram(id);
                glDeleteShader(v);glDeleteShader(f);
                if(glGetProgrami(id,GL_LINK_STATUS)==0) throw new IllegalStateException(glGetProgramInfoLog(id));
                return id;
            } catch(IOException ex){throw new IllegalStateException(ex);}
        });
    }
    void target(RenderTarget t) {
        if(fbo==0) fbo=glGenFramebuffers();
        glBindFramebuffer(GL_FRAMEBUFFER,fbo);
        glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,t.id,0);
        glViewport(0,0,t.width,t.height);
    }
    private void bind(int id,String name,int unit,int texture) {
        glActiveTexture(GL_TEXTURE0+unit);
        glBindTexture(GL_TEXTURE_2D,texture);
        glUniform1i(glGetUniformLocation(id,name),unit);
    }
    void draw(RenderTarget dst,int texture,String name,boolean flip,int extra,int x,int y,int w,int h) {
        target(dst);
        glViewport(x,y,w,h);
        if(vao==0) vao=glGenVertexArrays();
        glBindVertexArray(vao);
        int id=program(name);
        glUseProgram(id);
        glUniform1i(glGetUniformLocation(id,"Flip"),flip?1:0);
        bind(id,"Scene",0,texture);
        if(name.equals("glass")) bind(id,"InterfaceMask",1,extra);
        if(name.startsWith("grade")) {
            glUniform4fv(glGetUniformLocation(id,"controls"),Arrays.copyOf(data,160));
            glUniform4f(glGetUniformLocation(id,"enabled"),data[160],data[161],data[162],data[163]);
            glUniform4f(glGetUniformLocation(id,"region"),data[164],data[165],data[166],data[167]);
            glUniform4fv(glGetUniformLocation(id,"fx"),Arrays.copyOfRange(data,168,192));
            bind(id,"CubeMap",1,extra);
            bind(id,"Baked",1,extra);
            bind(id,"Depth",2,dst.depth==0?texture:dst.depth);
        }
        glDrawArrays(GL_TRIANGLES,0,3);
    }
    void blit(RenderTarget t,int id,String name,boolean flip) {
        draw(t,id,name,flip,0,0,0,t.width,t.height);
    }
    private int copy(RenderTarget t) {
        if(scratch==null || scratch.width!=t.width || scratch.height!=t.height) {
            if(scratch!=null) scratch.close();
            scratch=new RenderTarget(t.width,t.height);
        }
        target(t);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D,scratch.id);
        glCopyTexSubImage2D(GL_TEXTURE_2D,0,0,0,0,0,t.width,t.height);
        return scratch.id;
    }
    void frost(RenderTarget t,int mask) {
        draw(t,copy(t),"glass",false,mask,0,0,t.width,t.height);
    }
    private boolean changed(int[] v,int a,int b){return !Arrays.equals(v,a,b,defaults,a,b);}
    void apply(RenderTarget t,Grade g,float x,float y,float w,float h) {
        int[] v=g.values,fx=g.options.pro()?g.fx.clone():Effects.defaults.clone();
        if(g.options.pro()&&!g.lut.isEmpty()) {
            try {Cube.load(g.lut);fx[23]=Cube.size;} catch(Exception ignored){fx[23]=0;}
        }
        if(g.options.fast() || g.options.adaptive && Pixelshop.fps<30) {
            if(!Pixelshop.capturing()) fx[8]=fx[12]=fx[15]=0;
        }
        if(t.depth==0) fx[15]=0;
        if(Pixelshop.capturing()) fx[7]=fx[21]=fx[13]=0;
        boolean pro=!Arrays.equals(fx,Effects.defaults);
        if(fx[0]==0 || (!pro && Arrays.equals(v,defaults))){label="Bypass";return;}
        for(int i=0;i<160;i++) data[i]=v[i];
        data[160]=changed(v,12,13)||changed(v,33,57)||changed(v,158,160)?1:0;
        data[161]=changed(v,70,82)?1:0;
        data[162]=changed(v,100,136)?1:0;
        data[163]=changed(v,19,31)?1:0;
        data[164]=x;data[165]=y;data[166]=w;data[167]=h;
        for(int i=0;i<24;i++) data[168+i]=fx[i];
        int src=copy(t),aux=fx[23]>0?Cube.texture.id:src;
        String shader=pro?"grade:PROFESSIONAL":"grade";
        if(!pro && !changed(v,0,11) && !changed(v,12,160)) shader="grade:SATURATION_ONLY";
        else if(!pro && (g.options.fast() || g.options.pro()&&g.options.bake) && !Pixelshop.capturing()
                && !changed(v,62,65)&&!changed(v,66,67)&&!changed(v,68,70)) {
            if(table==null) table=new RenderTarget(32,1024);
            if(!Arrays.equals(baked,v)) {
                blit(table,src,"grade:BAKE",false);
                baked=v.clone();
            }
            shader="grade:LOOKUP";aux=table.id;
        }
        label=shader.substring(shader.indexOf(':')+1);
        draw(t,src,shader,false,aux,0,0,t.width,t.height);
    }
}
