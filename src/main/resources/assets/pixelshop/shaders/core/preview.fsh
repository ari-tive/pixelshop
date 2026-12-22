#version 330

uniform sampler2D Scene;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 stepSize = vec2(1.6) / vec2(textureSize(Scene,0));
    vec3 sum = vec3(0.);
    for (int i=-1;i<=1;i++) for (int j=-1;j<=1;j++) {
        float weight = (i==0 ? 2. : 1.) * (j==0 ? 2. : 1.);
        sum += weight * texture(Scene,texCoord+vec2(i,j)*stepSize).rgb;
    }
    fragColor=vec4(sum/16.,1.);
}
