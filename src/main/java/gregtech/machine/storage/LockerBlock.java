package gregtech.machine.storage;

import gregtech.energy.ElectricPort;
import gregtech.machine.MachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** Swaps the armor in it for the one that a player wears, with a click on its front. */
public class LockerBlock extends ContainerBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    /** Charges what is in it with any kind of energy. */
    public static final class Charging extends LockerBlock implements ElectricPort {
        public Charging(MachineDefinition definition) {
            super(definition);
        }

        @Override
        public boolean hasTerminal(BlockState state, Direction side) {
            return true;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new LockerBlockEntity.Charging(pos, state);
        }
    }

    public LockerBlock(MachineDefinition definition) {
        super(definition);
    }

    /** The original allows them in front as well, where they are in the way of nothing but the picture. */
    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return true;
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, facingTowardsPlayer(context));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LockerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (hit.getDirection() != state.getValue(FACING)) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LockerBlockEntity locker) locker.swap(player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(toolTooltip("facing"));
    }
}
