package gregtech.machine.rotation;

import gregtech.machine.MachineDefinition;
import gregtech.registry.GTRotation;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.List;

/**
 * Makes rotation four times slower and four times as strong, from its front to its back. The other way round, it makes
 * it faster instead, once a monkey wrench has reversed it.
 */
public final class RotationTransformerBlock extends RotationConverterBlock {
    /** Whether it was last turned counterclockwise, which its picture shows. */
    public static final BooleanProperty COUNTERCLOCKWISE = BooleanProperty.create("counterclockwise");

    public RotationTransformerBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(COUNTERCLOCKWISE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COUNTERCLOCKWISE);
    }

    @Override
    protected BlockEntityType<? extends RotationConverterBlockEntity> entityType() {
        return GTRotation.TRANSFORMER_ENTITY.get();
    }

    @Override
    public boolean hasShaft(BlockState state, Direction side) {
        return side.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RotationTransformerBlockEntity(pos, state);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof RotationTransformerBlockEntity transformer)) return 0;
        if (tool == ToolTypes.MONKEY_WRENCH) transformer.reverse();
        else if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        ToolTarget.tell(context, transformer.process().isReversed() ? "rotation.reversed" : "rotation.normal");
        return tool == ToolTypes.MONKEY_WRENCH ? Hammerable.NORMAL_EFFORT : LOOKING;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        RotationTooltips.addTransformer(createProcess(), lines);
    }
}
