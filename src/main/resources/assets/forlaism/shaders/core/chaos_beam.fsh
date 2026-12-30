#version 150

uniform vec4 ColorModulator;
uniform float EffectTime;
uniform float EffectAlpha;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    float u = texCoord0.x;
    float v = texCoord0.y;

    // 中心からの距離
    float edgeDist = abs(u - 0.5) * 2.0;
    float radialFade = clamp(1.0 - edgeDist * edgeDist, 0.0, 1.0);

    // 螺旋＆グリッチノイズで黒と白が激しく入り乱れる異常感を作る
    float wave1 = sin(v * 28.0 - EffectTime * 22.0 + sin(u * 14.0 + EffectTime * 15.0) * 2.5);
    float wave2 = cos(v * 47.0 + EffectTime * 31.0 - u * 18.0);
    vec2 cell = vec2(floor(u * 18.0), floor(v * 40.0 - EffectTime * 35.0));
    float glitch = hash21(cell);

    float pattern = wave1 * 0.5 + wave2 * 0.35 + (glitch - 0.5) * 1.1;
    // パキッと二値に近い境界で白と黒が反転・混在する
    float bw = smoothstep(-0.12, 0.12, pattern);

    // 中心付近も白黒が激しく明滅、縁にわずかな赤紫の異常ノイズ
    vec3 pureBlack = vec3(0.02, 0.01, 0.04);
    vec3 pureWhite = vec3(1.0, 0.98, 1.0);
    vec3 col = mix(pureBlack, pureWhite, bw);

    // グリッチの瞬間にわずかに赤紫を混ぜて異質感を強調
    if (glitch > 0.88) {
        col = mix(col, vec3(0.85, 0.1, 0.35), 0.45);
    }

    float alpha = radialFade * EffectAlpha * vertexColor.a;
    if (alpha < 0.02) discard;

    fragColor = vec4(col, alpha) * ColorModulator;
}
