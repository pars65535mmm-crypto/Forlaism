#version 150

uniform sampler2D DiffuseSampler;
uniform vec4 ColorModulate;

in vec2 texCoord;

out vec4 fragColor;

void main(){
    vec4 color = texture(DiffuseSampler, texCoord) * ColorModulate;
    float luma = dot(color.rgb, vec3(0.299, 0.587, 0.114));
    float bw = luma > 0.5 ? 1.0 : 0.0;
    fragColor = vec4(bw, bw, bw, 1.0);
}
