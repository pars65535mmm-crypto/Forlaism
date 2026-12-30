package com.tyami.forlaism.magusevoker;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.tyami.watelib.text.AnimatedText;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Random;

/**
 * 「アポスタシア」（非Entityボス）のワールド直接描画および WaveTextLib ボスバーHUD描画。
 */
public final class MagusClientRenderer {

    private static final ResourceLocation EVOKER_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/illager/evoker.png");
    private static final ResourceLocation WITCH_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/witch.png");
    private static final ResourceLocation FANGS_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/illager/evoker_fangs.png");
    private static final ResourceLocation BOOK_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/enchanting_table_book.png");

    private static final ItemStack AXE_STACK = new ItemStack(Items.NETHERITE_AXE);
    private static final ItemStack SWORD_STACK = new ItemStack(Items.NETHERITE_SWORD);
    private static final ItemStack BOOK_ITEM_STACK = new ItemStack(Items.ENCHANTED_BOOK);
    private static final ItemStack BOW_STACK = new ItemStack(Items.BOW);
    private static final ItemStack FIREBALL_STACK = new ItemStack(Items.FIRE_CHARGE);
    private static final ItemStack SKULL_STACK = new ItemStack(Items.WITHER_SKELETON_SKULL);
    private static final ItemStack ARROW_STACK = new ItemStack(Items.ARROW);

    /** WaveTextLib による赤黒・黄・白の神聖グラデーションボス名 */
    private static final AnimatedText TITLE_FORM1 = AnimatedText.of(MagusEvokerState.BOSS_NAME_FORM1)
            .dynamicGradient(0.8F, 0.22F, 0x220000, 0xAA1111, 0xFFE066, 0xFFFFFF, 0xFFE066, 0xAA1111)
            .wave(0.9F, 2.2F, 0.25F);

    private static final AnimatedText TITLE_FORM2 = AnimatedText.of(MagusEvokerState.BOSS_NAME_FORM2)
            .dynamicGradient(1.0F, 0.22F, 0x1A0000, 0xBB0000, 0xFFD966, 0xFFFFFF, 0xFFD966, 0xBB0000)
            .wave(1.1F, 2.6F, 0.28F);

    private static final AnimatedText TITLE_FORM3 = AnimatedText.of(MagusEvokerState.BOSS_NAME_FORM3)
            .dynamicGradient(1.15F, 0.24F, 0x100018, 0x880022, 0xFFD966, 0xFFFFFF, 0xFFD966, 0x440066)
            .wave(1.2F, 2.8F, 0.30F);

    private static final AnimatedText TITLE_FORM4 = AnimatedText.of(MagusEvokerState.BOSS_NAME_FORM4)
            .dynamicGradient(0.75F, 0.20F, 0x222222, 0xFFFFFF, 0xFFE699, 0xCC4444, 0xFFFFFF, 0x111111)
            .wave(0.8F, 2.0F, 0.22F);

    private static CameraType savedCameraType = null;

    private static ModelPart evokerRoot;
    private static ModelPart evokerHead;
    private static ModelPart evokerArms;
    private static ModelPart evokerLeftLeg;
    private static ModelPart evokerRightLeg;
    private static ModelPart evokerLeftArm;
    private static ModelPart evokerRightArm;
    private static ModelPart witchHat;
    private static ModelPart fangsRoot;
    private static BookModel giantBookModel;

    private MagusClientRenderer() {}

    private static void ensureModels(Minecraft mc) {
        if (evokerRoot == null) {
            evokerRoot = mc.getEntityModels().bakeLayer(ModelLayers.EVOKER);
            evokerHead = evokerRoot.getChild("head");
            evokerArms = evokerRoot.getChild("arms");
            evokerLeftLeg = evokerRoot.getChild("left_leg");
            evokerRightLeg = evokerRoot.getChild("right_leg");
            evokerLeftArm = evokerRoot.getChild("left_arm");
            evokerRightArm = evokerRoot.getChild("right_arm");
        }
        if (witchHat == null) {
            ModelPart witchRoot = mc.getEntityModels().bakeLayer(ModelLayers.WITCH);
            witchHat = witchRoot.getChild("head").getChild("hat");
        }
        if (fangsRoot == null) {
            fangsRoot = mc.getEntityModels().bakeLayer(ModelLayers.EVOKER_FANGS);
        }
        if (giantBookModel == null) {
            giantBookModel = new BookModel(mc.getEntityModels().bakeLayer(ModelLayers.BOOK));
        }
    }

    /** 今いるディメンションのボスだけを描画対象にする（移動直後の古い状態対策）。 */
    private static List<MagusClientState.ClientBoss> visibleBosses() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return List.of();
        String dim = mc.level.dimension().location().toString();
        return MagusClientState.getBosses().stream()
                .filter(b -> b.dimension.equals(dim))
                .toList();
    }

    /**
     * 画面上部中央に WaveTextLib を使ったボスバーを描画する。
     */
    public static void renderBossBarHud(GuiGraphics graphics) {
        List<MagusClientState.ClientBoss> bosses = visibleBosses();
        Minecraft mc = Minecraft.getInstance();

        boolean shouldForceThird = bosses.stream().anyMatch(b -> b.forceThirdPerson);
        if (shouldForceThird) {
            if (savedCameraType == null) {
                savedCameraType = mc.options.getCameraType();
            }
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        } else if (savedCameraType != null) {
            mc.options.setCameraType(savedCameraType);
            savedCameraType = null;
        }

        if (bosses.isEmpty()) return;

        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();

        // 時間停止中は画面全体を灰色の半透明フィルターで覆う
        boolean anyTimeStopped = bosses.stream().anyMatch(b -> b.isTimeStopped);
        if (anyTimeStopped) {
            graphics.fill(0, 0, screenW, screenH, 0x77666666);
        }

        int yOffset = 14;

        for (MagusClientState.ClientBoss boss : bosses) {
            AnimatedText title = boss.form >= 4 ? TITLE_FORM4
                    : (boss.form >= 3 ? TITLE_FORM3 : (boss.form >= 2 ? TITLE_FORM2 : TITLE_FORM1));
            int textW = title.getWidth();
            int textX = (screenW - textW) / 2;

            int barW = 256;
            int barH = 9;
            int barX = (screenW - barW) / 2;
            int barY = yOffset + 14;

            // 独自ボスバーの背景パネルと装飾フレーム
            graphics.fill(barX - 8, yOffset - 4, barX + barW + 8, barY + barH + 6, 0x880D0000);
            graphics.fill(barX - 3, barY - 3, barX + barW + 3, barY + barH + 3, 0xEE2B0404);
            graphics.fill(barX - 2, barY - 2, barX + barW + 2, barY + barH + 2, 0xFFFFD966);
            graphics.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, 0xFF1A0000);

            title.render(graphics, textX, yOffset);

            float ratio = Mth.clamp(boss.hp / boss.maxHp, 0.0F, 1.0F);
            int fillW = Math.round(barW * ratio);
            if (fillW > 0) {
                // 赤黒 → 紅 → 黄金 → 白の神聖グラデーションバー
                drawHorizontalMultiGradient(graphics, barX, barY, fillW, barH,
                        0xFF2B0000, 0xFFB01818, 0xFFFFD966, 0xFFFFFFFF);
            }

            // 仮想HPバリアまたは無限バリア表示
            if (boss.isInfiniteBarrier) {
                graphics.fill(barX, barY, barX + barW, barY + barH, 0xCCEEEEEE);
                String infText = "§f§l[HPバリア: ∞ (耐久)]";
                int iw = Minecraft.getInstance().font.width(infText);
                graphics.drawString(Minecraft.getInstance().font, infText,
                        (screenW - iw) / 2, barY + 10, 0xFFFFFF, true);
                yOffset += 38;
            } else if (boss.virtualShieldHp > 0.0F) {
                float shieldRatio = Mth.clamp(boss.virtualShieldHp / 120.0F, 0.0F, 1.0F);
                int shieldW = Math.round(barW * shieldRatio);
                graphics.fill(barX, barY, barX + shieldW, barY + 3, 0xEE99FFFF);
            }

            if (!boss.isInfiniteBarrier && boss.isShielded) {
                String shieldLabel = boss.virtualShieldHp > 0.0F
                        ? String.format("§b[無敵結界 / 仮想バリア %.0f]", boss.virtualShieldHp)
                        : "§b[無敵結界展開中]";
                int sw = Minecraft.getInstance().font.width(shieldLabel);
                graphics.drawString(Minecraft.getInstance().font, shieldLabel,
                        (screenW - sw) / 2, barY + 10, 0x99FFFF, true);
                yOffset += 38;
            } else if (!boss.isInfiniteBarrier) {
                yOffset += 28;
            }
        }
    }

    private static void drawHorizontalMultiGradient(GuiGraphics g, int x, int y, int w, int h,
                                                    int c0, int c1, int c2, int c3) {
        if (w <= 0) return;
        for (int i = 0; i < w; i++) {
            float t = w <= 1 ? 1.0F : i / (float) (w - 1);
            int color;
            if (t < 0.35F) {
                color = lerpColor(c0, c1, t / 0.35F);
            } else if (t < 0.78F) {
                color = lerpColor(c1, c2, (t - 0.35F) / 0.43F);
            } else {
                color = lerpColor(c2, c3, (t - 0.78F) / 0.22F);
            }
            g.fill(x + i, y, x + i + 1, y + h, color);
        }
    }

    private static int lerpColor(int a, int b, float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        int aa = (a >>> 24) & 0xFF, ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        int oa = (int) Mth.lerp(t, aa, ba);
        int or = (int) Mth.lerp(t, ar, br);
        int og = (int) Mth.lerp(t, ag, bg);
        int ob = (int) Mth.lerp(t, ab, bb);
        return (oa << 24) | (or << 16) | (og << 8) | ob;
    }

    public static void render(PoseStack poseStack, float partialTick, Camera camera) {
        List<MagusClientState.ClientBoss> bosses = visibleBosses();
        List<MagusClientState.LightningEffect> lightnings = MagusClientState.getLightnings();
        if (bosses.isEmpty() && lightnings.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ensureModels(mc);

        Vec3 camPos = camera.getPosition();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        float timeSec = (System.currentTimeMillis() % 100000L) / 1000.0F;

        for (MagusClientState.ClientBoss boss : bosses) {
            renderBossModel(mc, poseStack, bufferSource, camPos, boss, partialTick);
            for (MagusSyncPacket.AfterimageEntry after : boss.afterimages) {
                renderAfterimage(mc, poseStack, bufferSource, camPos, after);
            }
            if (boss.showGiantBook) {
                renderGiantBook(poseStack, bufferSource, camPos, boss, timeSec);
            }
            renderFangs(mc, poseStack, bufferSource, camPos, boss);
            renderProjectiles(mc, poseStack, bufferSource, camPos, boss, timeSec);
        }
        bufferSource.endBatch();

        for (MagusClientState.ClientBoss boss : bosses) {
            if (boss.isCasting && boss.showStrikeWarning) {
                renderStrikeWarningRing(poseStack, camPos, boss, timeSec);
            }
            if (boss.showBackMagicCircles) {
                renderBackMagicCircles(poseStack, camPos, boss, timeSec);
            }
            if (boss.circle4Mask != 0) {
                render4DirectionCircles(poseStack, camPos, boss, timeSec);
            }
            if (boss.showGiantLaser) {
                renderGiantLaser(poseStack, camPos, boss, timeSec);
            }
            if (!boss.slashLines.isEmpty()) {
                renderSlashLines(poseStack, camPos, boss, timeSec);
            }
            if (!boss.dashTrails.isEmpty()) {
                renderDashTrails(poseStack, camPos, boss, timeSec);
            }
            if (boss.showSkyMagicCircle) {
                renderHorizontalMagicCircle(poseStack, camPos,
                        boss.skyCircleX, boss.skyCircleY, boss.skyCircleZ, 5.5F, timeSec, 1.0F, 0.4F, 0.1F);
            }
            if (boss.showFrontMagicCircle) {
                double rad = Math.toRadians(boss.yaw);
                renderVerticalMagicCircle(poseStack, camPos,
                        boss.x - Math.sin(rad) * 1.4D, boss.y + 1.4D, boss.z + Math.cos(rad) * 1.4D,
                        boss.yaw, 1.1F, timeSec, 1.0F, 0.35F, 0.1F);
            }
            if (!boss.telegraphs.isEmpty()) {
                renderBeamTelegraphs(poseStack, camPos, boss, timeSec);
            }
            if (!boss.spikes.isEmpty()) {
                renderObsidianSpikes(poseStack, camPos, boss);
            }
            if (boss.flameWall != null) {
                renderFlameWall(poseStack, camPos, boss.flameWall, timeSec);
            }
            if (boss.closingBeam != null) {
                renderClosingBeams(poseStack, camPos, boss.closingBeam, timeSec);
            }
            if (boss.blackHole != null) {
                renderBlackHole(poseStack, camPos, boss.blackHole, timeSec);
            }
            if (boss.isShielded) {
                renderShieldAura(poseStack, camPos, boss, timeSec);
            }
            for (MagusSyncPacket.ProjectileEntry proj : boss.projectiles) {
                if (proj.kind() == MagusEvokerState.ProjectileKind.BEAM
                        || proj.kind() == MagusEvokerState.ProjectileKind.FIRE_BEAM
                        || proj.kind() == MagusEvokerState.ProjectileKind.BLACK_BEAM) {
                    renderBeam(poseStack, camPos, proj, timeSec,
                            proj.kind() == MagusEvokerState.ProjectileKind.FIRE_BEAM,
                            proj.kind() == MagusEvokerState.ProjectileKind.BLACK_BEAM);
                } else if (proj.kind() == MagusEvokerState.ProjectileKind.BOOK_LASER) {
                    renderBookLaser(poseStack, camPos, proj, timeSec);
                } else if (proj.kind() == MagusEvokerState.ProjectileKind.STAR_ORB) {
                    renderStarBeam(poseStack, camPos, proj, timeSec);
                } else if (proj.kind() == MagusEvokerState.ProjectileKind.BLACK_X_SLASH
                        || proj.kind() == MagusEvokerState.ProjectileKind.BLACK_WAVE) {
                    renderBlackSlashProjectile(poseStack, camPos, proj, timeSec);
                }
            }
        }

        for (MagusClientState.LightningEffect effect : lightnings) {
            renderRainbowLightning(poseStack, camPos, effect, timeSec);
        }
    }

    private static void renderBossModel(Minecraft mc, PoseStack poseStack, MultiBufferSource bufferSource,
                                        Vec3 camPos, MagusClientState.ClientBoss boss, float partialTick) {
        poseStack.pushPose();
        poseStack.translate(boss.x - camPos.x, boss.y - camPos.y, boss.z - camPos.z);

        poseStack.scale(-0.9375F, -0.9375F, 0.9375F);
        poseStack.translate(0.0D, -1.501D, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F + boss.yaw));

        float animTime = boss.tickCount + partialTick;
        setupEvokerPose(boss, animTime);

        int packedLight = boss.isRedGlowing ? 0xF000F0
                : LevelRenderer.getLightColor(mc.level, BlockPos.containing(boss.x, boss.y + 1.0D, boss.z));
        int overlay = boss.invulnerableTicks > 0
                ? OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(true))
                : OverlayTexture.NO_OVERLAY;

        float r = 1.0F;
        float g = boss.isRedGlowing ? 0.35F : 1.0F;
        float b = boss.isRedGlowing ? 0.35F : 1.0F;

        VertexConsumer evokerConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(EVOKER_TEXTURE));
        evokerRoot.render(poseStack, evokerConsumer, packedLight, overlay, r, g, b, 1.0F);

        poseStack.pushPose();
        evokerHead.translateAndRotate(poseStack);
        poseStack.translate(0.0D, -0.02D, 0.0D);
        poseStack.scale(1.06F, 1.06F, 1.06F);
        VertexConsumer hatConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(WITCH_TEXTURE));
        witchHat.render(poseStack, hatConsumer, packedLight, overlay, r, g, b, 1.0F);
        poseStack.popPose();

        if (boss.hasRightHandAxe || boss.hasGiantAxe || boss.hasRedAxe || boss.hasBow) {
            poseStack.pushPose();
            evokerRightArm.translateAndRotate(poseStack);
            if (boss.hasGiantAxe) {
                float swing = boss.giantAxeSwingProgress;
                poseStack.translate(-0.1D, 0.65D, -0.35D);
                poseStack.mulPose(Axis.XP.rotationDegrees(-140.0F + swing * 170.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
                poseStack.scale(3.4F, 3.4F, 3.4F);
                mc.getItemRenderer().renderStatic(AXE_STACK, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        packedLight, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
            } else if (boss.hasBow) {
                poseStack.translate(-0.08D, 0.65D, -0.15D);
                poseStack.mulPose(Axis.XP.rotationDegrees(-115.0F));
                poseStack.scale(1.15F, 1.15F, 1.15F);
                mc.getItemRenderer().renderStatic(BOW_STACK, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        packedLight, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
            } else {
                poseStack.translate(-0.08D, 0.65D, -0.15D);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
                float s = boss.hasRedAxe ? 1.5F : 1.1F;
                poseStack.scale(s, s, s);
                mc.getItemRenderer().renderStatic(AXE_STACK, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        packedLight, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
            }
            poseStack.popPose();
        }

        if (boss.hasDualSwords || boss.hasRightSwordLeftBook) {
            poseStack.pushPose();
            evokerRightArm.translateAndRotate(poseStack);
            poseStack.translate(-0.08D, 0.65D, -0.15D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
            mc.getItemRenderer().renderStatic(SWORD_STACK, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                    packedLight, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
            poseStack.popPose();

            poseStack.pushPose();
            evokerLeftArm.translateAndRotate(poseStack);
            poseStack.translate(0.08D, 0.65D, -0.15D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
            ItemStack leftItem = boss.hasRightSwordLeftBook ? BOOK_ITEM_STACK : SWORD_STACK;
            mc.getItemRenderer().renderStatic(leftItem, ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                    packedLight, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void setupEvokerPose(MagusClientState.ClientBoss boss, float animTime) {
        evokerHead.yRot = 0.0F;
        evokerHead.xRot = 0.0F;
        evokerRightLeg.xRot = 0.0F;
        evokerLeftLeg.xRot = 0.0F;

        if (boss.hasGiantAxe) {
            evokerArms.visible = false;
            evokerLeftArm.visible = true;
            evokerRightArm.visible = true;
            evokerRightArm.z = 0.0F;
            evokerRightArm.x = -5.0F;
            evokerLeftArm.z = 0.0F;
            evokerLeftArm.x = 5.0F;
            evokerRightArm.xRot = -2.2F + boss.giantAxeSwingProgress * 2.5F;
            evokerRightArm.zRot = 0.0F;
            evokerLeftArm.xRot = 0.0F;
            evokerLeftArm.zRot = -0.2F;
        } else if (boss.isCasting) {
            evokerArms.visible = false;
            evokerLeftArm.visible = true;
            evokerRightArm.visible = true;
            evokerRightArm.z = 0.0F;
            evokerRightArm.x = -5.0F;
            evokerLeftArm.z = 0.0F;
            evokerLeftArm.x = 5.0F;

            float wave = Mth.cos(animTime * 0.6662F) * 0.25F;
            evokerRightArm.xRot = wave;
            evokerLeftArm.xRot = wave;
            evokerRightArm.zRot = 2.3561945F;
            evokerLeftArm.zRot = -2.3561945F;
            evokerRightArm.yRot = 0.0F;
            evokerLeftArm.yRot = 0.0F;
        } else if (boss.hasRightHandAxe || boss.hasRedAxe || boss.hasDualSwords || boss.hasRightSwordLeftBook || boss.hasBow) {
            evokerArms.visible = false;
            evokerLeftArm.visible = true;
            evokerRightArm.visible = true;
            evokerRightArm.z = 0.0F;
            evokerRightArm.x = -5.0F;
            evokerLeftArm.z = 0.0F;
            evokerLeftArm.x = 5.0F;
            evokerRightArm.xRot = boss.hasBow ? -1.45F : -0.8F;
            evokerRightArm.zRot = 0.1F;
            evokerLeftArm.xRot = (boss.hasDualSwords || boss.hasRightSwordLeftBook) ? -0.8F : 0.0F;
            evokerLeftArm.zRot = -0.1F;
        } else {
            evokerArms.visible = true;
            evokerLeftArm.visible = false;
            evokerRightArm.visible = false;
        }
    }

    private static void renderGiantBook(PoseStack poseStack, MultiBufferSource bufferSource,
                                        Vec3 camPos, MagusClientState.ClientBoss boss, float timeSec) {
        if (giantBookModel == null) return;
        poseStack.pushPose();
        poseStack.translate(boss.bookX - camPos.x, boss.bookY - camPos.y, boss.bookZ - camPos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-boss.bookYaw + 90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(67.5F + boss.bookPitch));
        poseStack.scale(4.5F, 4.5F, 4.5F);

        giantBookModel.setupAnim(timeSec * 20.0F, 0.25F, 0.75F, boss.bookOpenAmount);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entitySolid(BOOK_TEXTURE));
        giantBookModel.renderToBuffer(poseStack, consumer, 0xF000F0, OverlayTexture.NO_OVERLAY,
                1.0F, 0.85F, 0.85F, 1.0F);
        poseStack.popPose();
    }

    private static void renderBookLaser(PoseStack poseStack, Vec3 camPos,
                                        MagusSyncPacket.ProjectileEntry proj, float timeSec) {
        if (MagusShaders.getRainbowLightningShader() == null) return;

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec * 3.0F, 1.0F);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        float ex = (float) proj.x(), ey = (float) proj.y(), ez = (float) proj.z();
        float sx = (float) (proj.x() - proj.vx() * 2.5D);
        float sy = (float) (proj.y() - proj.vy() * 2.5D);
        float sz = (float) (proj.z() - proj.vz() * 2.5D);
        float w = 0.22F;

        buf.vertex(mat, sx - w, sy, sz).color(1.0F, 0.9F, 0.4F, 1).uv(0, 0).endVertex();
        buf.vertex(mat, sx + w, sy, sz).color(1.0F, 0.9F, 0.4F, 1).uv(1, 0).endVertex();
        buf.vertex(mat, ex + w, ey, ez).color(1.0F, 0.3F, 0.2F, 1).uv(1, 1).endVertex();
        buf.vertex(mat, ex - w, ey, ez).color(1.0F, 0.3F, 0.2F, 1).uv(0, 1).endVertex();

        buf.vertex(mat, sx, sy - w, sz).color(1.0F, 0.9F, 0.4F, 1).uv(0, 0).endVertex();
        buf.vertex(mat, sx, sy + w, sz).color(1.0F, 0.9F, 0.4F, 1).uv(1, 0).endVertex();
        buf.vertex(mat, ex, ey + w, ez).color(1.0F, 0.3F, 0.2F, 1).uv(1, 1).endVertex();
        buf.vertex(mat, ex, ey - w, ez).color(1.0F, 0.3F, 0.2F, 1).uv(0, 1).endVertex();

        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderStarBeam(PoseStack poseStack, Vec3 camPos,
                                       MagusSyncPacket.ProjectileEntry proj, float timeSec) {
        if (MagusShaders.getChaosBeamShader() == null) return;

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getChaosBeamShader);
        MagusShaders.applyChaosUniforms(timeSec * 2.5F, 1.0F);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        float ex = (float) proj.x(), ey = (float) proj.y(), ez = (float) proj.z();
        float sx = (float) (proj.x() - proj.vx() * 4.5D);
        float sy = (float) (proj.y() - proj.vy() * 4.5D);
        float sz = (float) (proj.z() - proj.vz() * 4.5D);
        float w = 0.18F;

        buf.vertex(mat, sx - w, sy, sz).color(1, 1, 1, 1).uv(0, 0).endVertex();
        buf.vertex(mat, sx + w, sy, sz).color(1, 1, 1, 1).uv(1, 0).endVertex();
        buf.vertex(mat, ex + w, ey, ez).color(1, 1, 1, 1).uv(1, 1).endVertex();
        buf.vertex(mat, ex - w, ey, ez).color(1, 1, 1, 1).uv(0, 1).endVertex();

        buf.vertex(mat, sx, sy - w, sz).color(1, 1, 1, 1).uv(0, 0).endVertex();
        buf.vertex(mat, sx, sy + w, sz).color(1, 1, 1, 1).uv(1, 0).endVertex();
        buf.vertex(mat, ex, ey + w, ez).color(1, 1, 1, 1).uv(1, 1).endVertex();
        buf.vertex(mat, ex, ey - w, ez).color(1, 1, 1, 1).uv(0, 1).endVertex();

        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderFangs(Minecraft mc, PoseStack poseStack, MultiBufferSource bufferSource,
                                    Vec3 camPos, MagusClientState.ClientBoss boss) {
        if (boss.fangs.isEmpty() || fangsRoot == null) return;

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(FANGS_TEXTURE));
        for (MagusSyncPacket.FangEntry fang : boss.fangs) {
            float t = fang.ageTicks() / 22.0F;
            float scale = t < 0.2F ? (t / 0.2F) : (t > 0.75F ? (1.0F - (t - 0.75F) / 0.25F) : 1.0F);
            scale = Mth.clamp(scale, 0.0F, 1.0F);

            poseStack.pushPose();
            poseStack.translate(fang.x() - camPos.x, fang.y() - camPos.y, fang.z() - camPos.z);
            poseStack.scale(-scale, -scale, scale);
            poseStack.translate(0.0D, -1.501D, 0.0D);

            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(fang.x(), fang.y() + 0.5D, fang.z()));
            fangsRoot.render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
            poseStack.popPose();
        }
    }

    private static void renderProjectiles(Minecraft mc, PoseStack poseStack, MultiBufferSource bufferSource,
                                          Vec3 camPos, MagusClientState.ClientBoss boss, float timeSec) {
        for (MagusSyncPacket.ProjectileEntry proj : boss.projectiles) {
            if (proj.kind() == MagusEvokerState.ProjectileKind.BEAM
                    || proj.kind() == MagusEvokerState.ProjectileKind.FIRE_BEAM
                    || proj.kind() == MagusEvokerState.ProjectileKind.BLACK_BEAM
                    || proj.kind() == MagusEvokerState.ProjectileKind.BOOK_LASER
                    || proj.kind() == MagusEvokerState.ProjectileKind.STAR_ORB
                    || proj.kind() == MagusEvokerState.ProjectileKind.BLACK_X_SLASH
                    || proj.kind() == MagusEvokerState.ProjectileKind.BLACK_WAVE) continue;

            poseStack.pushPose();
            poseStack.translate(proj.x() - camPos.x, proj.y() - camPos.y, proj.z() - camPos.z);
            int light = 0xF000F0;

            switch (proj.kind()) {
                case AXE, BIG_AXE -> {
                    float s = proj.kind() == MagusEvokerState.ProjectileKind.BIG_AXE ? 2.2F : 1.25F;
                    poseStack.scale(s, s, s);
                    float yaw = (float) (Mth.atan2(proj.vz(), proj.vx()) * (180.0D / Math.PI));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                    poseStack.mulPose(Axis.ZP.rotationDegrees((timeSec * 720.0F) % 360.0F));
                    mc.getItemRenderer().renderStatic(AXE_STACK, ItemDisplayContext.FIXED,
                            light, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
                }
                case FIREBALL, HOMING_FLAME, METEOR -> {
                    float s = proj.kind() == MagusEvokerState.ProjectileKind.METEOR ? 4.8F
                            : (proj.kind() == MagusEvokerState.ProjectileKind.HOMING_FLAME ? 2.4F : 1.8F);
                    poseStack.scale(s, s, s);
                    poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
                    mc.getItemRenderer().renderStatic(FIREBALL_STACK, ItemDisplayContext.FIXED,
                            light, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
                }
                case WITHER_SKULL -> {
                    poseStack.scale(1.1F, 1.1F, 1.1F);
                    float yaw = (float) (Mth.atan2(proj.vz(), proj.vx()) * (180.0D / Math.PI));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                    mc.getItemRenderer().renderStatic(SKULL_STACK, ItemDisplayContext.FIXED,
                            light, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
                }
                case ARROW -> {
                    poseStack.scale(1.4F, 1.4F, 1.4F);
                    float yaw = (float) (Mth.atan2(proj.vz(), proj.vx()) * (180.0D / Math.PI));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(proj.vy() > 0.1D ? 45.0F : -135.0F));
                    mc.getItemRenderer().renderStatic(ARROW_STACK, ItemDisplayContext.FIXED,
                            light, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
                }
                case THROWN_SWORD -> {
                    poseStack.scale(1.8F, 1.8F, 1.8F);
                    float yaw = (float) (Mth.atan2(proj.vz(), proj.vx()) * (180.0D / Math.PI));
                    poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                    poseStack.mulPose(Axis.ZP.rotationDegrees((timeSec * 900.0F) % 360.0F));
                    mc.getItemRenderer().renderStatic(SWORD_STACK, ItemDisplayContext.FIXED,
                            light, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
                }
                case METEOR_SHARD -> {
                    poseStack.scale(1.5F, 1.5F, 1.5F);
                    poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
                    mc.getItemRenderer().renderStatic(FIREBALL_STACK, ItemDisplayContext.FIXED,
                            light, OverlayTexture.NO_OVERLAY, poseStack, bufferSource, mc.level, 0);
                }
                default -> {}
            }
            poseStack.popPose();
        }
    }

    private static void renderBeamTelegraphs(PoseStack poseStack, Vec3 camPos,
                                             MagusClientState.ClientBoss boss, float timeSec) {
        if (MagusShaders.getRainbowLightningShader() == null) return;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec, 0.8F);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        for (MagusSyncPacket.TelegraphEntry tele : boss.telegraphs) {
            float prog = Mth.clamp(tele.ageTicks() / (float) Math.max(1, tele.triggerTicks()), 0.0F, 1.0F);
            float cr = tele.fireAttributed() ? 1.0F : 0.85F;
            float cg = tele.fireAttributed() ? 0.35F : 0.85F;
            float cb = tele.fireAttributed() ? 0.1F : 1.0F;

            // 着弾地点の発光リング
            poseStack.pushPose();
            poseStack.translate(tele.targetX() - camPos.x, tele.targetY() + 0.05D - camPos.y, tele.targetZ() - camPos.z);
            Matrix4f mat = poseStack.last().pose();
            float rOut = 2.0F * (1.0F - 0.25F * prog);
            float rIn = Math.max(0.1F, rOut - 0.35F);
            int segs = 20;
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * 2.0D * Math.PI / segs);
                float a1 = (float) ((i + 1) * 2.0D * Math.PI / segs);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                buf.vertex(mat, c0 * rIn, 0, s0 * rIn).color(cr, cg, cb, 0.9F).uv(0.2F, 0).endVertex();
                buf.vertex(mat, c0 * rOut, 0, s0 * rOut).color(cr, cg, cb, 0.9F).uv(0.8F, 0).endVertex();
                buf.vertex(mat, c1 * rOut, 0, s1 * rOut).color(cr, cg, cb, 0.9F).uv(0.8F, 1).endVertex();
                buf.vertex(mat, c1 * rIn, 0, s1 * rIn).color(cr, cg, cb, 0.9F).uv(0.2F, 1).endVertex();
            }
            poseStack.popPose();
        }

        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void renderObsidianSpikes(PoseStack poseStack, Vec3 camPos, MagusClientState.ClientBoss boss) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

        for (MagusSyncPacket.SpikeEntry spike : boss.spikes) {
            float t = spike.ageTicks() / 45.0F;
            float scale = t < 0.15F ? (t / 0.15F) : (t > 0.8F ? (1.0F - (t - 0.8F) / 0.2F) : 1.0F);
            float h = 4.5F * Mth.clamp(scale, 0.0F, 1.0F);
            float w = 0.75F;

            poseStack.pushPose();
            poseStack.translate(spike.x() - camPos.x, spike.y() - camPos.y, spike.z() - camPos.z);
            Matrix4f mat = poseStack.last().pose();

            // 黒曜石の四角錐（暗い紫黒）
            float[][] base = {{-w, -w}, {w, -w}, {w, w}, {-w, w}};
            for (int i = 0; i < 4; i++) {
                int next = (i + 1) % 4;
                buf.vertex(mat, base[i][0], 0, base[i][1]).color(0.08F, 0.03F, 0.12F, 0.96F).endVertex();
                buf.vertex(mat, base[next][0], 0, base[next][1]).color(0.14F, 0.04F, 0.22F, 0.96F).endVertex();
                buf.vertex(mat, 0, h, 0).color(0.45F, 0.10F, 0.65F, 0.96F).endVertex();
            }
            poseStack.popPose();
        }

        tess.end();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void renderFlameWall(PoseStack poseStack, Vec3 camPos,
                                        MagusSyncPacket.FlameWallEntry fw, float timeSec) {
        if (MagusShaders.getRainbowLightningShader() == null) return;

        poseStack.pushPose();
        poseStack.translate(fw.x() - camPos.x, fw.y() - camPos.y, fw.z() - camPos.z);
        float yaw = (float) (Mth.atan2(fw.dirZ(), fw.dirX()) * (180.0D / Math.PI));
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw + 90.0F));

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec * 2.0F, 0.85F);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        buf.vertex(mat, -3.2F, 0.0F, 0.0F).color(1.0F, 0.25F, 0.05F, 1.0F).uv(0.15F, 0).endVertex();
        buf.vertex(mat, 3.2F, 0.0F, 0.0F).color(1.0F, 0.25F, 0.05F, 1.0F).uv(0.85F, 0).endVertex();
        buf.vertex(mat, 3.2F, 3.8F, 0.0F).color(1.0F, 0.65F, 0.15F, 1.0F).uv(0.85F, 1).endVertex();
        buf.vertex(mat, -3.2F, 3.8F, 0.0F).color(1.0F, 0.65F, 0.15F, 1.0F).uv(0.15F, 1).endVertex();

        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderClosingBeams(PoseStack poseStack, Vec3 camPos,
                                           MagusSyncPacket.ClosingBeamEntry cb, float timeSec) {
        if (MagusShaders.getRainbowLightningShader() == null) return;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec * 2.2F, 0.95F);

        poseStack.pushPose();
        poseStack.translate(cb.centerX() - camPos.x, cb.centerY() - camPos.y, cb.centerZ() - camPos.z);
        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        float r = (float) Math.max(0.2D, cb.currentRadius());
        for (int i = 0; i < 6; i++) {
            double ang = i * (Math.PI / 3.0D) + timeSec * 0.6D;
            float bx = (float) (Math.cos(ang) * r);
            float bz = (float) (Math.sin(ang) * r);
            float w = 0.28F;
            buf.vertex(mat, bx - w, 0.0F, bz).color(1.0F, 0.35F, 0.08F, 1.0F).uv(0, 0).endVertex();
            buf.vertex(mat, bx + w, 0.0F, bz).color(1.0F, 0.35F, 0.08F, 1.0F).uv(1, 0).endVertex();
            buf.vertex(mat, bx + w, 18.0F, bz).color(1.0F, 0.75F, 0.25F, 1.0F).uv(1, 1).endVertex();
            buf.vertex(mat, bx - w, 18.0F, bz).color(1.0F, 0.75F, 0.25F, 1.0F).uv(0, 1).endVertex();
        }

        tess.end();
        poseStack.popPose();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void renderHorizontalMagicCircle(PoseStack poseStack, Vec3 camPos,
                                                    double x, double y, double z,
                                                    float radius, float timeSec, float cr, float cg, float cb) {
        if (MagusShaders.getRainbowLightningShader() == null) return;
        poseStack.pushPose();
        poseStack.translate(x - camPos.x, y - camPos.y, z - camPos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees((timeSec * 80.0F) % 360.0F));

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec, 0.85F);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        float rIn = radius * 0.72F;
        for (int i = 0; i < 32; i++) {
            float a0 = (float) (i * 2.0D * Math.PI / 32);
            float a1 = (float) ((i + 1) * 2.0D * Math.PI / 32);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            buf.vertex(mat, c0 * rIn, 0, s0 * rIn).color(cr, cg, cb, 1).uv(0.15F, 0).endVertex();
            buf.vertex(mat, c0 * radius, 0, s0 * radius).color(cr, cg, cb, 1).uv(0.85F, 0).endVertex();
            buf.vertex(mat, c1 * radius, 0, s1 * radius).color(cr, cg, cb, 1).uv(0.85F, 1).endVertex();
            buf.vertex(mat, c1 * rIn, 0, s1 * rIn).color(cr, cg, cb, 1).uv(0.15F, 1).endVertex();
        }
        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderVerticalMagicCircle(PoseStack poseStack, Vec3 camPos,
                                                  double x, double y, double z, float yaw,
                                                  float radius, float timeSec, float cr, float cg, float cb) {
        if (MagusShaders.getRainbowLightningShader() == null) return;
        poseStack.pushPose();
        poseStack.translate(x - camPos.x, y - camPos.y, z - camPos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Axis.ZP.rotationDegrees((timeSec * 120.0F) % 360.0F));

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec, 0.9F);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        float rIn = radius * 0.65F;
        for (int i = 0; i < 20; i++) {
            float a0 = (float) (i * 2.0D * Math.PI / 20);
            float a1 = (float) ((i + 1) * 2.0D * Math.PI / 20);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            buf.vertex(mat, c0 * rIn, s0 * rIn, 0).color(cr, cg, cb, 1).uv(0.15F, 0).endVertex();
            buf.vertex(mat, c0 * radius, s0 * radius, 0).color(cr, cg, cb, 1).uv(0.85F, 0).endVertex();
            buf.vertex(mat, c1 * radius, s1 * radius, 0).color(cr, cg, cb, 1).uv(0.85F, 1).endVertex();
            buf.vertex(mat, c1 * rIn, s1 * rIn, 0).color(cr, cg, cb, 1).uv(0.15F, 1).endVertex();
        }
        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderBackMagicCircles(PoseStack poseStack, Vec3 camPos,
                                               MagusClientState.ClientBoss boss, float timeSec) {
        if (MagusShaders.getRainbowLightningShader() == null) return;

        int count = Math.min(20, boss.visibleCircleCount);
        double bossYawRad = Math.toRadians(boss.yaw);
        double rightX = Math.cos(bossYawRad);
        double rightZ = Math.sin(bossYawRad);
        double backX = Math.sin(bossYawRad);
        double backZ = -Math.cos(bossYawRad);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec, 0.85F);

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        for (int i = 0; i < count; i++) {
            int row = i / 10;
            int col = i % 10;
            double angle = Math.toRadians((col - 4.5D) * 20.0D);
            double radius = 2.0D + row * 1.1D;
            double ox = Math.sin(angle) * radius;
            double oy = 1.6D + Math.cos(angle) * radius * 0.65D + row * 0.6D;

            double cx = boss.x + backX * 1.4D + rightX * ox;
            double cy = boss.y + oy;
            double cz = boss.z + backZ * 1.4D + rightZ * ox;

            poseStack.pushPose();
            poseStack.translate(cx - camPos.x, cy - camPos.y, cz - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-boss.yaw));
            poseStack.mulPose(Axis.ZP.rotationDegrees((timeSec * 90.0F + i * 18.0F) % 360.0F));

            Matrix4f mat = poseStack.last().pose();
            float rOut = 0.55F;
            float rIn = 0.36F;
            int segs = 16;
            for (int s = 0; s < segs; s++) {
                float a0 = (float) (s * 2.0D * Math.PI / segs);
                float a1 = (float) ((s + 1) * 2.0D * Math.PI / segs);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                float v0 = s / (float) segs;
                float v1 = (s + 1) / (float) segs;

                buf.vertex(mat, c0 * rIn, s0 * rIn, 0.0F).color(1, 1, 1, 1).uv(0.15F, v0).endVertex();
                buf.vertex(mat, c0 * rOut, s0 * rOut, 0.0F).color(1, 1, 1, 1).uv(0.85F, v0).endVertex();
                buf.vertex(mat, c1 * rOut, s1 * rOut, 0.0F).color(1, 1, 1, 1).uv(0.85F, v1).endVertex();
                buf.vertex(mat, c1 * rIn, s1 * rIn, 0.0F).color(1, 1, 1, 1).uv(0.15F, v1).endVertex();
            }
            poseStack.popPose();
        }

        tesselator.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void renderBeam(PoseStack poseStack, Vec3 camPos,
                                   MagusSyncPacket.ProjectileEntry proj, float timeSec, boolean fire, boolean black) {
        if (black && MagusShaders.getChaosBeamShader() == null) return;
        if (!black && MagusShaders.getRainbowLightningShader() == null) return;

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderSystem.enableBlend();
        if (black) {
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(MagusShaders::getChaosBeamShader);
            MagusShaders.applyChaosUniforms(timeSec * 1.4F, 0.98F);
        } else {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
            MagusShaders.applyUniforms(timeSec * 2.0F, 1.0F);
        }
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        float sx = (float) proj.startX(), sy = (float) proj.startY(), sz = (float) proj.startZ();
        float ex = (float) proj.x(), ey = (float) proj.y(), ez = (float) proj.z();
        float w = black ? 0.36F : 0.28F;
        float cr = 1.0F;
        float cg = fire ? 0.35F : 1.0F;
        float cb = fire ? 0.08F : 1.0F;

        buf.vertex(mat, sx - w, sy, sz).color(cr, cg, cb, 1).uv(0.0F, 0.0F).endVertex();
        buf.vertex(mat, sx + w, sy, sz).color(cr, cg, cb, 1).uv(1.0F, 0.0F).endVertex();
        buf.vertex(mat, ex + w, ey, ez).color(cr, cg, cb, 1).uv(1.0F, 1.0F).endVertex();
        buf.vertex(mat, ex - w, ey, ez).color(cr, cg, cb, 1).uv(0.0F, 1.0F).endVertex();

        buf.vertex(mat, sx, sy - w, sz).color(cr, cg, cb, 1).uv(0.0F, 0.0F).endVertex();
        buf.vertex(mat, sx, sy + w, sz).color(cr, cg, cb, 1).uv(1.0F, 0.0F).endVertex();
        buf.vertex(mat, ex, ey + w, ez).color(cr, cg, cb, 1).uv(1.0F, 1.0F).endVertex();
        buf.vertex(mat, ex, ey - w, ez).color(cr, cg, cb, 1).uv(0.0F, 1.0F).endVertex();

        tesselator.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderBlackHole(PoseStack poseStack, Vec3 camPos,
                                        MagusSyncPacket.BlackHoleEntry bh, float timeSec) {
        poseStack.pushPose();
        poseStack.translate(bh.x() - camPos.x, bh.y() - camPos.y, bh.z() - camPos.z);

        poseStack.pushPose();
        poseStack.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Matrix4f coreMat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        float coreR = 0.85F;
        int segs = 24;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0D * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0D * Math.PI / segs);
            buf.vertex(coreMat, 0, 0, 0).color(0.02F, 0.0F, 0.05F, 0.98F).endVertex();
            buf.vertex(coreMat, Mth.cos(a0) * coreR, Mth.sin(a0) * coreR, 0).color(0.02F, 0.0F, 0.05F, 0.98F).endVertex();
            buf.vertex(coreMat, Mth.cos(a1) * coreR, Mth.sin(a1) * coreR, 0).color(0.02F, 0.0F, 0.05F, 0.98F).endVertex();
        }
        tess.end();
        poseStack.popPose();

        if (MagusShaders.getRainbowLightningShader() != null) {
            poseStack.mulPose(Axis.XP.rotationDegrees(18.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees((timeSec * 140.0F) % 360.0F));

            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.depthMask(false);
            RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
            MagusShaders.applyUniforms(timeSec * 1.5F, 0.85F);

            Matrix4f ringMat = poseStack.last().pose();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
            float rIn = 0.9F, rOut = 2.6F;
            for (int i = 0; i < 32; i++) {
                float a0 = (float) (i * 2.0D * Math.PI / 32);
                float a1 = (float) ((i + 1) * 2.0D * Math.PI / 32);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                float v0 = i / 32.0F, v1 = (i + 1) / 32.0F;

                buf.vertex(ringMat, c0 * rIn, 0, s0 * rIn).color(0.8F, 0.4F, 1.0F, 1).uv(0.15F, v0).endVertex();
                buf.vertex(ringMat, c0 * rOut, 0, s0 * rOut).color(0.8F, 0.4F, 1.0F, 1).uv(0.85F, v0).endVertex();
                buf.vertex(ringMat, c1 * rOut, 0, s1 * rOut).color(0.8F, 0.4F, 1.0F, 1).uv(0.85F, v1).endVertex();
                buf.vertex(ringMat, c1 * rIn, 0, s1 * rIn).color(0.8F, 0.4F, 1.0F, 1).uv(0.15F, v1).endVertex();
            }
            tess.end();
            RenderSystem.depthMask(true);
        }

        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderShieldAura(PoseStack poseStack, Vec3 camPos,
                                         MagusClientState.ClientBoss boss, float timeSec) {
        if (MagusShaders.getRainbowLightningShader() == null) return;

        poseStack.pushPose();
        poseStack.translate(boss.x - camPos.x, boss.y + 1.1D - camPos.y, boss.z - camPos.z);
        poseStack.mulPose(Axis.YP.rotationDegrees((timeSec * 90.0F) % 360.0F));

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec, 0.55F);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        float r = 1.25F;
        float cr = boss.isBwShield ? ((boss.tickCount % 4 < 2) ? 0.95F : 0.05F)
                : (boss.isBlackShield ? 0.12F : (boss.isRedGlowing ? 1.0F : 0.3F));
        float cg = boss.isBwShield ? ((boss.tickCount % 4 < 2) ? 0.95F : 0.05F)
                : (boss.isBlackShield ? 0.03F : (boss.isRedGlowing ? 0.2F : 0.9F));
        float cb = boss.isBwShield ? ((boss.tickCount % 4 < 2) ? 0.95F : 0.05F)
                : (boss.isBlackShield ? 0.22F : (boss.isRedGlowing ? 0.2F : 1.0F));
        for (int i = 0; i < 24; i++) {
            float a0 = (float) (i * 2.0D * Math.PI / 24);
            float a1 = (float) ((i + 1) * 2.0D * Math.PI / 24);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            buf.vertex(mat, c0 * r, -0.8F, s0 * r).color(cr, cg, cb, 1).uv(0.2F, 0).endVertex();
            buf.vertex(mat, c0 * r, 0.8F, s0 * r).color(cr, cg, cb, 1).uv(0.8F, 0).endVertex();
            buf.vertex(mat, c1 * r, 0.8F, s1 * r).color(cr, cg, cb, 1).uv(0.8F, 1).endVertex();
            buf.vertex(mat, c1 * r, -0.8F, s1 * r).color(cr, cg, cb, 1).uv(0.2F, 1).endVertex();
        }
        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderStrikeWarningRing(PoseStack poseStack, Vec3 camPos,
                                                MagusClientState.ClientBoss boss, float timeSec) {
        if (MagusShaders.getRainbowLightningShader() == null) return;

        float castProgress = Mth.clamp(boss.castTicks / (float) boss.castMaxTicks, 0.0F, 1.0F);
        float alpha = boss.strikeLocked ? (0.65F + 0.35F * Mth.sin(timeSec * 28.0F)) : (0.35F + 0.35F * castProgress);

        poseStack.pushPose();
        poseStack.translate(boss.strikeX - camPos.x, boss.strikeY + 0.05D - camPos.y, boss.strikeZ - camPos.z);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
        MagusShaders.applyUniforms(timeSec, alpha);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        float rOuter = (float) MagusEvokerState.LIGHTNING_RADIUS;
        float rInner = rOuter - 0.28F;
        int segments = 40;

        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * 2.0D * Math.PI / segments);
            float a1 = (float) ((i + 1) * 2.0D * Math.PI / segments);
            float cos0 = Mth.cos(a0), sin0 = Mth.sin(a0);
            float cos1 = Mth.cos(a1), sin1 = Mth.sin(a1);
            float v0 = i / (float) segments;
            float v1 = (i + 1) / (float) segments;

            buf.vertex(mat, cos0 * rInner, 0.0F, sin0 * rInner).color(1, 1, 1, 1).uv(0.15F, v0).endVertex();
            buf.vertex(mat, cos0 * rOuter, 0.0F, sin0 * rOuter).color(1, 1, 1, 1).uv(0.85F, v0).endVertex();
            buf.vertex(mat, cos1 * rOuter, 0.0F, sin1 * rOuter).color(1, 1, 1, 1).uv(0.85F, v1).endVertex();
            buf.vertex(mat, cos1 * rInner, 0.0F, sin1 * rInner).color(1, 1, 1, 1).uv(0.15F, v1).endVertex();
        }

        float innerProgressR = rOuter * (1.0F - castProgress);
        if (innerProgressR > 0.12F) {
            float r2In = Math.max(0.02F, innerProgressR - 0.14F);
            for (int i = 0; i < segments; i++) {
                float a0 = (float) (i * 2.0D * Math.PI / segments);
                float a1 = (float) ((i + 1) * 2.0D * Math.PI / segments);
                float cos0 = Mth.cos(a0), sin0 = Mth.sin(a0);
                float cos1 = Mth.cos(a1), sin1 = Mth.sin(a1);
                float v0 = i / (float) segments;
                float v1 = (i + 1) / (float) segments;

                buf.vertex(mat, cos0 * r2In, 0.02F, sin0 * r2In).color(1, 1, 1, 0.85F).uv(0.25F, v0).endVertex();
                buf.vertex(mat, cos0 * innerProgressR, 0.02F, sin0 * innerProgressR).color(1, 1, 1, 0.85F).uv(0.75F, v0).endVertex();
                buf.vertex(mat, cos1 * innerProgressR, 0.02F, sin1 * innerProgressR).color(1, 1, 1, 0.85F).uv(0.75F, v1).endVertex();
                buf.vertex(mat, cos1 * r2In, 0.02F, sin1 * r2In).color(1, 1, 1, 0.85F).uv(0.25F, v1).endVertex();
            }
        }

        tesselator.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderRainbowLightning(PoseStack poseStack, Vec3 camPos,
                                               MagusClientState.LightningEffect effect, float timeSec) {
        if (effect.isBlack && MagusShaders.getChaosBeamShader() == null) return;
        if (!effect.isBlack && MagusShaders.getRainbowLightningShader() == null) return;

        float progress = effect.getProgress();
        float alpha = 1.0F - progress * progress;
        if (alpha <= 0.01F) return;

        poseStack.pushPose();
        poseStack.translate(effect.x - camPos.x, effect.y - camPos.y, effect.z - camPos.z);

        RenderSystem.enableBlend();
        if (effect.isBlack) {
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(MagusShaders::getChaosBeamShader);
            MagusShaders.applyChaosUniforms(timeSec * 1.8F, alpha);
        } else {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.setShader(MagusShaders::getRainbowLightningShader);
            MagusShaders.applyUniforms(timeSec * 1.5F, alpha);
        }
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        Random rng = new Random(effect.seed);
        int segs = 14;
        float topY = 26.0F;
        float[] px = new float[segs + 1];
        float[] py = new float[segs + 1];
        float[] pz = new float[segs + 1];

        for (int i = 0; i <= segs; i++) {
            float t = i / (float) segs;
            py[i] = topY * (1.0F - t);
            if (i == 0 || i == segs) {
                px[i] = 0.0F;
                pz[i] = 0.0F;
            } else {
                px[i] = (rng.nextFloat() - 0.5F) * 2.4F;
                pz[i] = (rng.nextFloat() - 0.5F) * 2.4F;
            }
        }

        drawBoltRibbon(buf, mat, px, py, pz, segs, 0.55F, 0.9F);
        drawBoltRibbon(buf, mat, px, py, pz, segs, 0.22F, 1.0F);

        float waveR = (float) MagusEvokerState.LIGHTNING_RADIUS * (0.4F + progress * 0.9F);
        float waveIn = Math.max(0.05F, waveR - 0.45F);
        int ringSegs = 32;
        for (int i = 0; i < ringSegs; i++) {
            float a0 = (float) (i * 2.0D * Math.PI / ringSegs);
            float a1 = (float) ((i + 1) * 2.0D * Math.PI / ringSegs);
            float cos0 = Mth.cos(a0), sin0 = Mth.sin(a0);
            float cos1 = Mth.cos(a1), sin1 = Mth.sin(a1);
            float v0 = i / (float) ringSegs;
            float v1 = (i + 1) / (float) ringSegs;

            buf.vertex(mat, cos0 * waveIn, 0.06F, sin0 * waveIn).color(1, 1, 1, 1).uv(0.1F, v0).endVertex();
            buf.vertex(mat, cos0 * waveR, 0.06F, sin0 * waveR).color(1, 1, 1, 1).uv(0.9F, v0).endVertex();
            buf.vertex(mat, cos1 * waveR, 0.06F, sin1 * waveR).color(1, 1, 1, 1).uv(0.9F, v1).endVertex();
            buf.vertex(mat, cos1 * waveIn, 0.06F, sin1 * waveIn).color(1, 1, 1, 1).uv(0.1F, v1).endVertex();
        }

        tesselator.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void drawBoltRibbon(BufferBuilder buf, Matrix4f mat,
                                       float[] px, float[] py, float[] pz,
                                       int segs, float halfWidth, float brightness) {
        for (int i = 0; i < segs; i++) {
            float v0 = i / (float) segs;
            float v1 = (i + 1) / (float) segs;

            buf.vertex(mat, px[i] - halfWidth, py[i], pz[i]).color(brightness, brightness, brightness, 1).uv(0, v0).endVertex();
            buf.vertex(mat, px[i] + halfWidth, py[i], pz[i]).color(brightness, brightness, brightness, 1).uv(1, v0).endVertex();
            buf.vertex(mat, px[i + 1] + halfWidth, py[i + 1], pz[i + 1]).color(brightness, brightness, brightness, 1).uv(1, v1).endVertex();
            buf.vertex(mat, px[i + 1] - halfWidth, py[i + 1], pz[i + 1]).color(brightness, brightness, brightness, 1).uv(0, v1).endVertex();

            buf.vertex(mat, px[i], py[i], pz[i] - halfWidth).color(brightness, brightness, brightness, 1).uv(0, v0).endVertex();
            buf.vertex(mat, px[i], py[i], pz[i] + halfWidth).color(brightness, brightness, brightness, 1).uv(1, v0).endVertex();
            buf.vertex(mat, px[i + 1], py[i + 1], pz[i + 1] + halfWidth).color(brightness, brightness, brightness, 1).uv(1, v1).endVertex();
            buf.vertex(mat, px[i + 1], py[i + 1], pz[i + 1] - halfWidth).color(brightness, brightness, brightness, 1).uv(0, v1).endVertex();
        }
    }

    private static void renderAfterimage(Minecraft mc, PoseStack poseStack, MultiBufferSource bufferSource,
                                         Vec3 camPos, MagusSyncPacket.AfterimageEntry after) {
        if (evokerRoot == null) return;
        float alpha = after.isIllusion() ? 0.55F : Math.max(0.1F, 0.45F * (1.0F - after.ageTicks() / (float) Math.max(1, after.maxAgeTicks())));
        poseStack.pushPose();
        poseStack.translate(after.x() - camPos.x, after.y() - camPos.y, after.z() - camPos.z);
        poseStack.scale(-0.9375F, -0.9375F, 0.9375F);
        poseStack.translate(0.0D, -1.501D, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F + after.yaw()));

        evokerArms.visible = true;
        evokerLeftArm.visible = false;
        evokerRightArm.visible = false;

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(EVOKER_TEXTURE));
        evokerRoot.render(poseStack, consumer, 0xF000F0, OverlayTexture.NO_OVERLAY, 0.35F, 0.2F, 0.55F, alpha);
        poseStack.popPose();
    }

    private static void render4DirectionCircles(PoseStack poseStack, Vec3 camPos,
                                                  MagusClientState.ClientBoss boss, float timeSec) {
        if (MagusShaders.getRainbowLightningShader() == null) return;
        double rad = Math.toRadians(boss.yaw);
        double fx = -Math.sin(rad), fz = Math.cos(rad);
        double rx = Math.cos(rad), rz = Math.sin(rad);

        double[][] dirs = {
                {fx, fz},   // 前 (bit 0)
                {rx, rz},   // 右 (bit 1)
                {-rx, -rz}, // 左 (bit 2)
                {-fx, -fz}  // 後 (bit 3)
        };

        float conv = boss.circle4ConvergeProgress;
        for (int i = 0; i < 4; i++) {
            if ((boss.circle4Mask & (1 << i)) == 0) continue;
            double ox = Mth.lerp(conv, dirs[i][0] * 2.8D, fx * 2.4D);
            double oz = Mth.lerp(conv, dirs[i][1] * 2.8D, fz * 2.4D);
            float yawOffset = i == 0 ? boss.yaw : (i == 1 ? boss.yaw + 90 : (i == 2 ? boss.yaw - 90 : boss.yaw + 180));
            float finalYaw = Mth.lerp(conv, yawOffset, boss.yaw);
            renderVerticalMagicCircle(poseStack, camPos,
                    boss.x + ox, boss.y + 1.4D, boss.z + oz,
                    finalYaw, 1.3F + conv * 0.6F, timeSec + boss.circle4SpinAngle * 0.01F,
                    0.85F, 0.2F, 0.95F);
        }
    }

    private static void renderGiantLaser(PoseStack poseStack, Vec3 camPos,
                                         MagusClientState.ClientBoss boss, float timeSec) {
        if (MagusShaders.getChaosBeamShader() == null) return;

        double rad = Math.toRadians(boss.yaw);
        Vec3 dir = new Vec3(-Math.sin(rad), -0.18D, Math.cos(rad)).normalize();
        float sx = (float) boss.x, sy = (float) (boss.y + 1.4D), sz = (float) boss.z;
        float ex = (float) (sx + dir.x * 42.0D);
        float ey = (float) (sy + dir.y * 42.0D);
        float ez = (float) (sz + dir.z * 42.0D);

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(MagusShaders::getChaosBeamShader);
        MagusShaders.applyChaosUniforms(timeSec * 1.6F, 1.0F);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);

        // 黒と白が入り乱れる異常な極太レーザー（直交2面＋斜め2面）
        float w = 1.65F;
        buf.vertex(mat, sx - w, sy, sz).color(1, 1, 1, 1).uv(0, 0).endVertex();
        buf.vertex(mat, sx + w, sy, sz).color(1, 1, 1, 1).uv(1, 0).endVertex();
        buf.vertex(mat, ex + w, ey, ez).color(1, 1, 1, 1).uv(1, 3).endVertex();
        buf.vertex(mat, ex - w, ey, ez).color(1, 1, 1, 1).uv(0, 3).endVertex();

        buf.vertex(mat, sx, sy - w, sz).color(1, 1, 1, 1).uv(0, 0).endVertex();
        buf.vertex(mat, sx, sy + w, sz).color(1, 1, 1, 1).uv(1, 0).endVertex();
        buf.vertex(mat, ex, ey + w, ez).color(1, 1, 1, 1).uv(1, 3).endVertex();
        buf.vertex(mat, ex, ey - w, ez).color(1, 1, 1, 1).uv(0, 3).endVertex();

        float wd = w * 0.72F;
        buf.vertex(mat, sx - wd, sy - wd, sz).color(1, 1, 1, 0.9F).uv(0, 0).endVertex();
        buf.vertex(mat, sx + wd, sy + wd, sz).color(1, 1, 1, 0.9F).uv(1, 0).endVertex();
        buf.vertex(mat, ex + wd, ey + wd, ez).color(1, 1, 1, 0.9F).uv(1, 3).endVertex();
        buf.vertex(mat, ex - wd, ey - wd, ez).color(1, 1, 1, 0.9F).uv(0, 3).endVertex();

        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderSlashLines(PoseStack poseStack, Vec3 camPos,
                                         MagusClientState.ClientBoss boss, float timeSec) {
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (MagusSyncPacket.SlashLineEntry line : boss.slashLines) {
            float prog = Mth.clamp(line.ageTicks() / (float) Math.max(1, line.triggerTicks()), 0.0F, 1.0F);
            float pulse = 0.75F + 0.25F * Mth.sin(timeSec * 30.0F);
            int segs = 10;
            for (int i = 0; i < segs; i++) {
                float t0 = i / (float) segs;
                float t1 = (i + 1) / (float) segs;
                float x0 = (float) Mth.lerp(t0, line.x1(), line.x2());
                float y0 = (float) Mth.lerp(t0, line.y1(), line.y2());
                float z0 = (float) Mth.lerp(t0, line.z1(), line.z2());
                float x1 = (float) Mth.lerp(t1, line.x1(), line.x2());
                float y1 = (float) Mth.lerp(t1, line.y1(), line.y2());
                float z1 = (float) Mth.lerp(t1, line.z1(), line.z2());

                // 両端が尖る空間の裂け目
                float taper0 = Mth.sin(t0 * (float) Math.PI);
                float taper1 = Mth.sin(t1 * (float) Math.PI);
                float wOuter0 = 0.22F * taper0 * (1.0F + prog * 0.6F);
                float wOuter1 = 0.22F * taper1 * (1.0F + prog * 0.6F);
                float wCore0 = 0.07F * taper0;
                float wCore1 = 0.07F * taper1;

                // 黒い外縁
                buf.vertex(mat, x0, y0 - wOuter0, z0).color(0.03F, 0.0F, 0.06F, 0.92F).endVertex();
                buf.vertex(mat, x0, y0 + wOuter0, z0).color(0.03F, 0.0F, 0.06F, 0.92F).endVertex();
                buf.vertex(mat, x1, y1 + wOuter1, z1).color(0.03F, 0.0F, 0.06F, 0.92F).endVertex();
                buf.vertex(mat, x1, y1 - wOuter1, z1).color(0.03F, 0.0F, 0.06F, 0.92F).endVertex();

                // 白く輝く中心裂傷
                buf.vertex(mat, x0, y0 - wCore0, z0).color(1.0F, 1.0F, 1.0F, pulse).endVertex();
                buf.vertex(mat, x0, y0 + wCore0, z0).color(1.0F, 1.0F, 1.0F, pulse).endVertex();
                buf.vertex(mat, x1, y1 + wCore1, z1).color(1.0F, 1.0F, 1.0F, pulse).endVertex();
                buf.vertex(mat, x1, y1 - wCore1, z1).color(1.0F, 1.0F, 1.0F, pulse).endVertex();
            }
        }

        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderDashTrails(PoseStack poseStack, Vec3 camPos,
                                         MagusClientState.ClientBoss boss, float timeSec) {
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Matrix4f mat = poseStack.last().pose();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (MagusSyncPacket.DashTrailEntry tr : boss.dashTrails) {
            float alpha = Math.max(0.0F, 1.0F - tr.ageTicks() / (float) Math.max(1, tr.maxAgeTicks()));
            int segs = 12;
            for (int i = 0; i < segs; i++) {
                float t0 = i / (float) segs;
                float t1 = (i + 1) / (float) segs;
                float x0 = (float) Mth.lerp(t0, tr.x1(), tr.x2());
                float y0 = (float) Mth.lerp(t0, tr.y1(), tr.y2());
                float z0 = (float) Mth.lerp(t0, tr.z1(), tr.z2());
                float x1 = (float) Mth.lerp(t1, tr.x1(), tr.x2());
                float y1 = (float) Mth.lerp(t1, tr.y1(), tr.y2());
                float z1 = (float) Mth.lerp(t1, tr.z1(), tr.z2());

                // わずかに稲妻っぽく揺らして点と点を繋ぐ軌跡
                float j0 = (i == 0) ? 0.0F : Mth.sin(i * 3.7F + timeSec * 40.0F) * 0.25F;
                float j1 = (i + 1 == segs) ? 0.0F : Mth.sin((i + 1) * 3.7F + timeSec * 40.0F) * 0.25F;

                float wOut = 0.24F * alpha;
                float wIn = 0.08F * alpha;

                buf.vertex(mat, x0, y0 - wOut + j0, z0).color(0.45F, 0.1F, 0.85F, alpha * 0.75F).endVertex();
                buf.vertex(mat, x0, y0 + wOut + j0, z0).color(0.45F, 0.1F, 0.85F, alpha * 0.75F).endVertex();
                buf.vertex(mat, x1, y1 + wOut + j1, z1).color(0.45F, 0.1F, 0.85F, alpha * 0.75F).endVertex();
                buf.vertex(mat, x1, y1 - wOut + j1, z1).color(0.45F, 0.1F, 0.85F, alpha * 0.75F).endVertex();

                buf.vertex(mat, x0, y0 - wIn + j0, z0).color(1.0F, 1.0F, 1.0F, alpha).endVertex();
                buf.vertex(mat, x0, y0 + wIn + j0, z0).color(1.0F, 1.0F, 1.0F, alpha).endVertex();
                buf.vertex(mat, x1, y1 + wIn + j1, z1).color(1.0F, 1.0F, 1.0F, alpha).endVertex();
                buf.vertex(mat, x1, y1 - wIn + j1, z1).color(1.0F, 1.0F, 1.0F, alpha).endVertex();
            }
        }

        tess.end();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void renderBlackSlashProjectile(PoseStack poseStack, Vec3 camPos,
                                                   MagusSyncPacket.ProjectileEntry proj, float timeSec) {
        poseStack.pushPose();
        poseStack.translate(proj.x() - camPos.x, proj.y() - camPos.y, proj.z() - camPos.z);
        float yaw = (float) (Mth.atan2(proj.vz(), proj.vx()) * (180.0D / Math.PI));
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw + 90.0F));

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();

        if (proj.kind() == MagusEvokerState.ProjectileKind.BLACK_X_SLASH) {
            // 鋭い三日月弧が2本交差するX字斬撃
            for (float tilt : new float[]{42.0F, -42.0F}) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotationDegrees(tilt));
                drawCrescentArc(poseStack.last().pose(), tess, buf, 2.1F, 0.55F, 0.75F);
                poseStack.popPose();
            }
        } else {
            // 巨大な黒い三日月斬撃波
            poseStack.pushPose();
            poseStack.mulPose(Axis.ZP.rotationDegrees(15.0F));
            drawCrescentArc(poseStack.last().pose(), tess, buf, 3.4F, 0.85F, 1.15F);
            poseStack.popPose();
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    /**
     * 進行方向(+X)に向かって膨らみ、両端が鋭く尖った三日月型の斬撃弧を描画する。
     */
    private static void drawCrescentArc(Matrix4f mat, Tesselator tess, BufferBuilder buf,
                                        float radius, float thickness, float forwardCurve) {
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int segs = 16;
        for (int i = 0; i < segs; i++) {
            float t0 = i / (float) segs;
            float t1 = (i + 1) / (float) segs;
            float a0 = Mth.lerp(t0, -1.15F, 1.15F);
            float a1 = Mth.lerp(t1, -1.15F, 1.15F);

            float taper0 = Mth.sin(t0 * (float) Math.PI);
            float taper1 = Mth.sin(t1 * (float) Math.PI);

            float y0 = Mth.sin(a0) * radius;
            float y1 = Mth.sin(a1) * radius;
            float xFront0 = Mth.cos(a0) * forwardCurve;
            float xFront1 = Mth.cos(a1) * forwardCurve;

            float xBack0 = xFront0 - thickness * taper0;
            float xBack1 = xFront1 - thickness * taper1;

            // 外側の漆黒オーラ
            buf.vertex(mat, xBack0, y0, 0).color(0.03F, 0.0F, 0.06F, 0.92F).endVertex();
            buf.vertex(mat, xFront0, y0, 0).color(0.55F, 0.05F, 0.25F, 0.92F).endVertex();
            buf.vertex(mat, xFront1, y1, 0).color(0.55F, 0.05F, 0.25F, 0.92F).endVertex();
            buf.vertex(mat, xBack1, y1, 0).color(0.03F, 0.0F, 0.06F, 0.92F).endVertex();

            // 刃先の鋭い白閃光
            float xEdge0 = xFront0 - thickness * 0.22F * taper0;
            float xEdge1 = xFront1 - thickness * 0.22F * taper1;
            buf.vertex(mat, xEdge0, y0, 0.01F).color(1.0F, 0.95F, 1.0F, 0.95F).endVertex();
            buf.vertex(mat, xFront0, y0, 0.01F).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
            buf.vertex(mat, xFront1, y1, 0.01F).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
            buf.vertex(mat, xEdge1, y1, 0.01F).color(1.0F, 0.95F, 1.0F, 0.95F).endVertex();
        }
        tess.end();
    }
}
