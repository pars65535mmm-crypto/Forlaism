package com.tyami.forlaism.block.entity;
import com.tyami.forlaism.registry.BlockEntities;
import com.tyami.forlaism.registry.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
public class ConcentratorBlockEntity extends Tier2MachineBlockEntity {
    public ConcentratorBlockEntity(BlockPos pos, BlockState state) { super(BlockEntities.FORLAISM_CONCENTRATOR.get(), pos, state, s -> s.is(Items.FORLAISM_IRON_ALLOY.get()), new ItemStack(Items.FORLAISM_CONCENTRATED_IRON_ALLOY.get()), 100, 20, 1000, "block.forlaism.forlaism_concentrator"); }

    /** Step 4: 濃縮・洗浄液は FO に加え Forlaism Culture と水も受け入れる。 */
    @Override
    protected boolean isFluidValidForTank(net.minecraftforge.fluids.FluidStack stack) {
        net.minecraft.world.level.material.Fluid f = stack.getFluid();
        return f == com.tyami.forlaism.registry.Fluids.FO.get()
                || f == com.tyami.forlaism.registry.Fluids.FORLAISM_CULTURE.get()
                || f == net.minecraft.world.level.material.Fluids.WATER;
    }
}
