package gregtech.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/** The content of {@link UsbData#CANVAS}. */
public final class CanvasPicture {
    private static final String STATE = "state";
    private static final String BLOCK = "block";

    private CanvasPicture() {}

    public static CompoundTag write(BlockState state) {
        CompoundTag content = new CompoundTag();
        content.putString(BLOCK, BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        content.put(STATE, NbtUtils.writeBlockState(state));
        return content;
    }

    /** Empty if there is no such block anymore. */
    public static Optional<BlockState> read(CompoundTag content) {
        if (!content.contains(STATE, Tag.TAG_COMPOUND)) return Optional.empty();
        BlockState state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), content.getCompound(STATE));
        return state.isAir() ? Optional.empty() : Optional.of(state);
    }
}
