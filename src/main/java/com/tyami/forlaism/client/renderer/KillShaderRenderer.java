package com.tyami.forlaism.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.playdamage.PlayDamageShield;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 撃破演出シェーダー（宇宙化）。
 *
 * <p><b>遊戯者の剣で倒した敵だけ</b>を、バニラの被弾/死亡レンダリングを一切行わず、
 * <b>宇宙（cosmic）シェーダーのシェルとしてのみ</b>描画する。
 *
 * <p>改善点:
 * <ul>
 *   <li><b>point1</b>: 遊戯者の剣で倒していない（殴っただけの）敵は対象外。宇宙を纏わせない。</li>
 *   <li><b>point3</b>: 「倒れたまま永遠に停止」を解消。倒れた姿勢で固定せず、宇宙として描画する。</li>
 *   <li><b>point6</b>: 倒した敵を「宇宙」にする。バニラ描画をキャンセルし、宇宙レイヤーのみで再描画。</li>
 * </ul>
 *
 * <p>再描画の無限再帰を防ぐため、再入ガードを持つ。
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class KillShaderRenderer {

    private static final ThreadLocal<Boolean> RENDERING = ThreadLocal.withInitial(() -> false);

    /** LivingEntity.dead は protected。描画時に一時的に解除するためのリフレクション。 */
    private static final java.lang.reflect.Field DEAD_FIELD;
    static {
        java.lang.reflect.Field f = null;
        try {
            f = LivingEntity.class.getDeclaredField("dead");
            f.setAccessible(true);
        } catch (Throwable ignored) {}
        DEAD_FIELD = f;
    }

    private KillShaderRenderer() {}

    @SubscribeEvent
    public static void onRenderLivingPre(RenderLivingEvent.Pre<LivingEntity, ?> event) {
        LivingEntity entity = event.getEntity();
        if (entity == null) return;
        if (entity.isRemoved()) return;

        // point1 / point6: 遊戯者の剣で倒した敵だけ宇宙化
        if (!PlayDamageShield.isCosmos(entity)) return;
        if (RENDERING.get()) return;             // 再帰防止

        MultiBufferSource source = event.getMultiBufferSource();
        if (source == null) return;

        // バニラ描画（被弾・死亡・倒れた姿勢）をキャンセルし、宇宙のみで描画
        event.setCanceled(true);

        CosmicBladeShader.applyUniforms();

        // 全 RenderType を kill レイヤーへ読み替える
        MultiBufferSource remapped = new MultiBufferSource() {
            @Override
            public VertexConsumer getBuffer(RenderType renderType) {
                return source.getBuffer(CosmicRenderType.KILL);
            }
        };

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        // わずかに大きくしたシェル
        float s = 1.03F;
        poseStack.scale(s, s, s);

        RENDERING.set(true);
        // 遊戯者の剣自身の処理として（干渉遮断を通して）、一時的に「生きている非死亡」状態で描画する
        PlayDamageShield.runAsSelf(() -> {
            boolean prevDead = readDead(entity);
            int prevDeathTime = entity.deathTime;
            int prevHurtTime = entity.hurtTime;
            float prevHealth = entity.getHealth();
            try {
                writeDead(entity, false);   // 死亡ポーズ（倒れた姿勢）を解除
                entity.deathTime = 0;       // 死亡アニメ固定を解除
                entity.hurtTime = 0;        // 被弾点滅を解除
                entity.setHealth(1.0F);     // isDeadOrDying を false に（描画のみ・復元する）

                event.getRenderer().render(
                        entity,
                        entity.getYRot(),
                        event.getPartialTick(),
                        poseStack,
                        remapped,
                        event.getPackedLight()
                );
            } catch (Throwable ignored) {
            } finally {
                writeDead(entity, prevDead);
                entity.deathTime = prevDeathTime;
                entity.hurtTime = prevHurtTime;
                try { entity.setHealth(prevHealth); } catch (Throwable ignored) {}
                poseStack.popPose();
                RENDERING.set(false);
            }
        });
    }

    private static boolean readDead(LivingEntity entity) {
        if (DEAD_FIELD == null) return entity.isDeadOrDying();
        try { return DEAD_FIELD.getBoolean(entity); } catch (Throwable ignored) { return entity.isDeadOrDying(); }
    }

    private static void writeDead(LivingEntity entity, boolean value) {
        if (DEAD_FIELD == null) return;
        try { DEAD_FIELD.setBoolean(entity, value); } catch (Throwable ignored) {}
    }
}
