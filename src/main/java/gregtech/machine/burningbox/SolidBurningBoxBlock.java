package gregtech.machine.burningbox;

import gregtech.machine.MachineDefinition;
import gregtech.registry.GTMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Burns solid fuel. It has no screen: everything happens by clicking its front. */
public final class SolidBurningBoxBlock extends BurningBoxBlock {
    private static final int PARTICLE_CHANCE = 4;

    public SolidBurningBoxBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolidBurningBoxBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, GTMachines.SOLID_BURNING_BOX_ENTITY.get(), level.isClientSide
                ? (tickLevel, pos, tickState, box) -> BurningParticles.spawn(tickLevel, pos, tickState, PARTICLE_CHANCE)
                : (tickLevel, pos, tickState, box) -> box.tick(tickLevel, pos, tickState));
    }

    @Override
    protected ItemInteractionResult useItemOnFront(Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SolidBurningBoxBlockEntity box) {
            box.handAccess().useItem(player, hand);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useEmptyHandOnFront(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SolidBurningBoxBlockEntity box) {
            box.handAccess().useEmptyHand(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
