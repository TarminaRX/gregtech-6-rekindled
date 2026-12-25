package gregtech.machine.storage.shelf;

import gregtech.machine.MachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Carries nine kinds of bottles. A click takes out the one below it, or puts one in. */
public final class BottleCrateBlock extends OpenShelfBlock {
    private static final int PLACES_PER_ROW = 3;
    /** Where the second and third bottle begin, in sixteenths. */
    private static final double SECOND = 5.5;
    private static final double THIRD = 10.5;
    private static final double BLOCK = 16;
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 6, 16);
    private static final VoxelShape COLLISION = box(0, 0, 0, 16, 10, 16);

    public BottleCrateBlock(MachineDefinition definition, @Nullable ShelfWood wood) {
        super(definition, wood);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BottleCrateBlockEntity(pos, state);
    }

    /** @param where from 0 to 1 in each direction */
    static int slotAt(Vec3 where) {
        return place(where.x * BLOCK) + PLACES_PER_ROW * place(where.z * BLOCK);
    }

    private static int place(double position) {
        return position < SECOND ? 0 : position < THIRD ? 1 : 2;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BottleCrateBlockEntity crate) {
            int slot = slotAt(hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)));
            if (crate.stacks().get(slot).isEmpty()) crate.put(player, slot);
            else crate.take(player, slot);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
