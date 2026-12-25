package gregtech.machine.storage.table;

import gregtech.GregTech;
import gregtech.fluid.FluidContainers;
import gregtech.machine.storage.ConnectedInventory;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.tool.MaterialToolItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Makes what the grid of a crafting table says.
 *
 * <p>Ingredients come from the neighbours first, then from the grid as long as one is left in each place, then from the
 * rest of the table, and only at last is the grid used up. All of them are found before any of them is taken.
 */
final class TableCrafting {
    private static final int HOTBAR_AND_BAG = 36;
    /** Things that are used again and again. Making a stack at once would be too easy with those. */
    private static final TagKey<Item> ENDLESS = TagKey.create(Registries.ITEM, GregTech.id("autocrafter_endless"));

    /** Where one ingredient comes from: a neighbour, or a slot if there is none. */
    private record Source(ItemStack ingredient, @Nullable ConnectedInventory neighbour, int slot) {}

    private final CraftingTableBlockEntity table;
    private boolean maySound = true;

    TableCrafting(CraftingTableBlockEntity table) {
        this.table = table;
    }

    /** Tools are the same however worn they are. */
    static boolean isSameKind(ItemStack first, ItemStack second) {
        return first.getItem() instanceof MaterialToolItem ? ItemStack.isSameItem(first, second) : ItemStack.isSameItemSameComponents(first, second);
    }

    void onTick() {
        maySound = true;
    }

    private IItemHandlerModifiable slots() {
        return table.inventory();
    }

    private Level level() {
        return Objects.requireNonNull(table.getLevel());
    }

    // The four ways to click

    /** @param held what the player holds with the mouse, and what they hold afterwards */
    ItemStack craftOnce(Player player, ItemStack held) {
        table.refresh(false);
        return craft(player, held);
    }

    /** As many as make a full stack. */
    ItemStack craftStack(Player player, ItemStack held) {
        table.refresh(false);
        ItemStack wanted = table.result().copy();
        ItemStack made = held;
        for (int i = 0; i < roundsFor(wanted) && stillMakes(wanted); i++) {
            ItemStack next = craft(player, made);
            if (next == made) break;
            made = next;
        }
        return made;
    }

    /** Straight into the bag of a player: one stack of them, or as many as there is material and room for. */
    void craftIntoBag(Player player, boolean everything) {
        table.refresh(false);
        ItemStack wanted = table.result().copy();
        if (wanted.isEmpty()) return;
        for (int slot = 0; slot < HOTBAR_AND_BAG; slot++) {
            ItemStack before = player.getInventory().getItem(slot);
            if (!before.isEmpty() && !hasRoom(before, wanted)) continue;
            ItemStack after = craftStack(player, before);
            if (after == before) return;
            player.getInventory().setItem(slot, after);
            if (!everything || !stillMakes(wanted)) return;
        }
    }

    private static int roundsFor(ItemStack result) {
        return result.isEmpty() ? 0 : result.getMaxStackSize() / result.getCount();
    }

    private boolean stillMakes(ItemStack wanted) {
        table.refresh(false);
        return ItemStack.matches(wanted, table.result());
    }

    private static boolean hasRoom(ItemStack held, ItemStack result) {
        return ItemStack.isSameItemSameComponents(held, result) && held.getCount() + result.getCount() <= held.getMaxStackSize();
    }

    // Making it

    /** @return the same stack if nothing was made, otherwise a new one */
    private ItemStack craft(Player player, ItemStack held) {
        ItemStack result = table.result().copy();
        if (result.isEmpty()) return held;
        List<ItemStack> grid = table.grid();
        if (!held.isEmpty()) {
            boolean isEndless = grid.stream().anyMatch(stack -> stack.is(ENDLESS));
            if (isEndless || !ItemStack.isSameItemSameComponents(held, result)) complain();
            if (isEndless || !hasRoom(held, result)) return held;
        }
        List<ItemStack> special = specialRemainders(grid);
        List<Source> sources = findSources(grid);
        if (sources == null) return held;

        ItemStack made = result.copyWithCount(held.getCount() + result.getCount());
        // Whoever listens may still want to change it, as with an ordinary crafting table.
        made.onCraftedBy(level(), player, result.getCount());
        EventHooks.firePlayerCraftingEvent(player, result, new SimpleContainer(grid.toArray(ItemStack[]::new)));
        for (int i = 0; i < sources.size(); i++) take(sources.get(i), special.get(i));
        return made;
    }

    private void complain() {
        if (!maySound) return;
        maySound = false;
        level().playSound(null, table.getBlockPos(), SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1, 1);
    }

    /** What some recipes leave behind although the item itself does not know, such as a book that was copied. */
    private List<ItemStack> specialRemainders(List<ItemStack> grid) {
        List<ItemStack> remainders = new ArrayList<>();
        RecipeHolder<CraftingRecipe> recipe = table.recipe();
        CraftingInput.Positioned cut = CraftingInput.ofPositioned(3, 3, grid);
        NonNullList<ItemStack> left = recipe == null ? NonNullList.create() : recipe.value().getRemainingItems(cut.input());
        for (int place = 0; place < grid.size(); place++) {
            if (grid.get(place).isEmpty()) continue;
            int index = (place / 3 - cut.top()) * cut.input().width() + place % 3 - cut.left();
            boolean isSpecial = !grid.get(place).hasCraftingRemainingItem() && index < left.size();
            remainders.add(isSpecial ? left.get(index) : ItemStack.EMPTY);
        }
        return remainders;
    }

    private Stream<ConnectedInventory> neighbours() {
        return Stream.of(Direction.values()).map(side -> level().getBlockEntity(table.getBlockPos().relative(side)))
                .filter(ConnectedInventory.class::isInstance).map(ConnectedInventory.class::cast);
    }

    /** One for each thing in the grid, or null if something is missing. */
    private @Nullable List<Source> findSources(List<ItemStack> grid) {
        List<ConnectedInventory> neighbours = neighbours().toList();
        List<Source> sources = new ArrayList<>();
        int[] reserved = new int[TableSlots.COUNT];
        for (int place = 0; place < grid.size(); place++) {
            ItemStack ingredient = grid.get(place);
            if (ingredient.isEmpty()) continue;
            ConnectedInventory neighbour = neighbours.stream().filter(candidate -> {
                long taken = sources.stream().filter(source -> source.neighbour == candidate
                        && ItemStack.isSameItemSameComponents(source.ingredient, ingredient)).count();
                return candidate.countConnected(ingredient, taken + 1) > taken;
            }).findFirst().orElse(null);
            int slot = neighbour == null ? findSlot(ingredient, TableSlots.FIRST_OF_GRID + place, reserved) : -1;
            if (neighbour == null && slot < 0) return null;
            if (slot >= 0) reserved[slot]++;
            sources.add(new Source(ingredient, neighbour, slot));
        }
        return sources;
    }

    private int findSlot(ItemStack ingredient, int own, int[] reserved) {
        if (has(own, ingredient, reserved, 1)) return own;
        for (int slot : TableSlots.GRID) if (has(slot, ingredient, reserved, 1)) return slot;
        for (int slot : TableSlots.SUPPLIES) if (has(slot, ingredient, reserved, 0)) return slot;
        if (has(own, ingredient, reserved, 0)) return own;
        return IntStream.of(TableSlots.GRID).filter(slot -> has(slot, ingredient, reserved, 0)).findFirst().orElse(-1);
    }

    private boolean has(int slot, ItemStack ingredient, int[] reserved, int kept) {
        ItemStack stack = slots().getStackInSlot(slot);
        return stack.getCount() - reserved[slot] > kept && isSameKind(ingredient, stack);
    }

    private static ItemStack remainderOf(ItemStack stack, ItemStack special) {
        ItemStack one = stack.copyWithCount(1);
        return one.hasCraftingRemainingItem() ? one.getCraftingRemainingItem() : special;
    }

    private void take(Source source, ItemStack special) {
        if (source.neighbour != null) {
            ItemStack remainder = remainderOf(source.ingredient, special);
            if (ItemStack.matches(remainder, source.ingredient)) return;
            source.neighbour.takeConnected(source.ingredient);
            putAway(offerNeighbours(remainder));
            return;
        }
        ItemStack stack = slots().getStackInSlot(source.slot);
        ItemStack remainder = remainderOf(stack, special);
        if (ItemStack.matches(remainder, stack.copyWithCount(1)) || refill(stack.copyWithCount(1), remainder)) return;
        remainder = offerNeighbours(remainder);
        if (stack.getCount() == 1) {
            slots().setStackInSlot(source.slot, remainder);
            return;
        }
        slots().setStackInSlot(source.slot, stack.copyWithCount(stack.getCount() - 1));
        putAway(remainder);
    }

    /** Whether a barrel next to the table fills a container again, so that nothing changes at all. */
    private boolean refill(ItemStack full, ItemStack empty) {
        FluidStack content = empty.isEmpty() ? FluidStack.EMPTY : FluidContainers.contentsOf(full);
        if (content.isEmpty() || FluidContainers.fill(empty, content).filter(filled -> ItemStack.matches(filled.container(), full)).isEmpty()) return false;
        for (Direction side : Direction.values()) {
            BlockPos pos = table.getBlockPos().relative(side);
            if (!(level().getBlockEntity(pos) instanceof BarrelBlockEntity)) continue;
            IFluidHandler tank = level().getCapability(Capabilities.FluidHandler.BLOCK, pos, side.getOpposite());
            if (tank == null || tank.drain(content, FluidAction.SIMULATE).getAmount() != content.getAmount()) continue;
            tank.drain(content, FluidAction.EXECUTE);
            return true;
        }
        return false;
    }

    private ItemStack offerNeighbours(ItemStack stack) {
        ItemStack rest = stack;
        for (ConnectedInventory neighbour : neighbours().toList()) {
            if (rest.isEmpty()) break;
            rest = neighbour.addConnected(rest);
        }
        return rest;
    }

    /** The original forgets what has no room. */
    private void putAway(ItemStack stack) {
        ItemStack rest = stack;
        for (int slot : TableSlots.LEFTOVERS) {
            if (rest.isEmpty()) return;
            rest = slots().insertItem(slot, rest, false);
        }
        if (!rest.isEmpty()) Block.popResource(level(), table.getBlockPos().above(), rest);
    }
}
