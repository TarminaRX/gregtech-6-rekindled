package gregtech.machine.rotation;

import gregtech.machine.MachineDefinition;
import gregtech.registry.GTRotation;
import gregtech.tool.ToolProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Is turned from any of its four sides, and strikes in front and behind. While one end pushes, the other one pulls. */
public final class RotationEngineBlock extends RotationConverterBlock {
    public RotationEngineBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    protected BlockEntityType<? extends RotationConverterBlockEntity> entityType() {
        return GTRotation.ROTATION_ENGINE_ENTITY.get();
    }

    @Override
    public boolean hasShaft(BlockState state, Direction side) {
        return side.getAxis() != state.getValue(FACING).getAxis();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RotationEngineBlockEntity(pos, state);
    }

    /** A wrench turns it. There is nothing else to set. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        RotationTooltips.addEngine(createProcess(), lines);
    }
}
