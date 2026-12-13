package com.tyami.forlaism.screen;

import com.tyami.forlaism.block.entity.SlumberGeneratorBlockEntity;
import com.tyami.forlaism.registry.MenuTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;

/**
 * 微睡生成機メニュー。中央に出力スロット、右外付けパネルにアップグレード3枠を配置。
 */
public class SlumberGeneratorMenu extends BaseIndustrialMenu {

    public SlumberGeneratorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, (SlumberGeneratorBlockEntity) inv.player.level().getBlockEntity(buf.readBlockPos()), emptyData());
    }

    public SlumberGeneratorMenu(int id, Inventory inv, SlumberGeneratorBlockEntity be, ContainerData data) {
        super(MenuTypes.SLUMBER_GENERATOR_MENU.get(), id, inv, be, data,
                0, 0, 80, 35,
                IMAGE_WIDTH + UpgradePanelHelper.SLOT_OFFSET_X + 1,
                UpgradePanelHelper.SLOT_OFFSET_Y + 1);
    }
}
