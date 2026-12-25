package gregtech.item;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The content of {@link UsbData#BLUEPRINT}, which is the same on a stick and on paper.
 *
 * @param grid   nine stacks of at most one piece, row by row
 * @param result what it makes, or an empty stack if that is not known
 */
public record Blueprint(List<ItemStack> grid, ItemStack result) {
    private static final String GRID = "grid";
    private static final String RESULT = "result";
    public static final int WIDTH = 3;
    private static final int SIZE = WIDTH * WIDTH;

    public Blueprint {
        if (grid.size() != SIZE) throw new IllegalArgumentException("A crafting grid has " + SIZE + " places, not " + grid.size());
        grid = grid.stream().map(stack -> stack.copyWithCount(1)).toList();
    }

    public CompoundTag write(HolderLookup.Provider registries) {
        ListTag places = new ListTag();
        grid.forEach(stack -> places.add(stack.saveOptional(registries)));
        CompoundTag content = new CompoundTag();
        content.put(GRID, places);
        content.put(RESULT, result.saveOptional(registries));
        return content;
    }

    /** Empty if there is no recipe in it. */
    public static Optional<Blueprint> read(HolderLookup.Provider registries, CompoundTag content) {
        ListTag places = content.getList(GRID, Tag.TAG_COMPOUND);
        if (places.size() != SIZE) return Optional.empty();
        List<ItemStack> grid = new ArrayList<>();
        for (int place = 0; place < SIZE; place++) grid.add(ItemStack.parseOptional(registries, places.getCompound(place)));
        return Optional.of(new Blueprint(grid, ItemStack.parseOptional(registries, content.getCompound(RESULT))));
    }
}
