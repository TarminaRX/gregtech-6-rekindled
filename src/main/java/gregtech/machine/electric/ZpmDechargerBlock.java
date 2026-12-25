package gregtech.machine.electric;

import gregtech.machine.MachineDefinition;
import gregtech.machine.electric.PowerCellType.Shape;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A battery box for a single ZPM, which sticks in its back. Nothing charges one, so it only gives. */
public final class ZpmDechargerBlock extends BatteryBoxBlock {
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");

    public ZpmDechargerBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(LOADED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LOADED);
    }

    @Override
    boolean takes(ItemStack stack) {
        return stack.getItem() instanceof PowerCellItem cell && cell.type().shape() == Shape.ZPM;
    }

    @Override
    boolean takesFromPipes(ItemStack stack) {
        return takes(stack);
    }

    @Override
    BlockState show(BlockState state, Activity activity, boolean isEmpty) {
        return super.show(state, activity, isEmpty).setValue(LOADED, !isEmpty);
    }
}
