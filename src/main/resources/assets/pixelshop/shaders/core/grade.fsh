#version 330

uniform sampler2D Scene;
layout(std140) uniform Settings {
    vec4 controls[40];
    vec4 enabled;
    vec4 region;
    vec4 fx[6];
};
in vec2 texCoord;
out vec4 fragColor;

float v(int i) { return controls[i / 4][i % 4]; }
vec3 triple(int i) { return vec3(v(i), v(i+1), v(i+2)); }
float luma(vec3 c) { return dot(c, vec3(.2126,.7152,.0722)); }
vec3 spectrum(float h) {
    return clamp(abs(fract(h + vec3(0.,2./3.,1./3.))*6.-3.)-1.,0.,1.);
}
vec3 tone(int i) {
    vec3 t = spectrum(v(i)/360.);
    return (t-luma(t))*v(i+1)*.004 + v(i+2)*.003;
}
float curve(float x, int i) {
    vec3 d = (triple(i)-vec3(64.,128.,192.))/255.;
    return x + dot(d, max(vec3(0.),1.-abs(x*4.-vec3(1.,2.,3.))));
}
vec3 selective(vec3 c, int i, float w) {
    vec3 shift=(triple(i)+v(i+3))*.005*w;
    return v(152)>0. ? shift*(1.-clamp(c,0.,1.)) : shift;
}
vec3 grade(vec3 c) {
#ifdef SATURATION_ONLY
    return mix(vec3(luma(c)),c,v(11)*.01);
#else
#ifndef BASIC_GRADE
    vec2 px = 1./vec2(textureSize(Scene,0));
    for (int i=0;i<2;i++) {
        float strength=v(63+i);
        if (strength!=0.) {
            vec2 r=px*(i==0 ? 5. : 1.);
            vec3 blur=texture(Scene,texCoord+vec2(r.x,0)).rgb+texture(Scene,texCoord-vec2(r.x,0)).rgb
                     +texture(Scene,texCoord+vec2(0,r.y)).rgb+texture(Scene,texCoord-vec2(0,r.y)).rgb;
            c+=(c-.25*blur)*strength*.008;
        }
    }
#endif
    c*=vec3(1.+v(8)*.003,1.-v(9)*.003,1.-v(8)*.003)*exp2(v(0)/220.);
    float y=luma(c);
    float s=1.-smoothstep(.0,.60,y), h=smoothstep(.4,1.,y);
    c+=.003*(v(1)+s*v(4)+h*v(3)+s*s*v(6)+h*h*v(5))+.001*v(7);
    c=(c-.5)*(1.+v(2)*.009+v(65)*.004)+.5;
    c=clamp((255.*c-v(14))/(v(15)-v(14)),0.,1.);
    if(v(16)!=100.) c=pow(c,vec3(100./v(16)));
    c=mix(vec3(v(17)),vec3(v(18)),c)/255.;
#ifndef BASIC_GRADE
    if(enabled.y>0.) c=vec3(curve(curve(c.r,70),73),curve(curve(c.g,70),76),curve(curve(c.b,70),79));
    c=vec3(dot(c,triple(91)),dot(c,triple(94)),dot(c,triple(97)))*.01;
    c+=(s*triple(82)+(1.-s-h)*triple(85)+h*triple(88))*.003;
#endif

    float hi=max(c.r,max(c.g,c.b)), lo=min(c.r,min(c.g,c.b)), chroma=hi-lo;
#ifndef BASIC_GRADE
    if (enabled.x>0. && chroma>.00001) {
        float hue=(hi==c.r ? (c.g-c.b)/chroma : hi==c.g ? 2.+(c.b-c.r)/chroma : 4.+(c.r-c.g)/chroma)/6.;
        const float centers[8]=float[8](0.,30.,60.,120.,180.,240.,270.,315.);
        vec3 adj=vec3(0.);
        float total=0.;
        for (int i=0;i<8;i++) {
            float w=1.-smoothstep(0., i==1 ? 31. : 48.,abs(fract(hue-centers[i]/360.+.5)-.5)*360.);
            adj+=w*triple(33+3*i);
            total+=w;
        }
        adj/=max(total,.001);
        float point=1.-smoothstep(0.,v(157),abs(fract(hue-v(156)/360.+.5)-.5)*360.);
        adj.xy+=point*vec2(v(158),v(159));
        vec3 rgb=spectrum(hue+(v(12)+adj.x*.45)/360.);
        c=lo+chroma*rgb;
        c+=(c-luma(c))*adj.y*.01+adj.z*.005*chroma;
    }
#endif
    c+=v(13)*.005;
#ifndef BASIC_GRADE
    if(v(136)>0.) {
        vec3 prim=max(vec3(0.),c-max(c.gbr,c.brg));
        vec3 sec=max(vec3(0.),min(c,c.gbr)-c.brg);
        float gray=luma(c)+.01*(dot(prim,vec3(v(137),v(139),v(141)))+dot(sec,vec3(v(138),v(140),v(142))));
        c=mix(c,vec3(gray),v(136)*.01);
    }
#endif
    c=mix(vec3(luma(c)),c,v(11)*.01*(1.+v(10)*.01*(1.-clamp(chroma,0.,1.))));
    if(enabled.w>0.) {
        y=luma(c)+v(31)*.003;
        float spread=.10+v(32)*.003;
        s=1.-smoothstep(.27-spread,.27+spread,y);
        h=smoothstep(.73-spread,.73+spread,y);
        c+=tone(28)+tone(19)*s+tone(22)*(1.-s-h)+tone(25)*h;
    }
    if(v(57)>0.) {
        vec3 tint=triple(58)/255.;
        if(v(61)>0.) tint*=luma(c)/max(.001,luma(tint));
        c=mix(c,tint,v(57)*.01);
    }

#ifndef BASIC_GRADE
    if(enabled.z>0.) {
        vec3 low=min(c.rgb,c.gbr), high=max(c.rgb,c.gbr);
        vec3 primary=max(vec3(0.),c-high.yzx);
        vec3 secondary=max(vec3(0.),low-c.brg);
        y=clamp(luma(c),0.,1.);
        c-=selective(c,100,primary.r)+selective(c,104,secondary.r)+selective(c,108,primary.g)
           +selective(c,112,secondary.g)+selective(c,116,primary.b)+selective(c,120,secondary.b)
           +selective(c,124,y*y)+selective(c,128,4.*y*(1.-y))+selective(c,132,(1.-y)*(1.-y));
    }
    c=mix(c,mix(triple(144),triple(147),clamp(luma(c),0.,1.))/255.,v(143)*.01);
    vec3 colorize=spectrum(v(150)/360.);
    c=mix(c,luma(c)*colorize/max(.01,luma(colorize)),v(151)*.01);
    c=mix(c,1.-c,v(67)*.01);
    if(v(68)>=2.) c=round(c*(v(68)-1.))/(v(68)-1.);
    if(v(69)>0.) c=vec3(step(v(69)/255.,luma(c)));
    vec2 uv=region.xy+texCoord*region.zw;
    float start=v(154)*.0036;
    c+=smoothstep(start,start+.0053*v(155),length(uv-.5))*v(62)*.005;
    vec2 grainUV=floor(uv*vec2(textureSize(Scene,0))/region.zw/v(153));
    if(v(66)>0.) c+=(fract(sin(dot(grainUV,vec2(12.9898,78.233)))*43758.5453)-.5)*v(66)*.002;
#endif
    return c;
#endif
}
#ifdef PROFESSIONAL
uniform sampler2D CubeMap;
uniform sampler2D Depth;
float f(int i) { return fx[i/4][i%4]; }
float randomAt(vec2 p) { return fract(sin(dot(p,vec2(16.717,67.13)))*17531.7); }
vec3 lookup(vec3 c) {
    float n=f(23);
    vec3 q=clamp(c,0.,1.)*(n-1.);
    vec2 uv=(q.xy+vec2(.5,.5+floor(q.z)*n))/vec2(n,n*n);
    return mix(texture(CubeMap,uv).rgb,texture(CubeMap,uv+vec2(0.,1./n)).rgb,fract(q.z));
}
vec3 professional(vec3 src) {
    vec2 uv=region.xy+texCoord*region.zw;
    if(f(21)>0. && uv.x<f(21)*.01) return src;
    float y=luma(src);
    float weight=f(0)*.01;
    if(f(1)>0.) weight*=1.-smoothstep(f(1)*.005,f(1)*.0174,distance(src,vec3(f(2),f(3),f(4))/255.));
    if(f(5)>0.) weight*=smoothstep(f(5)*.01-.03,f(5)*.01,y);
    if(f(6)<100.) weight*=1.-smoothstep(f(6)*.01,f(6)*.01+.03,y);
    vec2 p=texCoord,px=1./vec2(textureSize(Scene,0)),d=uv-.5;
    vec3 c=src;
    if(f(13)>0.) {
        p+=d*dot(d,d)*f(13)*.004;
        c=texture(Scene,p).rgb;
    }
    if(f(9)>0.) {
        c.r=texture(Scene,p+d*px*f(9)*.12).r;
        c.b=texture(Scene,p-d*px*f(9)*.12).b;
    }
    if(f(8)+f(12)+f(14)+f(15)>0.) {
        vec3 blur=vec3(0.);
        float radius=f(8)+f(12)+f(15)>0.?5.:1.;
        for(int i=0;i<8;i++) {
            float a=float(i)*.785398;
            blur+=texture(Scene,p+vec2(cos(a),sin(a))*px*radius).rgb*.125;
        }
        if(f(15)>0.) {
            float depth=.05/max(.00001,1.-texture(Depth,p).r);
            c=mix(c,blur,smoothstep(0.,max(1.,f(16)),abs(depth-f(16)))*f(15)*.01);
        }
        c+=(c-blur)*f(14)*.009;
        c+=max(blur-.55,vec3(0.))*f(8)*.016+vec3(1.,.23,.08)*max(0.,luma(blur)-y)*f(12)*.012;
    }
    c=grade(c);
    if(f(23)>0.) c=lookup(c);
    if(f(18)>0.) c=mix(c,mix(spectrum(f(19)/360.)*.25,.25+.75*spectrum(f(20)/360.),clamp(luma(c),0.,1.)),f(18)*.01);
    vec2 pixel=floor(uv/px/region.zw);
    if(f(10)>0.) c+=step(1.-f(10)*.0002,randomAt(vec2(pixel.x,0.)))*.25;
    if(f(11)>0.) c+=step(1.-f(11)*.0001,randomAt(floor(pixel*.5)))*.4;
    if(f(17)>0.) c+=(randomAt(pixel)-.5)*f(17)/12750.;
    if(f(22)>0. && abs(d.y)>.5-f(22)*.002) c=vec3(0.);
    c=mix(src,c,weight);
    if(f(7)>0.) {
        if(max(c.r,max(c.g,c.b))>=.999) return vec3(1.,0.,0.);
        if(max(c.r,max(c.g,c.b))<.004) return vec3(0.,.2,1.);
    }
    return c;
}
#endif
#ifdef LOOKUP
uniform sampler2D Baked;
#endif
void main() {
    vec4 src=texture(Scene,texCoord);
#ifdef BAKE
    vec2 cell=floor(texCoord*vec2(32.,1024.));
    fragColor=vec4(grade(vec3(cell.x,mod(cell.y,32.),floor(cell.y/32.))/31.),1.);
#elif defined(LOOKUP)
    vec3 q=clamp(src.rgb,0.,1.)*31.;
    vec2 uv=(q.xy+vec2(.5,.5+floor(q.z)*32.))/vec2(32.,1024.);
    fragColor=vec4(mix(texture(Baked,uv).rgb,texture(Baked,uv+vec2(0.,1./32.)).rgb,fract(q.z)),src.a);
#elif defined(PROFESSIONAL)
    fragColor=vec4(professional(src.rgb),src.a);
#else
    fragColor=vec4(grade(src.rgb),src.a);
#endif
}
