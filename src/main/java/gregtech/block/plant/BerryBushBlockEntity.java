package gregtech.block.plant;

import gregtech.registry.GTBushes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/** Knows what grows on a bush, and how far it is. Twigs grow at the pace of the middle. */
public final class BerryBushBlockEntity extends BlockEntity {
    private static final String BERRY_TAG = "berry";
    private static final String GROWTH_TAG = "growth";
    private static final int PERIOD = 128;
    /** A stage takes so many periods, or half of that in the rain. */
    static final int GROWTH_PER_STAGE = 256;
    /**
     * Without the sky above, it wants full light two blocks above the ground of the bush. The original means 10 or more, but
     * loses everything below 15 while converting it.
     */
    private static final int BRIGHT = 15;

    private @Nullable Item berry;
    private int growth;
    private boolean isOnSoil;
    private boolean mustCheck = true;

    public BerryBushBlockEntity(BlockPos pos, BlockState state) {
        super(GTBushes.BUSH_ENTITY.get(), pos, state);
    }

    /** What it bears, or null if nobody has chosen that yet. */
    public @Nullable Item berry() {
        return berry;
    }

    public void setBerry(Item berry) {
        this.berry = berry;
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    void checkSoon() {
        mustCheck = true;
    }

    void tick(Level level) {
        long phase = level.getGameTime() % PERIOD;
        if (mustCheck || phase == PERIOD / 2) {
            mustCheck = false;
            if (!check(level)) return;
        }
        if (phase == 0) grow(level);
    }

    /** @return false if it is gone */
    private boolean check(Level level) {
        BlockPos above = worldPosition.above();
        if (level.getBlockState(above).is(Blocks.SNOW)) level.removeBlock(above, false);
        Direction side = getBlockState().getValue(BerryBushBlock.PART).side();
        if (side == null) {
            isOnSoil = BerryBushBlock.canGrowOn(level, worldPosition.below());
            return true;
        }
        BlockPos middle = worldPosition.relative(side);
        // Nobody knows what is there, so it stays as it is.
        if (!level.isLoaded(middle)) return true;
        if (level.getBlockEntity(middle) instanceof BerryBushBlockEntity bush) {
            if (bush.berry != null && bush.berry != berry) setBerry(bush.berry);
            isOnSoil = bush.isOnSoil;
            return true;
        }
        isOnSoil = false;
        Block.dropResources(getBlockState(), level, worldPosition, this);
        level.removeBlock(worldPosition, false);
        BerryBushBlock.closeSnow(level, worldPosition);
        return false;
    }

    private void grow(Level level) {
        BlockState state = getBlockState();
        int stage = state.getValue(BerryBushBlock.STAGE);
        if (stage >= Berry.RIPE || !isOnSoil || berry == null) return;
        int steps = 0;
        BlockPos weather = overTheBush(state.getValue(BerryBushBlock.PART));
        if (level.canSeeSky(worldPosition.above())) {
            steps = level.isRaining() && level.getHeight(Heightmap.Types.MOTION_BLOCKING, weather.getX(), weather.getZ()) <= weather.getY() ? 2 : 1;
        } else if (level.getMaxLocalRawBrightness(weather) >= BRIGHT) {
            steps = 1;
        }
        if (steps == 0) return;
        growth += steps;
        if (growth >= GROWTH_PER_STAGE) {
            growth -= GROWTH_PER_STAGE;
            level.setBlockAndUpdate(worldPosition, state.setValue(BerryBushBlock.STAGE, stage + 1));
        }
        setChanged();
    }

    /** Above the middle, where twigs of the bush itself are not in the way. */
    private BlockPos overTheBush(BushPart part) {
        Direction side = part.side();
        if (side == null || side == Direction.DOWN) return worldPosition.above(2);
        return side == Direction.UP ? worldPosition.above() : worldPosition.relative(side).above(2);
    }

    /** Lets time pass, for tests. */
    void setGrowth(int growth) {
        this.growth = growth;
    }

    int growth() {
        return growth;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeBerry(tag);
        tag.putInt(GROWTH_TAG, growth);
    }

    private void writeBerry(CompoundTag tag) {
        if (berry != null) tag.putString(BERRY_TAG, BuiltInRegistries.ITEM.getKey(berry).toString());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(BERRY_TAG));
        berry = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        growth = tag.getInt(GROWTH_TAG);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeBerry(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Its colours depend on the berry, so it has to be drawn again. */
    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (berry != null) components.set(GTBushes.BERRY, berry);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        Item placed = components.get(GTBushes.BERRY);
        if (placed != null) berry = placed;
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(BERRY_TAG);
    }
}
