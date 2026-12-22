#version 330

uniform sampler2D Scene;
uniform sampler2D InterfaceMask;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 scene=texture(Scene,texCoord);
    float mask=texture(InterfaceMask,vec2(texCoord.x,1.-texCoord.y)).a;
    if(mask<.4) {
        fragColor=scene;
        return;
    }
    vec2 delta=vec2(2.4)/vec2(textureSize(Scene,0));
    vec3 sum=vec3(0.);
    for(int y=-2;y<=2;y++) for(int x=-2;x<=2;x++) {
        float weight=float((3-abs(x))*(3-abs(y)));
        sum+=texture(Scene,texCoord+delta*vec2(x,y)).rgb*weight;
    }
    fragColor=vec4(mix(scene.rgb,sum/81.,smoothstep(.4,.72,mask)),scene.a);
}
