#version 150

uniform vec4 ColorModulator;
uniform float EffectTime;
uniform float EffectAlpha;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 worldPosLocal;

out vec4 fragColor;

vec3 hsv2rgb(vec3 c) {
    vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
    vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
    return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
}

void main() {
    // 縦方向と時間に応じて滑らかに七色が流れる
    float hue = fract(texCoord0.y * 1.35 + texCoord0.x * 0.25 - EffectTime * 1.8);
    vec3 rainbow = hsv2rgb(vec3(hue, 0.92, 1.0));

    // UV.x = 0.5 を中心としたコア発光（外側に向かって柔らかくフェード）
    float edgeDist = abs(texCoord0.x - 0.5) * 2.0;
    float core = exp(-edgeDist * edgeDist * 3.5);
    float glow = clamp(1.0 - edgeDist, 0.0, 1.0);

    vec3 finalRgb = mix(rainbow, vec3(1.0), core * 0.65) * vertexColor.rgb;
    float alpha = vertexColor.a * EffectAlpha * clamp(glow * 1.15, 0.0, 1.0);

    if (alpha < 0.01) discard;
    fragColor = vec4(finalRgb, alpha) * ColorModulator;
}
