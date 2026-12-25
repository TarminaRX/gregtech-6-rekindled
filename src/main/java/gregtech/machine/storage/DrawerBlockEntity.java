package gregtech.machine.storage;

import gregtech.machine.RelativeSide;
import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/** 36 slots for each of the four drawers. Pipes reach all of them, or only the two next to them. */
public final class DrawerBlockEntity extends ContainerBlockEntity implements ConnectedInventory.OfSlots {
    static final int DRAWERS = 4;
    static final int SLOTS_PER_DRAWER = 36;
    private static final String SIDED = "sided_access";

    private final Map<RelativeSide, IItemHandler> bySide = new EnumMap<>(RelativeSide.class);
    private boolean isSided;

    public DrawerBlockEntity(BlockPos pos, BlockState state) {
        super(GTStorage.DRAWER_ENTITY.get(), pos, state, DRAWERS * SLOTS_PER_DRAWER);
        bySide.put(RelativeSide.TOP, drawers(0, 1));
        bySide.put(RelativeSide.BOTTOM, drawers(2, 3));
        bySide.put(RelativeSide.LEFT, drawers(0, 2));
        bySide.put(RelativeSide.RIGHT, drawers(1, 3));
    }

    private IItemHandler drawers(int... numbers) {
        return new CombinedInvWrapper(Arrays.stream(numbers).mapToObj(number ->
                new RangedWrapper(inventory(), number * SLOTS_PER_DRAWER, (number + 1) * SLOTS_PER_DRAWER)).toArray(IItemHandlerModifiable[]::new));
    }

    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        if (!isSided || side == null) return inventory();
        return bySide.getOrDefault(relative(getBlockState().getValue(DrawerBlock.FACING), side), inventory());
    }

    /** If it faces up or down, the original numbers its sides as if nothing was turned. */
    private static RelativeSide relative(Direction front, Direction side) {
        if (front.getAxis().isHorizontal()) return RelativeSide.of(front, side);
        return switch (side) {
            case DOWN -> RelativeSide.BOTTOM;
            case UP -> RelativeSide.TOP;
            case NORTH -> RelativeSide.LEFT;
            case SOUTH -> RelativeSide.FRONT;
            case WEST -> RelativeSide.RIGHT;
            case EAST -> RelativeSide.BACK;
        };
    }

    boolean toggleSides() {
        isSided = !isSided;
        setChanged();
        invalidateCapabilities();
        return isSided;
    }

    void open(Player player, int drawer) {
        SlotsMenu.open(player, this, SlotsMenu.Layout.DRAWER, drawer * SLOTS_PER_DRAWER);
    }

    @Override
    public IItemHandlerModifiable connectedSlots() {
        return inventory();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (isSided) tag.putBoolean(SIDED, true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        isSided = tag.getBoolean(SIDED);
    }
}
