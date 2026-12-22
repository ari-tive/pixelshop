#version 330
uniform sampler2D Scene;
in vec2 texCoord;
out vec4 fragColor;
void main() {
    fragColor=texture(Scene,vec2(texCoord.x,1.-texCoord.y));
}
