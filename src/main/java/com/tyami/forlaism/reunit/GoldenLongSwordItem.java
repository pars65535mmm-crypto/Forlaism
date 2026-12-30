package com.tyami.forlaism.reunit;

import com.tyami.watelib.client.AnimatedItemRenderer;
import com.tyami.watelib.item.IAnimatedItemVisual;
import com.tyami.watelib.item.IAnimatedTextItem;
import com.tyami.watelib.text.AnimatedText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

public class GoldenLongSwordItem extends SwordItem implements IAnimatedTextItem, IAnimatedItemVisual {

    public static final Tier LONG_GOLD_TIER = new Tier() {
        @Override
        public int getUses() {
            return 100; // 耐久値 100
        }

        @Override
        public float getSpeed() {
            return 12.0F;
        }

        @Override
        public float getAttackDamageBonus() {
            return 0.0F;
        }

        @Override
        public int getLevel() {
            return 0;
        }

        @Override
        public int getEnchantmentValue() {
            return 22;
        }

        @Override
        @Nonnull
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.GOLD_INGOT);
        }
    };

    public GoldenLongSwordItem() {
        // 攻撃力 10 (1 + 9) / 攻撃速度 0.6 (4.0 - 3.4F)
        super(LONG_GOLD_TIER, 9, -3.4F, new Properties());
    }

    @Override
    public AnimatedText createAnimatedName(ItemStack stack) {
        return AnimatedText.of("長い金の剣")
                .gradient(0x141000, 0xB8860B, 0x2A2000)          // 黒っぽい → 金 → 暗い金
                .metallic(0x141000, 0xB8860B, 0xFFE9A8, 0.8f)    // 1.0.7: 静かな鏡面きらめき
                .pulseGlow(0x40DAA520, 1, 0.9f, 0.35f);          // 1.0.7: 半径1のほのかなグロー
    }

    @Override
    public AnimatedText createAnimatedTooltip(ItemStack stack, int lineIndex) {
        if (lineIndex == 1) {
            return AnimatedText.of("金の長剣")
                    .withColor(0xD4AF37)
                    .sparkle(0xFFF2B0, 1.0f, 0.05f);   // 速度・密度を抑えてチラつかせ
        }
        return null;
    }

    @Override
    public AnimatedItemRenderer.Visual createVisual(ItemStack stack) {
        return new AnimatedItemRenderer.Visual(
                1.5f,       // sway: 1.5度だけ
                0.004f,     // shake: ほぼ気づかないレベル
                0.004f,     // wave
                0x60B8860B, // 金の縁取り（アルファ0x60で控えめ）
                1,          // 半径1px
                2.0f        // speed
        );
    }

    @Override
    public void appendHoverText(@Nonnull ItemStack stack, @Nullable Level level, @Nonnull List<Component> tooltip, @Nonnull TooltipFlag flag) {
        tooltip.add(Component.literal("金の長剣"));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
