package com.tyami.forlaism.screen;

import com.tyami.forlaism.block.entity.Tier2MachineBlockEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;

/** Tier 2 加工機械の統一メニュー。{@link BaseIndustrialMenu} を継承。 */
public class Tier2MachineMenu extends BaseIndustrialMenu {

    /** クライアント側ファクトリ。 */
    public Tier2MachineMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, beFromBuf(inv, buf), emptyData());
    }

    private static Tier2MachineBlockEntity beFromBuf(Inventory inv, FriendlyByteBuf buf) {
        return (Tier2MachineBlockEntity) inv.player.level().getBlockEntity(buf.readBlockPos());
    }

    /** 既存レイアウト: 入力 62,35 / 出力 116,35 / アップグレードは右外付けパネルに縦並び。 */
    public Tier2MachineMenu(MenuType<?> type, int id, Inventory inv, Tier2MachineBlockEntity be, ContainerData data) {
        super(type, id, inv, be, data, 62, 35, 116, 35, IMAGE_WIDTH + UpgradePanelHelper.SLOT_OFFSET_X + 1, UpgradePanelHelper.SLOT_OFFSET_Y + 1);
    }

    /** 後方互換コンストラクタ（MenuType 自動判定）。 */
    public Tier2MachineMenu(int id, Inventory inv, Tier2MachineBlockEntity be, ContainerData data) {
        this(Tier2MachineBlockEntity.menuTypeFor(be), id, inv, be, data);
    }

    /** 後方互換: メニュータイプ判定。 */
    public static MenuType<?> menuType(Tier2MachineBlockEntity be) { return Tier2MachineBlockEntity.menuTypeFor(be); }
}
