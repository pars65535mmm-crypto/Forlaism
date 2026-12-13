package com.tyami.forlaism.recipe;

import com.tyami.forlaism.registry.Items;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** 上位儀式の完成時だけ発生する演出。 */
public final class AltarCraftEffects {
    private AltarCraftEffects() {}

    public static void play(ServerLevel level, net.minecraft.core.BlockPos pos, ItemStack output) {
        int color = 0x7DE8FF;
        if (output.is(Items.TRIAL_HALO.get())) color = 0x4A9DFF;
        if (output.is(Items.HALO_OF_THE_FIRMAMENT.get())) color = 0xFF9A2E;
        if (output.is(Items.MINION_HALO.get())) color = 0x9B6DFF;
        if (output.is(Items.GAMING_MASTER_BLADE.get())) color = 0xFF36D8;
        if (output.getItem() instanceof com.tyami.forlaism.item.RitualRecipeBookItem) color = 0xE6C85C;

        float r = ((color >> 16) & 255) / 255.0F;
        float g = ((color >> 8) & 255) / 255.0F;
        float b = (color & 255) / 255.0F;
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(r, g, b), 1.8F);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.3;
        double z = pos.getZ() + 0.5;
        for (int i = 0; i < 48; i++) {
            double angle = i * Math.PI * 2.0 / 48.0;
            level.sendParticles(dust, x + Math.cos(angle) * 2.4, y,
                    z + Math.sin(angle) * 2.4, 1, 0, 0.08, 0, 0.02);
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH, x, y, z, 2, 0, 0, 0, 0);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, x, y, z, 36, .5, .7, .5, .08);
        level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.1F, 0.8F);
    }
}
