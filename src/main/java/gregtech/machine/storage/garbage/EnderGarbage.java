package gregtech.machine.storage.garbage;

import gregtech.registry.GTStorage;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything that was ever thrown away in a world, in all of its dimensions. A garbage dump can get it back.
 *
 * <p>What has been used up keeps its place until the game is restarted, so that nobody who counts slots gets confused.
 */
public final class EnderGarbage extends SavedData {
    private static final String FILE = "gregtech_ender_garbage";
    private static final String ITEMS = "items";
    private static final String FLUIDS = "fluids";
    private static final String KIND = "kind";
    private static final String COUNT = "count";

    /** Compares stacks by everything but their size. */
    private record ItemKind(ItemStack stack) {
        @Override
        public boolean equals(Object other) {
            return other instanceof ItemKind(ItemStack otherStack) && ItemStack.isSameItemSameComponents(stack, otherStack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(stack);
        }
    }

    /** Some amount of a kind of item. */
    static final class Items {
        private final ItemStack kind;
        private int count;

        private Items(ItemStack kind, int count) {
            this.kind = kind;
            this.count = count;
        }

        /** At most as many as there are. */
        ItemStack stack(int limit) {
            return count == 0 ? ItemStack.EMPTY : kind.copyWithCount(Math.min(limit, count));
        }

        int count() {
            return count;
        }
    }

    /** Some amount of a fluid. */
    static final class Fluid {
        private final FluidStack kind;
        private long amount;

        private Fluid(FluidStack kind, long amount) {
            this.kind = kind;
            this.amount = amount;
        }

        FluidStack stack(int limit) {
            return amount == 0 ? FluidStack.EMPTY : kind.copyWithAmount((int) Math.min(limit, amount));
        }
    }

    private final List<Items> items = new ArrayList<>();
    private final Map<ItemKind, Items> itemsByKind = new HashMap<>();
    private final List<Fluid> fluids = new ArrayList<>();

    private EnderGarbage() {}

    public static EnderGarbage of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(EnderGarbage::new, EnderGarbage::load), FILE);
    }

    /** Remembers a stack. The caller has to get rid of it. */
    public void add(ItemStack stack) {
        // The way to the garbage must not lie in the garbage.
        if (stack.isEmpty() || stack.is(GTStorage.GARBAGE_DUMP.asItem())) return;
        add(stack, stack.getCount());
        setDirty();
    }

    private void add(ItemStack stack, int count) {
        ItemStack kind = stack.copyWithCount(1);
        Items found = itemsByKind.computeIfAbsent(new ItemKind(kind), key -> {
            Items added = new Items(kind, 0);
            items.add(added);
            return added;
        });
        found.count = (int) Math.min(Integer.MAX_VALUE, (long) found.count + count);
    }

    public void add(FluidStack fluid) {
        if (fluid.isEmpty()) return;
        add(fluid, fluid.getAmount());
        setDirty();
    }

    private void add(FluidStack fluid, long amount) {
        Fluid found = fluids.stream().filter(candidate -> FluidStack.isSameFluidSameComponents(candidate.kind, fluid)).findFirst().orElse(null);
        if (found == null) {
            found = new Fluid(fluid.copyWithAmount(FluidType.BUCKET_VOLUME), 0);
            fluids.add(found);
        }
        found.amount = found.amount > Long.MAX_VALUE - amount ? Long.MAX_VALUE : found.amount + amount;
    }

    List<Items> items() {
        return items;
    }

    List<Fluid> fluids() {
        return fluids;
    }

    void take(Items from, int count) {
        from.count -= count;
        setDirty();
    }

    void take(Fluid from, int amount) {
        from.amount -= amount;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag itemList = new ListTag();
        for (Items item : items) {
            if (item.count > 0) itemList.add(entry(item.kind.save(registries), item.count));
        }
        ListTag fluidList = new ListTag();
        for (Fluid fluid : fluids) {
            if (fluid.amount > 0) fluidList.add(entry(fluid.kind.save(registries), fluid.amount));
        }
        tag.put(ITEMS, itemList);
        tag.put(FLUIDS, fluidList);
        return tag;
    }

    private static CompoundTag entry(Tag kind, long count) {
        CompoundTag entry = new CompoundTag();
        entry.put(KIND, kind);
        entry.putLong(COUNT, count);
        return entry;
    }

    static EnderGarbage load(CompoundTag tag, HolderLookup.Provider registries) {
        EnderGarbage garbage = new EnderGarbage();
        for (Tag element : tag.getList(ITEMS, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            ItemStack kind = ItemStack.parseOptional(registries, entry.getCompound(KIND));
            if (!kind.isEmpty()) garbage.add(kind, (int) entry.getLong(COUNT));
        }
        for (Tag element : tag.getList(FLUIDS, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            FluidStack kind = FluidStack.parseOptional(registries, entry.getCompound(KIND));
            if (!kind.isEmpty()) garbage.add(kind, entry.getLong(COUNT));
        }
        return garbage;
    }
}
