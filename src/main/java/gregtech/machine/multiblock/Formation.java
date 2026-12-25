package gregtech.machine.multiblock;

import gregtech.registry.GTMultiblocks;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongPredicate;

/**
 * Knows whether a large machine is complete, and which parts belong to it. Every main block has one.
 *
 * <p>As in the original, a machine also takes the parts it finds while others are still missing. A part that belongs to
 * another machine does not count.
 */
public final class Formation {
    /** Whoever helps to build reaches this far from the block they clicked. */
    private static final int BUILDING_REACH = 1;

    private record Place(BlockPos pos, Structure.Content content) {}

    private final BlockEntity main;
    private final MultiblockMain machine;
    private final LongSet claimed = new LongOpenHashSet();
    /** Everything the machine is made of. Null until it is needed. */
    private @Nullable LongSet places;
    private boolean formed;
    private boolean changed;
    private boolean turned;
    private boolean checking;
    private boolean started;

    public <T extends BlockEntity & MultiblockMain> Formation(T main) {
        this.main = main;
        this.machine = main;
    }

    /** Whether the machine is complete. This only looks at the world if something has changed. */
    public boolean isFormed() {
        return changed ? check() : formed;
    }

    /** Looks at every block, and takes the parts that are free. If some of it is not loaded, nothing changes. */
    public boolean check() {
        if (!(main.getLevel() instanceof ServerLevel level) || checking || main.isRemoved()) return formed;
        changed = false;
        List<Place> all = places(machine.structure());
        for (Place place : all) if (!level.isLoaded(place.pos)) return formed;

        checking = true;
        try {
            places = new LongOpenHashSet(all.size());
            all.forEach(place -> places.add(place.pos.asLong()));
            releaseWhere(pos -> !places.contains(pos));
            boolean complete = true;
            for (Place place : all) complete &= take(level, place);
            if (complete != formed || !started) {
                formed = complete;
                started = true;
                main.setChanged();
                announce(level);
            }
        } finally {
            checking = false;
        }
        return formed;
    }

    private boolean take(ServerLevel level, Place place) {
        return switch (place.content) {
            case Structure.Air air -> level.getBlockState(place.pos).isAir();
            case Structure.Part wanted -> {
                boolean mine = level.getBlockEntity(place.pos) instanceof MultiblockPartBlockEntity part
                        && wanted.numbers().contains(part.number())
                        && part.claim(machine, main.getBlockPos(), wanted.design(), wanted.role());
                if (mine) claimed.add(place.pos.asLong());
                yield mine;
            }
        };
    }

    /** Has to be called every tick, before the machine does anything. */
    public void tick() {
        if (!turned) return;
        turned = false;
        check();
    }

    /** A part came or went. As in the original, the machine looks at it the next time it matters. */
    public void onChange() {
        changed = true;
    }

    /** Has to be called when the front is on another side, because other blocks belong to the machine then. */
    public void onTurned() {
        changed = true;
        turned = true;
    }

    /** Whether a block is one of the places of this machine, no matter what is there. */
    public boolean contains(BlockPos pos) {
        if (places == null || turned) {
            places = new LongOpenHashSet();
            places(machine.structure()).forEach(place -> places.add(place.pos.asLong()));
        }
        return places.contains(pos.asLong());
    }

    /** Lets go of all parts. Has to be called when the main block is gone. */
    public void release() {
        releaseWhere(pos -> true);
        formed = false;
    }

    private void releaseWhere(LongPredicate condition) {
        Level level = main.getLevel();
        for (LongIterator all = claimed.iterator(); all.hasNext(); ) {
            long packed = all.nextLong();
            if (!condition.test(packed)) continue;
            all.remove();
            BlockPos pos = BlockPos.of(packed);
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof MultiblockPartBlockEntity part) part.release(main.getBlockPos());
        }
    }

    /** Has to be called when the main block is no longer loaded, so that nothing goes on using it through its parts. */
    public void disconnect() {
        if (main.getLevel() instanceof ServerLevel level) announce(level);
    }

    /** Pipes and wires at the parts have to ask again what is there. */
    private void announce(ServerLevel level) {
        claimed.forEach(pos -> level.invalidateCapabilities(BlockPos.of(pos)));
    }

    // Building

    /**
     * Puts missing parts from the inventory of a player into their places.
     *
     * @param clicked only places next to this one are filled
     * @return how many parts it was
     */
    public int build(ServerPlayer player, BlockPos clicked) {
        int built = 0;
        for (Place place : places(machine.structure())) {
            if (place.pos.distChessboard(clicked) <= BUILDING_REACH && place.content instanceof Structure.Part wanted
                    && build(player, place.pos, wanted)) built++;
        }
        if (built > 0) check();
        return built;
    }

    private static boolean build(ServerPlayer player, BlockPos pos, Structure.Part wanted) {
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(pos) || !canReplace(level.getBlockState(pos)) || !level.mayInteract(player, pos)) return false;
        ItemStack stack = findPart(player, wanted);
        if (stack.isEmpty() || !player.mayUseItemAt(pos, Direction.UP, stack)) return false;
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        level.setBlockAndUpdate(pos, ((BlockItem) stack.getItem()).getBlock().defaultBlockState());
        if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
            before.restore();
            return false;
        }
        stack.consume(1, player);
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 1, 1);
        return true;
    }

    private static ItemStack findPart(ServerPlayer player, Structure.Part wanted) {
        Inventory inventory = player.getInventory();
        for (int slot = inventory.getContainerSize() - 1; slot >= 0; slot--) {
            ItemStack stack = inventory.getItem(slot);
            if (partNumber(stack) >= 0 && wanted.numbers().contains(partNumber(stack))) return stack;
        }
        return player.hasInfiniteMaterials()
                ? new ItemStack(GTMultiblocks.part(wanted.numbers().stream().min(Integer::compare).orElseThrow())) : ItemStack.EMPTY;
    }

    /** The number of the part that an item is, or -1. */
    static int partNumber(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof MultiblockPartBlock part ? part.number() : -1;
    }

    /** Plants, snow, fire and leaves are in nobody's way, but water is. */
    private static boolean canReplace(BlockState state) {
        Block block = state.getBlock();
        return state.isAir() || block instanceof BushBlock || block instanceof SnowLayerBlock || block instanceof BaseFireBlock || state.is(BlockTags.LEAVES);
    }

    // Places

    private List<Place> places(Structure structure) {
        List<Place> all = new ArrayList<>(structure.cells().size());
        for (Structure.Cell cell : structure.cells()) all.add(new Place(at(cell.right(), cell.up(), cell.back()), cell.content()));
        return all;
    }

    /** Turns a place in a {@link Structure} into one in the world. */
    public BlockPos at(int right, int up, int back) {
        return at(main.getBlockPos(), frontOf(main.getBlockState()), right, up, back);
    }

    /** @param front null if the machine has none */
    static BlockPos at(BlockPos main, @Nullable Direction front, int right, int up, int back) {
        boolean turns = front != null && front.getAxis().isHorizontal();
        Direction away = turns ? front.getOpposite() : Direction.SOUTH;
        Direction toTheRight = turns ? away.getClockWise() : Direction.EAST;
        return main.above(up).relative(away, back).relative(toTheRight, right);
    }

    /** Whether the front is on another side now. */
    static boolean isTurned(BlockState before, BlockState now) {
        return frontOf(before) != frontOf(now);
    }

    private static @Nullable Direction frontOf(BlockState state) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        return state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING) : null;
    }

    // Saving

    public void save(CompoundTag tag) {
        tag.putBoolean("formed", formed);
    }

    public void load(CompoundTag tag) {
        formed = tag.getBoolean("formed");
    }
}
