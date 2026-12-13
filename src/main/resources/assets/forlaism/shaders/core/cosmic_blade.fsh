#version 150

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 worldPos;

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float EffectTime;

out vec4 fragColor;

// ハッシュ関数
float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// 2Dパーリン風ノイズ
float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

// フラクタル・ブラウン運動 (FBM) による星雲（Nebula）
float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    mat2 rot = mat2(cos(0.5), sin(0.5), -sin(0.5), cos(0.5));
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = rot * p * 2.0 + vec2(100.0);
        a *= 0.5;
    }
    return v;
}

// 星空レイヤー
float stars(vec2 p, float density) {
    vec2 id = floor(p * density);
    vec2 gv = fract(p * density) - 0.5;
    float n = hash21(id);
    if (n > 0.85) {
        float size = (n - 0.85) * 6.0;
        float d = length(gv);
        float blink = 0.6 + 0.4 * sin(EffectTime * 3.0 + n * 6.28);
        return smoothstep(size * 0.15, 0.0, d) * blink;
    }
    return 0.0;
}

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    // 剣のテクスチャの透明部分は完全に破棄（剣の刃・輪郭にのみ宇宙を描画）
    if (tex.a < 0.1) discard;

    float t = EffectTime * 0.25;

    // 宇宙空間座標（テクスチャUVと空間位置のブレンド）
    vec2 spaceUV = texCoord0 * 3.0 + vec2(worldPos.x + worldPos.y, worldPos.z) * 0.5;
    spaceUV += vec2(t * 0.2, t * 0.1);

    // 1. 深淵の背景（ダークブルー / ディープパープル / コズミックブラック）
    vec3 spaceColor = vec3(0.03, 0.02, 0.08);

    // 2. 星雲 (Nebula)
    float n1 = fbm(spaceUV * 1.5 + vec2(t * 0.3, -t * 0.15));
    float n2 = fbm(spaceUV * 2.5 - vec2(t * 0.2, t * 0.25));

    vec3 nebulaPurple = vec3(0.45, 0.12, 0.75) * n1;
    vec3 nebulaCyan = vec3(0.10, 0.35, 0.65) * n2;
    vec3 nebulaPink = vec3(0.70, 0.20, 0.55) * pow(n1 * n2, 1.5) * 2.0;

    spaceColor += nebulaPurple + nebulaCyan + nebulaPink;

    // 3. 多層の瞬く星々 (Stars)
    float s1 = stars(spaceUV + vec2(t * 0.05), 18.0);
    float s2 = stars(spaceUV * 1.8 - vec2(t * 0.08), 28.0);
    float s3 = stars(spaceUV * 3.0 + vec2(t * 0.12), 45.0);

    vec3 starColor = vec3(0.9, 0.95, 1.0) * (s1 * 1.5 + s2 * 1.2 + s3 * 0.9);
    spaceColor += starColor;

    // 4. 剣の元のテクスチャ（陰影・エッジ）との合成
    // テクスチャのディテールを生かしつつ、宇宙の光を放つ
    vec3 finalColor = mix(tex.rgb * 0.5, spaceColor, 0.85);

    // 刃の縁がわずかに青白く発光
    finalColor += vec3(0.15, 0.2, 0.4) * (1.0 - tex.r);

    float alpha = tex.a * vertexColor.a * ColorModulator.a;
    fragColor = vec4(finalColor * vertexColor.rgb * ColorModulator.rgb, alpha);
}
