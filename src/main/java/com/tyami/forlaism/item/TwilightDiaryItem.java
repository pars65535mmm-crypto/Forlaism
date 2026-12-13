package com.tyami.forlaism.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

/**
 * 黄昏に染まる日記。
 * 滅びゆく世界で、名もなき生存者が書き残した記録と月光の儀式の伝承。
 */
public class TwilightDiaryItem extends Item {

    /** 本文。 */
    private static final String TEXT =
            "これを読み解ける者は、もうどこにもいない。\n" +
            "書くことに意味などないのかもしれない。それでも、ただ何かを書き残したかった。\n" +
            "もし遠い未来、再び人が生まれ、かつてと同じ言葉を紡ぐ日が来るのなら——" +
            "そんな淡い夢に縋るほど、今の世界は絶望に満ちている。\n\n" +
            "かつて、二つの大国が火薬と矢の雨を降らせる凄惨な戦いを始めた。\n" +
            "その狭間にあった小国「ラクトアス」は、穏やかで優れた技術を持つ国だったが、" +
            "戦火の余波に呑まれ、半ば崩れ去ってしまった。\n\n" +
            "国に残された英知は、戦乱を終わらせるための「兵器」を生み出す道を選んだ。\n" +
            "大きすぎれば脆く、弱すぎれば意味をなさない。影に潜み、戦場を覆す存在。\n" +
            "そうして造られたのは、魂を持たぬ鋼の器——人の形を模した機械人形だった。\n\n" +
            "初期型「ALM-So1 フォルティス」は目覚ましい戦果を挙げた。\n" +
            "だが、その輝きこそが破滅の引き金となった。\n" +
            "ラクトアスの底知れぬ技術に恐怖した二つの大国は、密かに手を結び、この小さな国を根絶やしにしようと牙を剥いたのだ。\n\n" +
            "追い詰められた果てに、未完成のまま目覚めさせられた個体——「ノクスラティア」。\n" +
            "月光の剣を携えるはずだったその器には、誰も気づかぬわずかな「綻び」があった。\n" +
            "禁じられたはずの「心」が芽生えてしまったのか、ある夜、その影は氷結の大鎌「フラスラティア」を奪い、闇の中へと姿を消した。\n\n" +
            "混乱の中でラクトアスは滅び、奪われた技術を巡って大国同士もまた争い続け、やがてすべてが灰へと還った。\n\n" +
            "今日、食料を探して廃墟を彷徨っていた私は、黄昏の向こうに揺らめくノクスラティアの影を見た気がした。\n" +
            "影はすぐに消え、ふと足元を見ると、この白紙の日記が落ちていた。\n" +
            "何も残さずに消えていくことだけは、どうしても耐えられなかった。\n" +
            "せめてこの世界に、小さな傷跡だけでも刻みたい。\n\n" +
            "だから私は、あの影が携えていた「月光の剣」の作り方をここに記す。\n" +
            "どうか、いつか誰かがこの日記を拾い上げてくれることを願って——。\n\n" +
            "『銀の満月が天に昇る夜、最も深き冥界の黒より鍛えられし剣を手に取れ。\n" +
            "月光を見上げ、その刃を天へと突き上げるのだ。』";

    /** 見出し。 */
    private static final List<String> HEADERS = List.of(
            "1",
            "2",
            "3",
            "4",
            "5",
            "6"
    );

    public TwilightDiaryItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        level.playSound(player, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);

        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.tyami.forlaism.client.BookScreen.builder()
                            .title("黄昏に染まる日記")
                            .text(TEXT)
                            .headers(HEADERS)
                            .open()
            );
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("名もなき者の生きた証。")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("右クリックで読む")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

}

