package gregtech.machine.storage.mass;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Sorts the inventory of whoever clicks it into the mass storages along the aisles in front of it. With something in the
 * hand, only that.
 *
 * <p>It walks along the floor in four directions for as long as there is storage beside it. Its front does not matter.
 */
public final class StorageInserterBlock extends Block {
    private static final int DEPTH = 7;
    private static final int LENGTH = 50;
    private static final int HEIGHT = 8;
    private static final int FIRST_SLOT_AFTER_HOTBAR = 9;

    public StorageInserterBlock(MachineDefinition definition) {
        super(MachineBlock.propertiesOf(definition));
        this.color = definition.parameters().getInt("gt.color");
        this.definition = definition;
    }

    private final int color;
    private final MachineDefinition definition;

    public int color() {
        return color;
    }

    public MachineDefinition definition() {
        return definition;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) new Round(level, player, !held.isEmpty()).walk(pos.relative(hit.getDirection()));
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** One click. Storages that are still empty have to wait until all others had their turn. */
    private record Round(Level level, Player player, boolean onlyHand, List<MassStorageBlockEntity> emptyStorages) {
        Round(Level level, Player player, boolean onlyHand) {
            this(level, player, onlyHand, new ArrayList<>());
        }

        private boolean isDone() {
            return onlyHand && player.getMainHandItem().isEmpty();
        }

        void walk(BlockPos start) {
            BlockPos floor = start.below();
            int depth = 1;
            while (!visitColumn(floor)) {
                if (depth++ == DEPTH) return;
                floor = floor.below();
            }
            Set<Direction> directions = EnumSet.allOf(Direction.class);
            directions.removeIf(direction -> direction.getAxis().isVertical());
            for (int distance = 0; distance < LENGTH && !directions.isEmpty(); distance++) {
                for (Direction direction : List.copyOf(directions)) {
                    if (isDone()) break;
                    if (!visitColumn(floor.relative(direction, distance))) directions.remove(direction);
                }
            }
            for (MassStorageBlockEntity storage : emptyStorages) {
                if (isDone()) break;
                insertInto(storage);
            }
            player.getInventory().setChanged();
        }

        /** @return whether this belongs to an aisle, so that it goes on from here */
        private boolean visitColumn(BlockPos floor) {
            if (!level.isLoaded(floor) || !isFloor(level.getBlockState(floor), floor)) return false;
            boolean isAisle = false;
            for (int height = 1; height < HEIGHT; height++) {
                BlockPos pos = floor.above(height);
                BlockState state = level.getBlockState(pos);
                if (!state.is(BlockTags.WOOL_CARPETS) && !state.getCollisionShape(level, pos).isEmpty()) break;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos beside = pos.relative(side);
                    BlockState neighbour = level.getBlockState(beside);
                    if (neighbour.getBlock() instanceof StorageInserterBlock) {
                        isAisle = true;
                    } else if (level.getBlockEntity(beside) instanceof MassStorageBlockEntity storage
                            && neighbour.getValue(MassStorageBlock.FACING) == side.getOpposite()) {
                        isAisle = true;
                        if (storage.storedKind().isEmpty()) emptyStorages.add(storage);
                        else insertInto(storage);
                        if (isDone()) return true;
                    }
                }
            }
            return isAisle;
        }

        private boolean isFloor(BlockState state, BlockPos pos) {
            return state.isFaceSturdy(level, pos, Direction.UP) || state.isSolidRender(level, pos)
                    || state.getBlock() instanceof SlabBlock || state.getBlock() instanceof StairBlock;
        }

        private void insertInto(MassStorageBlockEntity storage) {
            ItemStack held = player.getMainHandItem();
            held.shrink(storage.insert(held, false));
            if (onlyHand) return;
            for (ItemStack stack : player.getInventory().items.subList(FIRST_SLOT_AFTER_HOTBAR, player.getInventory().items.size())) {
                if (!stack.isEmpty() && !staysWithPlayer(stack) && (!storage.storedKind().isEmpty() || stack.getMaxStackSize() > 1)) {
                    stack.shrink(storage.insert(stack, false));
                }
            }
        }

        /** Torches and ammunition. */
        private static boolean staysWithPlayer(ItemStack stack) {
            if (stack.is(ItemTags.ARROWS) || stack.is(Items.FIRE_CHARGE)) return true;
            if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof BaseTorchBlock torch) return !(torch instanceof RedstoneTorchBlock);
            return MaterialItemLookup.contentOf(stack).filter(content -> content.form().hasTag("PREFIX.AMMO_ALIKE")).isPresent();
        }
    }
}
