package gregtech.recipe.viewer;

import gregtech.GregTech;
import gregtech.item.FluidDisplayItem;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeOutput;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import java.util.Set;
import java.util.LinkedHashSet;

/**
 * Every recipe that the viewer shows, found by what it makes and by what it uses.
 *
 * <p>There are about 700,000 of them, and as objects they would take gigabytes. Here each one is a few dozen bytes in a
 * single array, written with the codecs of the network, and becomes an object again only when somebody looks at it. The
 * numbers of the recipes of one map follow each other, so a page only needs the part of a list between two numbers.
 */
public final class RecipeIndex {
    private static final int NONE = -1;

    private final List<ViewedMap> maps;
    private final RegistryAccess registries;
    private final byte[] data;
    /** Where each recipe starts in {@link #data}, and one more for the end of the last. */
    private final int[] offsets;
    /** The number of the first recipe of each map, and one more for the end. */
    private final int[] mapStarts;
    /** By {@link Item} or {@link Fluid}, sorted. */
    private final Reference2ObjectMap<Object, int[]> producing;
    private final Reference2ObjectMap<Object, int[]> using;
    /** How many recipes each map really has, with every choice counted. */
    private final int[] realCounts;
    /** Maps whose recipes could not all be listed, with what went wrong. */
    private final Map<String, String> failures;

    private RecipeIndex(List<ViewedMap> maps, RegistryAccess registries, byte[] data, int[] offsets, int[] mapStarts,
                        Reference2ObjectMap<Object, int[]> producing, Reference2ObjectMap<Object, int[]> using,
                        int[] realCounts, Map<String, String> failures) {
        this.maps = maps;
        this.registries = registries;
        this.data = data;
        this.offsets = offsets;
        this.mapStarts = mapStarts;
        this.producing = producing;
        this.using = using;
        this.realCounts = realCounts;
        this.failures = failures;
    }

    /** Asks every map for its recipes. This takes seconds, so it should not happen on the thread that draws. */
    public static RecipeIndex build(Level level, List<ViewedMap> maps) {
        ByteBuf raw = Unpooled.buffer(1 << 20);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, level.registryAccess());
        IntArrayList offsets = new IntArrayList();
        int[] mapStarts = new int[maps.size() + 1];
        int[] realCounts = new int[maps.size()];
        Reference2ObjectOpenHashMap<Object, IntArrayList> producing = new Reference2ObjectOpenHashMap<>();
        Reference2ObjectOpenHashMap<Object, IntArrayList> using = new Reference2ObjectOpenHashMap<>();
        Map<String, String> failures = new LinkedHashMap<>();
        for (int mapNumber = 0; mapNumber < maps.size(); mapNumber++) {
            int number = mapNumber;
            ViewedMap map = maps.get(mapNumber);
            mapStarts[mapNumber] = offsets.size();
            int rollback = offsets.size();
            int rollbackBytes = raw.writerIndex();
            try {
                Group group = new Group();
                for (boolean isExplanation : new boolean[] {false, true}) {
                    group.isExplanation = isExplanation;
                    (isExplanation ? map.explanations() : map.examples()).apply(level).forEach(recipe -> {
                        if (changesNothing(recipe) || group.takes(recipe)) return;
                        realCounts[number] += group.flush(raw, buffer, offsets, producing, using, map);
                        group.start(recipe);
                    });
                    realCounts[number] += group.flush(raw, buffer, offsets, producing, using, map);
                }
            } catch (RuntimeException e) {
                // One broken rule must not take every other page with it. Tests look at the failures.
                GregTech.LOGGER.error("The recipe viewer cannot list the recipes of {}", map.name(), e);
                failures.put(map.name(), e.toString());
                realCounts[number] = 0;
                offsets.size(rollback);
                raw.writerIndex(rollbackBytes);
                producing.values().forEach(list -> trimFrom(list, rollback));
                using.values().forEach(list -> trimFrom(list, rollback));
            }
        }
        mapStarts[maps.size()] = offsets.size();
        offsets.add(raw.writerIndex());
        byte[] data = new byte[raw.writerIndex()];
        raw.getBytes(0, data);
        return new RecipeIndex(maps, level.registryAccess(), data, offsets.toIntArray(), mapStarts,
                finish(producing), finish(using), realCounts, Map.copyOf(failures));
    }

    /**
     * Recipes that follow each other and only differ in the item of one slot, such as those that the original wrote with
     * "any wool".
     */
    private static final class Group {
        private MachineRecipe first;
        private int slot = NONE;
        private final List<ItemStack> choices = new ArrayList<>();
        private boolean isExplanation;

        void start(MachineRecipe recipe) {
            first = recipe;
            slot = NONE;
            choices.clear();
        }

        boolean takes(MachineRecipe recipe) {
            if (first == null || !sameApartFromInputs(first, recipe) || recipe.inputs().size() != first.inputs().size()) return false;
            int differs = NONE;
            for (int i = 0; i < recipe.inputs().size(); i++) {
                RecipeInput mine = first.inputs().get(i);
                RecipeInput other = recipe.inputs().get(i);
                if (mine.isKept() != other.isKept() || mine.item().getCount() != other.item().getCount()) return false;
                if (ItemStack.isSameItemSameComponents(mine.item(), other.item())) continue;
                if (differs != NONE) return false;
                differs = i;
            }
            if (differs == NONE || slot != NONE && differs != slot) return false;
            if (slot == NONE) {
                slot = differs;
                choices.add(first.inputs().get(slot).item());
            }
            choices.add(recipe.inputs().get(slot).item());
            return true;
        }

        /** @return how many recipes it held */
        int flush(ByteBuf raw, RegistryFriendlyByteBuf buffer, IntArrayList offsets, Reference2ObjectOpenHashMap<Object, IntArrayList> producing,
                  Reference2ObjectOpenHashMap<Object, IntArrayList> using, ViewedMap map) {
            if (first == null) return 0;
            int number = offsets.size();
            offsets.add(raw.writerIndex());
            buffer.writeBoolean(isExplanation);
            write(buffer, first, slot, choices, map.special().applyAsLong(first));
            for (RecipeInput input : first.inputs()) file(using, keyOf(input.item()), number);
            for (ItemStack choice : choices) file(using, keyOf(choice), number);
            for (FluidStack input : first.fluidInputs()) file(using, input.getFluid(), number);
            for (RecipeOutput output : first.outputs()) file(producing, keyOf(output.item()), number);
            for (FluidStack output : first.fluidOutputs()) file(producing, output.getFluid(), number);
            first = null;
            return Math.max(1, choices.size());
        }

        private static boolean sameApartFromInputs(MachineRecipe one, MachineRecipe other) {
            if (one.energyPerTick() != other.energyPerTick() || one.duration() != other.duration()
                    || one.outputs().size() != other.outputs().size() || !sameFluids(one.fluidInputs(), other.fluidInputs())
                    || !sameFluids(one.fluidOutputs(), other.fluidOutputs())) return false;
            for (int i = 0; i < one.outputs().size(); i++) {
                RecipeOutput mine = one.outputs().get(i);
                RecipeOutput theirs = other.outputs().get(i);
                if (mine.chance() != theirs.chance() || !ItemStack.matches(mine.item(), theirs.item())) return false;
            }
            return true;
        }

        private static boolean sameFluids(List<FluidStack> one, List<FluidStack> other) {
            if (one.size() != other.size()) return false;
            for (int i = 0; i < one.size(); i++) if (!FluidStack.matches(one.get(i), other.get(i))) return false;
            return true;
        }
    }

    /** The item, or the fluid that the original's item for showing fluids stands for. */
    private static Object keyOf(ItemStack stack) {
        if (stack.getItem() instanceof FluidDisplayItem) {
            FluidStack fluid = FluidDisplayItem.fluidIn(stack);
            if (!fluid.isEmpty()) return fluid.getFluid();
        }
        return stack.getItem();
    }

    /** Such as a bee that has been looked at already and goes through the bumblelyzer as it is. */
    private static boolean changesNothing(MachineRecipe recipe) {
        if (recipe.inputs().size() != recipe.outputs().size() || !recipe.fluidInputs().isEmpty() || !recipe.fluidOutputs().isEmpty()) return false;
        for (int i = 0; i < recipe.inputs().size(); i++) {
            if (!ItemStack.matches(recipe.inputs().get(i).item(), recipe.outputs().get(i).item())) return false;
        }
        return true;
    }

    private static void file(Reference2ObjectOpenHashMap<Object, IntArrayList> index, Object key, int number) {
        IntArrayList numbers = index.computeIfAbsent(key, ignored -> new IntArrayList(2));
        if (numbers.isEmpty() || numbers.getInt(numbers.size() - 1) != number) numbers.add(number);
    }

    private static void trimFrom(IntArrayList numbers, int first) {
        int keep = numbers.size();
        while (keep > 0 && numbers.getInt(keep - 1) >= first) keep--;
        numbers.size(keep);
    }

    private static Reference2ObjectMap<Object, int[]> finish(Reference2ObjectOpenHashMap<Object, IntArrayList> index) {
        Reference2ObjectOpenHashMap<Object, int[]> finished = new Reference2ObjectOpenHashMap<>(index.size());
        index.forEach((key, numbers) -> {
            if (!numbers.isEmpty()) finished.put(key, numbers.toIntArray());
        });
        finished.trim();
        return finished;
    }

    private static void write(RegistryFriendlyByteBuf buffer, MachineRecipe recipe, int choiceSlot, List<ItemStack> choices, long special) {
        buffer.writeVarInt(recipe.inputs().size());
        for (int i = 0; i < recipe.inputs().size(); i++) {
            RecipeInput input = recipe.inputs().get(i);
            buffer.writeBoolean(input.isKept());
            if (i != choiceSlot) {
                buffer.writeVarInt(1);
                ItemStack.STREAM_CODEC.encode(buffer, input.item());
                continue;
            }
            buffer.writeVarInt(choices.size());
            for (ItemStack choice : choices) ItemStack.STREAM_CODEC.encode(buffer, choice);
        }
        buffer.writeVarInt(recipe.outputs().size());
        for (RecipeOutput output : recipe.outputs()) {
            buffer.writeVarInt(output.chance());
            ItemStack.STREAM_CODEC.encode(buffer, output.item());
        }
        writeFluids(buffer, recipe.fluidInputs());
        writeFluids(buffer, recipe.fluidOutputs());
        buffer.writeVarLong(recipe.energyPerTick());
        buffer.writeVarLong(recipe.duration());
        buffer.writeVarLong(special);
    }

    private static void writeFluids(RegistryFriendlyByteBuf buffer, List<FluidStack> fluids) {
        buffer.writeVarInt(fluids.size());
        for (FluidStack fluid : fluids) FluidStack.STREAM_CODEC.encode(buffer, fluid);
    }

    ShownRecipe read(int number) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(
                Unpooled.wrappedBuffer(data, offsets[number], offsets[number + 1] - offsets[number]), registries);
        boolean isExplanation = buffer.readBoolean();
        List<RecipeInput> inputs = new ArrayList<>();
        List<List<ItemStack>> choices = new ArrayList<>();
        for (int i = buffer.readVarInt(); i > 0; i--) {
            boolean isKept = buffer.readBoolean();
            List<ItemStack> slot = new ArrayList<>();
            for (int choice = buffer.readVarInt(); choice > 0; choice--) slot.add(ItemStack.STREAM_CODEC.decode(buffer));
            inputs.add(new RecipeInput(slot.getFirst(), isKept));
            choices.add(slot);
        }
        List<RecipeOutput> outputs = new ArrayList<>();
        for (int i = buffer.readVarInt(); i > 0; i--) {
            int chance = buffer.readVarInt();
            outputs.add(new RecipeOutput(ItemStack.STREAM_CODEC.decode(buffer), chance));
        }
        List<FluidStack> fluidInputs = readFluids(buffer);
        List<FluidStack> fluidOutputs = readFluids(buffer);
        MachineRecipe recipe = new MachineRecipe(inputs, outputs, fluidInputs, fluidOutputs, buffer.readVarLong(), buffer.readVarLong());
        return new ShownRecipe(maps.get(mapOf(number)), recipe, buffer.readVarLong(), choices, isExplanation);
    }

    private static List<FluidStack> readFluids(RegistryFriendlyByteBuf buffer) {
        List<FluidStack> fluids = new ArrayList<>();
        for (int i = buffer.readVarInt(); i > 0; i--) fluids.add(FluidStack.STREAM_CODEC.decode(buffer));
        return fluids;
    }

    private int mapOf(int number) {
        int found = Arrays.binarySearch(mapStarts, number);
        if (found >= 0) {
            // Empty maps share their start with the next one.
            while (found + 1 < mapStarts.length && mapStarts[found + 1] == number) found++;
            return found;
        }
        return -found - 2;
    }

    public List<ViewedMap> maps() {
        return maps;
    }

    /** All recipes of a page, each one read when it is needed. */
    public List<ShownRecipe> all(ViewedMap map) {
        int index = maps.indexOf(map);
        if (index == NONE) return List.of();
        return new Lazy(mapStarts[index], mapStarts[index + 1]);
    }

    public int count(ViewedMap map) {
        int index = maps.indexOf(map);
        return index == NONE ? 0 : mapStarts[index + 1] - mapStarts[index];
    }

    public int count() {
        return offsets.length - 1;
    }

    /** Every recipe that one of a page stands for, with each choice of an ingredient counted. */
    public int realCount(ViewedMap map) {
        int index = maps.indexOf(map);
        return index == NONE ? 0 : realCounts[index];
    }

    /** Bytes of the recipes and of both lists, without the overhead of the maps of lists. */
    public long bytes() {
        long lists = 0;
        for (int[] numbers : producing.values()) lists += 16 + 4L * numbers.length;
        for (int[] numbers : using.values()) lists += 16 + 4L * numbers.length;
        return data.length + 4L * offsets.length + lists;
    }

    public Map<String, String> failures() {
        return failures;
    }

    /** The same as {@link #all}, {@link #producing} and {@link #using}, but not read yet. */
    public List<IndexedRecipe> allUnread(ViewedMap map) {
        int index = maps.indexOf(map);
        if (index == NONE) return List.of();
        int start = mapStarts[index];
        int end = mapStarts[index + 1];
        return new AbstractList<>() {
            @Override
            public IndexedRecipe get(int position) {
                if (position < 0 || position >= end - start) throw new IndexOutOfBoundsException(position);
                return new IndexedRecipe(RecipeIndex.this, start + position);
            }

            @Override
            public int size() {
                return end - start;
            }
        };
    }

    public List<IndexedRecipe> producingUnread(ViewedMap map, ItemStack stack) {
        return entries(producing, map, keysOf(stack));
    }

    public List<IndexedRecipe> producingUnread(ViewedMap map, Fluid fluid) {
        return entries(producing, map, Set.of(fluid));
    }

    public List<IndexedRecipe> usingUnread(ViewedMap map, ItemStack stack) {
        return entries(using, map, keysOf(stack));
    }

    public List<IndexedRecipe> usingUnread(ViewedMap map, Fluid fluid) {
        return entries(using, map, Set.of(fluid));
    }

    /** Recipes of a page that make an item, a fluid, or what a container holds. */
    public List<ShownRecipe> producing(ViewedMap map, ItemStack stack) {
        return find(producing, map, keysOf(stack));
    }

    public List<ShownRecipe> producing(ViewedMap map, Fluid fluid) {
        return find(producing, map, Set.of(fluid));
    }

    public List<ShownRecipe> using(ViewedMap map, ItemStack stack) {
        return find(using, map, keysOf(stack));
    }

    public List<ShownRecipe> using(ViewedMap map, Fluid fluid) {
        return find(using, map, Set.of(fluid));
    }

    /** Whether a page has anything for this, without reading a recipe. */
    public boolean isProduced(ViewedMap map, Object key) {
        return any(producing, map, key);
    }

    public boolean isUsed(ViewedMap map, Object key) {
        return any(using, map, key);
    }

    /** The item itself and, as in the original, the fluid in it. */
    public static Set<Object> keysOf(ItemStack stack) {
        Set<Object> keys = new LinkedHashSet<>();
        if (stack.isEmpty()) return keys;
        if (stack.getItem() instanceof FluidDisplayItem) {
            FluidStack shown = FluidDisplayItem.fluidIn(stack);
            if (!shown.isEmpty()) keys.add(shown.getFluid());
            return keys;
        }
        keys.add(stack.getItem());
        FluidUtil.getFluidContained(stack).ifPresent(fluid -> keys.add(fluid.getFluid()));
        return keys;
    }

    private boolean any(Reference2ObjectMap<Object, int[]> index, ViewedMap map, Object key) {
        int mapNumber = maps.indexOf(map);
        int[] numbers = index.get(key);
        if (mapNumber == NONE || numbers == null) return false;
        int from = lowerBound(numbers, mapStarts[mapNumber]);
        return from < numbers.length && numbers[from] < mapStarts[mapNumber + 1];
    }

    private List<ShownRecipe> find(Reference2ObjectMap<Object, int[]> index, ViewedMap map, Set<Object> keys) {
        IntArrayList found = numbers(index, map, keys);
        List<ShownRecipe> recipes = new ArrayList<>(found.size());
        for (int i = 0; i < found.size(); i++) recipes.add(read(found.getInt(i)));
        return recipes;
    }

    private List<IndexedRecipe> entries(Reference2ObjectMap<Object, int[]> index, ViewedMap map, Set<Object> keys) {
        IntArrayList found = numbers(index, map, keys);
        List<IndexedRecipe> recipes = new ArrayList<>(found.size());
        for (int i = 0; i < found.size(); i++) recipes.add(new IndexedRecipe(this, found.getInt(i)));
        return recipes;
    }

    private IntArrayList numbers(Reference2ObjectMap<Object, int[]> index, ViewedMap map, Set<Object> keys) {
        int mapNumber = maps.indexOf(map);
        if (mapNumber == NONE) return new IntArrayList();
        int start = mapStarts[mapNumber];
        int end = mapStarts[mapNumber + 1];
        IntArrayList found = new IntArrayList();
        for (Object key : keys) {
            int[] numbers = index.get(key);
            if (numbers == null) continue;
            for (int i = lowerBound(numbers, start); i < numbers.length && numbers[i] < end; i++) found.add(numbers[i]);
        }
        if (keys.size() > 1) found = new IntArrayList(found.intStream().sorted().distinct().toArray());
        return found;
    }

    private static int lowerBound(int[] numbers, int value) {
        int found = Arrays.binarySearch(numbers, value);
        return found >= 0 ? found : -found - 1;
    }

    private final class Lazy extends AbstractList<ShownRecipe> implements RandomAccess {
        private final int start;
        private final int end;

        Lazy(int start, int end) {
            this.start = start;
            this.end = end;
        }

        @Override
        public ShownRecipe get(int index) {
            if (index < 0 || index >= size()) throw new IndexOutOfBoundsException(index);
            return read(start + index);
        }

        @Override
        public int size() {
            return end - start;
        }
    }
}
