package com.tyami.forlaism.animation;

import com.tyami.watelib.animation.AnimationEasing;
import com.tyami.watelib.animation.AnimationClip;
import com.tyami.watelib.animation.AnimationPart;
import com.tyami.watelib.animation.AnimationRegistry;
import com.tyami.watelib.animation.AnimationTransform;

/**
 * 黄昏れ廻る月夜の短剣のためのアニメーション定義。
 * WaveTextLib 1.0.5 のキーフレームアニメーションAPIを利用して
 * 双剣の構え・連撃・チャージ・全方位乱舞を表現する。
 */
public final class TwilightDaggerAnimations {

    public static final String ID_STANCE = "forlaism:twilight_dual_stance";
    public static final String ID_SLASH = "forlaism:twilight_dual_slash";
    public static final String ID_CHARGE = "forlaism:twilight_charge_stance";
    public static final String ID_BURST = "forlaism:twilight_burst_attack";

    public static AnimationClip DUAL_STANCE;
    public static AnimationClip DUAL_SLASH;
    public static AnimationClip CHARGE_STANCE;
    public static AnimationClip BURST_ATTACK;

    private static boolean registered = false;

    public static synchronized void init() {
        if (registered) return;
        registered = true;

        // 1. 双剣の待機姿勢 (ループ)
        DUAL_STANCE = AnimationClip.builder(20f).loop(true)
                .keyframe(AnimationPart.BODY, 0f, new AnimationTransform(0, 0, 0, 0, (float) Math.toRadians(-8), 0))
                .keyframe(AnimationPart.BODY, 10f, new AnimationTransform(0, -0.3f, 0, (float) Math.toRadians(2), (float) Math.toRadians(-8), 0), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.BODY, 20f, new AnimationTransform(0, 0, 0, 0, (float) Math.toRadians(-8), 0), AnimationEasing.SMOOTH)

                // 右腕: 斜め前に構え
                .keyframe(AnimationPart.RIGHT_ARM, 0f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-35), (float) Math.toRadians(-15), (float) Math.toRadians(12)))
                .keyframe(AnimationPart.RIGHT_ARM, 10f, new AnimationTransform(0, -0.2f, 0, (float) Math.toRadians(-38), (float) Math.toRadians(-15), (float) Math.toRadians(14)), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.RIGHT_ARM, 20f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-35), (float) Math.toRadians(-15), (float) Math.toRadians(12)), AnimationEasing.SMOOTH)

                // 左腕: 対称に斜め前に構え (双剣スタイル)
                .keyframe(AnimationPart.LEFT_ARM, 0f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-35), (float) Math.toRadians(15), (float) Math.toRadians(-12)))
                .keyframe(AnimationPart.LEFT_ARM, 10f, new AnimationTransform(0, -0.2f, 0, (float) Math.toRadians(-38), (float) Math.toRadians(15), (float) Math.toRadians(-14)), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.LEFT_ARM, 20f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-35), (float) Math.toRadians(15), (float) Math.toRadians(-12)), AnimationEasing.SMOOTH)
                .build();

        // 2. 双剣連続斬撃モーション (高速連撃)
        DUAL_SLASH = AnimationClip.builder(8f).loop(false)
                .keyframe(AnimationPart.BODY, 0f, AnimationTransform.IDENTITY)
                .keyframe(AnimationPart.BODY, 2f, new AnimationTransform(0, 0, 0, 0, (float) Math.toRadians(20), 0))
                .keyframe(AnimationPart.BODY, 5f, new AnimationTransform(0, 0, 0, 0, (float) Math.toRadians(-20), 0), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.BODY, 8f, AnimationTransform.IDENTITY, AnimationEasing.EASE_OUT)

                // 右腕: 斬り下ろし
                .keyframe(AnimationPart.RIGHT_ARM, 0f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-70), (float) Math.toRadians(-20), (float) Math.toRadians(25)))
                .keyframe(AnimationPart.RIGHT_ARM, 3f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(55), (float) Math.toRadians(20), (float) Math.toRadians(10)), AnimationEasing.EASE_OUT)
                .keyframe(AnimationPart.RIGHT_ARM, 8f, AnimationTransform.IDENTITY, AnimationEasing.SMOOTH)

                // 左腕: 追撃の斬り上げ
                .keyframe(AnimationPart.LEFT_ARM, 0f, AnimationTransform.IDENTITY)
                .keyframe(AnimationPart.LEFT_ARM, 2f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(30), (float) Math.toRadians(-15), (float) Math.toRadians(-10)))
                .keyframe(AnimationPart.LEFT_ARM, 5f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-80), (float) Math.toRadians(25), (float) Math.toRadians(-30)), AnimationEasing.EASE_OUT)
                .keyframe(AnimationPart.LEFT_ARM, 8f, AnimationTransform.IDENTITY, AnimationEasing.SMOOTH)
                .build();

        // 3. チャージ姿勢 (クロスガード)
        CHARGE_STANCE = AnimationClip.builder(20f).loop(true)
                .keyframe(AnimationPart.BODY, 0f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(8), 0, 0))
                .keyframe(AnimationPart.BODY, 10f, new AnimationTransform(0, -0.4f, 0, (float) Math.toRadians(12), 0, 0), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.BODY, 20f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(8), 0, 0), AnimationEasing.SMOOTH)

                .keyframe(AnimationPart.RIGHT_ARM, 0f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-55), (float) Math.toRadians(35), (float) Math.toRadians(20)))
                .keyframe(AnimationPart.RIGHT_ARM, 10f, new AnimationTransform(0, -0.3f, 0, (float) Math.toRadians(-60), (float) Math.toRadians(38), (float) Math.toRadians(22)), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.RIGHT_ARM, 20f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-55), (float) Math.toRadians(35), (float) Math.toRadians(20)), AnimationEasing.SMOOTH)

                .keyframe(AnimationPart.LEFT_ARM, 0f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-55), (float) Math.toRadians(-35), (float) Math.toRadians(-20)))
                .keyframe(AnimationPart.LEFT_ARM, 10f, new AnimationTransform(0, -0.3f, 0, (float) Math.toRadians(-60), (float) Math.toRadians(-38), (float) Math.toRadians(-22)), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.LEFT_ARM, 20f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-55), (float) Math.toRadians(-35), (float) Math.toRadians(-20)), AnimationEasing.SMOOTH)
                .build();

        // 4. 大回転双剣乱舞 (特殊能力発動時)
        BURST_ATTACK = AnimationClip.builder(16f).loop(false)
                // 胴体 360度回転
                .keyframe(AnimationPart.BODY, 0f, new AnimationTransform(0, 0, 0, 0, 0, 0))
                .keyframe(AnimationPart.BODY, 4f, new AnimationTransform(0, -1f, 0, 0, (float) (Math.PI * 0.5), 0), AnimationEasing.LINEAR)
                .keyframe(AnimationPart.BODY, 8f, new AnimationTransform(0, -1.5f, 0, 0, (float) Math.PI, 0), AnimationEasing.LINEAR)
                .keyframe(AnimationPart.BODY, 12f, new AnimationTransform(0, -1f, 0, 0, (float) (Math.PI * 1.5), 0), AnimationEasing.LINEAR)
                .keyframe(AnimationPart.BODY, 16f, new AnimationTransform(0, 0, 0, 0, (float) (Math.PI * 2.0), 0), AnimationEasing.EASE_OUT)

                // 両腕を水平に展開して薙ぎ払い
                .keyframe(AnimationPart.RIGHT_ARM, 0f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-85), 0, (float) Math.toRadians(45)))
                .keyframe(AnimationPart.RIGHT_ARM, 8f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-85), 0, (float) Math.toRadians(75)), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.RIGHT_ARM, 16f, AnimationTransform.IDENTITY, AnimationEasing.EASE_OUT)

                .keyframe(AnimationPart.LEFT_ARM, 0f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-85), 0, (float) Math.toRadians(-45)))
                .keyframe(AnimationPart.LEFT_ARM, 8f, new AnimationTransform(0, 0, 0, (float) Math.toRadians(-85), 0, (float) Math.toRadians(-75)), AnimationEasing.SMOOTH)
                .keyframe(AnimationPart.LEFT_ARM, 16f, AnimationTransform.IDENTITY, AnimationEasing.EASE_OUT)
                .build();

        AnimationRegistry.register(ID_STANCE, DUAL_STANCE);
        AnimationRegistry.register(ID_SLASH, DUAL_SLASH);
        AnimationRegistry.register(ID_CHARGE, CHARGE_STANCE);
        AnimationRegistry.register(ID_BURST, BURST_ATTACK);
    }
}
