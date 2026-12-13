package com.tyami.forlaism.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

/** 儀式祭壇でのみ作れる、上位アイテムの製法書。 */
public class RitualRecipeBookItem extends Item {
    public enum Kind { TRIAL, ADVENT, FIRMAMENT, MINION, GMB }

    private final Kind kind;

    public RitualRecipeBookItem(Properties properties, Kind kind) {
        super(properties.stacksTo(1));
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> openBook(kind));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void openBook(Kind kind) {
        String title;
        String text;
        List<String> headers;
        int palette;
        switch (kind) {
            case TRIAL -> {
                title = "試行乃光輪・儀式書";
                headers = List.of("本の作り方", "7×7配置", "記号表", "完成素材");
                text = "この本の作り方\n儀式祭壇で以下を投入する。\nヒヒイロカネ ×1 / 本 ×1 / アメジストの欠片 ×4 / クォーツ ×8\n\n試行乃光輪・7×7配置\n HHHHH \nH CQA H\nHCEAECH\nHQNBNQH\nHCEAECH\nH CQA H\n HHHHH \n\n記号表\nH=ヒヒイロカネ  C=フォラリスクリスタル\nA=アメジスト  E=エンダーアイ\nQ=クォーツブロック  N=ネザースター\nB=試行乃光輪・儀式書\n\n完成素材\nヒヒイロカネ×20 / フォラリスクリスタル×6 / アメジスト×4 / エンダーアイ×4 / クォーツブロック×4 / ネザースター×1 / 本×1\n\n最初の光輪。空白も配置の一部である。";
                palette = 0xFF4A7FA8;
            }
            case ADVENT -> {
                title = "界臨の光輪・儀式書";
                headers = List.of("本の作り方", "7×7配置", "記号表", "完成素材");
                text = "この本の作り方\n儀式祭壇で以下を投入する。\nヒヒイロカネ ×2 / 本 ×1 / エンダーパール ×4 / グロウストーンダスト ×8\n\n界臨の光輪・7×7配置\n HHHHH \nH EGE H\nHEFEFEH\nHGBNPGH\nHEFEFEH\nH EGE H\n HHHHH \n\n記号表\nH=ヒヒイロカネ  E=エンダーパール\nF=フォラリススターコア  G=グロウストーンダスト\nN=ネザースター  P=フォトンクリスタル\nB=界臨の光輪・儀式書\n\n完成素材\nヒヒイロカネ×20 / エンダーパール×8 / フォラリススターコア×4 / グロウストーンダスト×4 / ネザースター×1 / フォトンクリスタル×1 / 本×1\n\n中心の光を、星核とフォトンで固定する。";
                palette = 0xFF3B6075;
            }
            case FIRMAMENT -> {
                title = "天宇の光輪・儀式書";
                headers = List.of("本の作り方", "7×7配置", "記号表", "完成素材");
                text = "この本の作り方\n儀式祭壇で以下を投入する。\nヒヒイロカネ ×4 / 界臨の光輪・儀式書 ×1 / ネザースター ×1 / ブレイズロッド ×2\n\n天宇の光輪・7×7配置\n HHHHH \nHSSRRRH\nHCNBDHH\nHRADARH\nHCNBDHH\nHSSRRRH\n HHHHH \n\n記号表\nH=ヒヒイロカネ  S=フォラリススターコア\nR=ブレイズロッド  C=フォラリスクリスタル\nN=ネザースター  B=天宇の光輪・儀式書\nD=ダイヤモンドブロック  A=界臨の光輪\n\n完成素材\nヒヒイロカネ×22 / フォラリススターコア×4 / ブレイズロッド×12 / フォラリスクリスタル×2 / ネザースター×2 / 天宇の光輪・儀式書×2 / ダイヤモンドブロック×3 / 界臨の光輪×2\n\n界臨の光輪を核に、天宇の火を外周へ継承させる。";
                palette = 0xFF7A451B;
            }
            case MINION -> {
                title = "眷属の光輪・儀式書";
                headers = List.of("本の作り方", "7×7配置", "記号表", "完成素材");
                text = "この本の作り方\n儀式祭壇で以下を投入する。\nヒヒイロカネ ×1 / 本 ×1 / 骨 ×8 / ガストの涙 ×1\n\n眷属の光輪・7×7配置\n HHHHH \nHOOCOOH\nHOEGEYH\nHOYBYOH\nHOEGEYH\nHOOCOOH\n HHHHH \n\n記号表\nH=ヒヒイロカネ  O=骨ブロック\nC=フォラリスクリスタル  E=エンダーアイ\nG=ガストの涙  Y=金ブロック\nB=眷属の光輪・儀式書\n\n完成素材\nヒヒイロカネ×20 / 骨ブロック×12 / フォラリスクリスタル×2 / エンダーアイ×4 / ガストの涙×2 / 金ブロック×3 / 眷属の光輪・儀式書×1\n\n骨の輪は眷属を囲う檻であり、中央の書は誓約である。";
                palette = 0xFF49366E;
            }
            default -> {
                title = "GMB・極書聖典";
                headers = List.of("本の作り方", "7×7配置", "記号表", "完成素材");
                text = "この本の作り方\n儀式祭壇で以下を投入する。\nヒヒイロカネ ×8 / 天宇の光輪・儀式書 ×1 / ネザースター ×2 / ダイヤモンド ×8\n\nGMB・7×7配置\n HHHHH \nHSSDEDH\nHENPNPH\nHDNFBEH\nHENPNPH\nHSSDEDH\n HHHHH \n\n記号表\nH=ヒヒイロカネ  S=フォラリススターコア\nD=ダイヤモンドブロック  E=エコーシャード\nN=ネザースター  P=フォトンクリスタル\nF=天宇の光輪  B=GMB・極書聖典\n\n完成素材\nヒヒイロカネ×20 / フォラリススターコア×4 / ダイヤモンドブロック×5 / エコーシャード×5 / ネザースター×5 / フォトンクリスタル×4 / 天宇の光輪×1 / GMB・極書聖典×1\n\nこれは通常クラフトを拒む最終儀式。完成時、祭壇は虹色の断絶を起こす。";
                palette = 0xFF3A164F;
            }
        }
        com.tyami.forlaism.client.BookScreen.builder()
                .title(title).text(text).headers(headers)
                .palette(0xFFEFE0BC, 0xFFC9B58A, 0xFF8B6F3E,
                        0xFF4A3520, 0xFF7A6248, palette, 0xFF7A285A, 0xFFD6B24C)
                .open();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("右クリックで儀式レシピを読む").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("儀式祭壇でのみ作成可能").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) { return true; }
}
