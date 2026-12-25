package gregtech.machine.storage.table;

import gregtech.energy.EnergyItem;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.item.Blueprint;
import gregtech.item.UsbData;
import gregtech.machine.AutomationAccess;
import gregtech.machine.storage.ContainerBlockEntity;
import gregtech.machine.storage.SlotsMenu;
import gregtech.machine.tank.FittingAccess;
import gregtech.registry.GTPaper;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTStorage;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/** What is in a crafting table, and what can be made of it. {@link TableCrafting} does the making. */
public class CraftingTableBlockEntity extends ContainerBlockEntity implements FittingAccess {
    /** Materials that nothing but an ordinary crafting table can handle. */
    private static final String EXPLODES = "PROPERTIES.EXPLODES_IN_NONVANILLA_CRAFTING_GRID";
    private static final float EXPLOSION = 4;
    private static final int USB_TIER = 1;
    private static final int SMALLEST_TAG = 2;
    /** Where a selector tag puts the ingredient, from 0 to 8. */
    private static final int FIRST_PLACE = 3;
    /** Where else it goes for each selector tag, starting with 2. They are the shapes that vanilla uses most. */
    private static final int[][] SHAPES = {{6}, {4, 5}, {0, 1, 4}, {1, 4, 5, 7}, {0, 1, 2, 4, 5}, {0, 1, 2, 4, 5, 7},
            {0, 1, 2, 5, 6, 7, 8}, {0, 1, 2, 4, 5, 6, 7, 8}};

    private static final String GHOSTS = "ghosts";
    private static final String TOP_BLOCKED = "top_blocked";
    private static final String DRAWER_BLOCKED = "drawer_blocked";
    private static final String TOP_FILTERED = "top_filtered";
    private static final String DRAWER_FILTERED = "drawer_filtered";
    private static final String FLUSHING = "flushing";

    /** One that gives the tools on it any kind of energy, one packet for each at a time. */
    public static final class Charging extends CraftingTableBlockEntity implements EnergyReceiver {
        public Charging(BlockPos pos, BlockState state) {
            super(GTStorage.CHARGING_CRAFTING_TABLE_ENTITY.get(), pos, state);
        }

        public EnergyReceiver energyReceiver(@Nullable Direction side) {
            return this;
        }

        @Override
        public boolean takes(EnergyType type) {
            return true;
        }

        @Override
        public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
            long used = 0;
            for (int slot : TableSlots.TOOLS) {
                if (used >= packets) break;
                ItemStack stack = inventory().getStackInSlot(slot);
                if (stack.getItem() instanceof EnergyItem item) used += item.insert(stack, type, packetSize, 1, simulate);
            }
            if (used > 0 && !simulate) setChanged();
            return used;
        }

        @Override
        boolean isCharging() {
            return true;
        }
    }

    private final IItemHandler automation = new AutomationAccess(inventory(), this::mayInsert, this::mayExtract);
    private final IFluidHandler toolFilling = new ToolFilling(inventory());
    private final TableCrafting crafting = new TableCrafting(this);
    /** What a plan wants in the places of the grid that are empty. */
    private final NonNullList<ItemStack> ghosts = NonNullList.withSize(TableSlots.GRID_SIZE, ItemStack.EMPTY);
    /** The grid and the plan for which {@link #result} is right. */
    private List<ItemStack> known = List.of();
    private ItemStack result = ItemStack.EMPTY;
    private @Nullable RecipeHolder<CraftingRecipe> recipe;
    private boolean isTopBlocked;
    private boolean isDrawerBlocked;
    private boolean isTopFiltered;
    private boolean isDrawerFiltered;
    private boolean isFlushing;
    private boolean hasChanged = true;

    public CraftingTableBlockEntity(BlockPos pos, BlockState state) {
        this(GTStorage.CRAFTING_TABLE_ENTITY.get(), pos, state);
    }

    protected CraftingTableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, TableSlots.COUNT);
    }

    boolean isCharging() {
        return false;
    }

    // Automation

    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return automation;
    }

    /** With a filter, a kind of item that is there already only goes on the same pile. */
    private boolean mayInsert(int slot, ItemStack stack) {
        if (TableSlots.isOnTop(slot)) return !isTopBlocked && (!isTopFiltered || isPlaceFor(stack, slot, 0, TableSlots.LAST_ON_TOP));
        return TableSlots.isBelow(slot) && !isDrawerBlocked
                && (!isDrawerFiltered || isPlaceFor(stack, slot, TableSlots.FIRST_BELOW, TableSlots.LAST_BELOW));
    }

    private boolean mayExtract(int slot) {
        return slot == TableSlots.OUTBOX || isFlushing && TableSlots.isInGrid(slot);
    }

    private boolean isPlaceFor(ItemStack stack, int slot, int first, int last) {
        for (int other = first; other <= last; other++) {
            if (TableCrafting.isSameKind(stack, inventory().getStackInSlot(other))) return other == slot;
        }
        return true;
    }

    /** Fills the buckets among the tools. */
    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return toolFilling;
    }

    @Override
    public IFluidHandler fittingFluids(Direction side) {
        return toolFilling;
    }

    /** @return whether pipes can use it now */
    boolean toggleAccess(boolean isTop) {
        setChanged();
        if (isTop) return !(isTopBlocked = !isTopBlocked);
        return !(isDrawerBlocked = !isDrawerBlocked);
    }

    boolean toggleFilter(boolean isTop) {
        setChanged();
        if (isTop) return isTopFiltered = !isTopFiltered;
        return isDrawerFiltered = !isDrawerFiltered;
    }

    // Players

    void openGrid(Player player) {
        refresh(true);
        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player user) {
                return new CraftingTableMenu(id, inventory, CraftingTableBlockEntity.this);
            }
        }, buffer -> buffer.writeBoolean(isCharging()));
    }

    void openDrawer(Player player) {
        SlotsMenu.openStorage(player, this, TableSlots.FIRST_BELOW);
    }

    TableCrafting crafting() {
        return crafting;
    }

    void tick() {
        crafting.onTick();
        refresh(false);
        if (isFlushing && isGridEmpty()) {
            isFlushing = false;
            setChanged();
        }
    }

    private boolean isGridEmpty() {
        return IntStream.of(TableSlots.GRID).allMatch(slot -> inventory().getStackInSlot(slot).isEmpty());
    }

    /** Lets pipes take what is in the grid, until it is empty. */
    void flush() {
        clearGhosts();
        isFlushing = true;
        setChanged();
    }

    /** Puts what is in the grid to the rest. */
    void tidyUp() {
        clearGhosts();
        for (int slot : TableSlots.GRID) store(slot);
        refresh(true);
    }

    private void store(int from) {
        for (boolean onFreeSlots : new boolean[] {false, true}) {
            for (int slot : TableSlots.STORAGE) {
                if (inventory().getStackInSlot(slot).isEmpty() == onFreeSlots) move(from, slot);
            }
        }
    }

    private void move(int from, int to) {
        ItemStack stack = inventory().getStackInSlot(from);
        if (!stack.isEmpty()) inventory().setStackInSlot(from, inventory().insertItem(to, stack.copy(), false));
    }

    // The grid

    /** What lies in a place of the grid, or what should lie there. */
    ItemStack inGrid(int place) {
        ItemStack stack = inventory().getStackInSlot(TableSlots.FIRST_OF_GRID + place);
        return stack.isEmpty() ? ghosts.get(place) : stack;
    }

    /** What is missing there, or an empty stack if nothing is. */
    ItemStack ghost(int place) {
        return inventory().getStackInSlot(TableSlots.FIRST_OF_GRID + place).isEmpty() ? ghosts.get(place) : ItemStack.EMPTY;
    }

    void clearGhost(int place) {
        ghosts.set(place, ItemStack.EMPTY);
        hasChanged = true;
    }

    private void clearGhosts() {
        ghosts.clear();
        hasChanged = true;
    }

    /** One of each thing in the grid. */
    List<ItemStack> grid() {
        return IntStream.range(0, TableSlots.GRID_SIZE).mapToObj(place -> inGrid(place).copyWithCount(1)).toList();
    }

    /** What the grid makes at the moment. */
    ItemStack result() {
        return result;
    }

    @Nullable RecipeHolder<CraftingRecipe> recipe() {
        return recipe;
    }

    @Override
    protected void onInventoryChanged() {
        super.onInventoryChanged();
        hasChanged = true;
    }

    /** Follows the plan and finds out what can be made. Without force, only if there is something else in the grid. */
    void refresh(boolean force) {
        if (!force && !hasChanged) return;
        hasChanged = false;
        if (!force && isKnown()) return;
        followPlan();
        findRecipe();
        known = new ArrayList<>(grid());
        known.add(plan().copy());
        // Moving things around does not count as news.
        hasChanged = false;
        if (MaterialItemLookup.contentOf(result).filter(content -> content.material().hasTag(EXPLODES)).isPresent()) explode();
    }

    private boolean isKnown() {
        if (known.isEmpty() || !ItemStack.isSameItemSameComponents(known.getLast(), plan())) return false;
        for (int place = 0; place < TableSlots.GRID_SIZE; place++) {
            // Something real in place of a ghost of itself makes no difference, but a new gap has to get one.
            if (!ItemStack.isSameItemSameComponents(known.get(place), inGrid(place))) return false;
        }
        return true;
    }

    private void findRecipe() {
        CraftingInput input = CraftingInput.of(Blueprint.WIDTH, Blueprint.WIDTH, grid());
        Optional<RecipeHolder<CraftingRecipe>> found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level, recipe);
        recipe = found.orElse(null);
        result = found.map(holder -> holder.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    private void explode() {
        result = ItemStack.EMPTY;
        Vec3 center = Vec3.atCenterOf(worldPosition);
        level.removeBlock(worldPosition, false);
        level.explode(null, center.x, center.y, center.z, EXPLOSION, Level.ExplosionInteraction.BLOCK);
    }

    // Plans

    static boolean isPlan(ItemStack stack) {
        return stack.is(GTPaper.EMPTY_BLUEPRINT.asItem()) || stack.is(GTPaper.BLUEPRINT.asItem()) || shapeOf(stack) != null;
    }

    private static int @Nullable [] shapeOf(ItemStack stack) {
        for (int number = SMALLEST_TAG; number < SMALLEST_TAG + SHAPES.length; number++) {
            if (stack.is(GTSelectorTags.all().get(number))) return SHAPES[number - SMALLEST_TAG];
        }
        return null;
    }

    private ItemStack plan() {
        return inventory().getStackInSlot(TableSlots.PLAN);
    }

    private void followPlan() {
        if (plan().is(GTPaper.BLUEPRINT.asItem())) {
            UsbData.of(plan(), UsbData.BLUEPRINT).flatMap(content -> Blueprint.read(level.registryAccess(), content)).ifPresent(blueprint -> {
                for (int place = 0; place < TableSlots.GRID_SIZE; place++) if (inGrid(place).isEmpty()) ghosts.set(place, blueprint.grid().get(place).copy());
            });
            return;
        }
        int[] shape = shapeOf(plan());
        if (shape == null) return;
        ghosts.clear();
        for (int place = 0; place < TableSlots.GRID_SIZE; place++) {
            if (place == FIRST_PLACE) continue;
            move(TableSlots.FIRST_OF_GRID + place, TableSlots.FIRST_OF_GRID + FIRST_PLACE);
            store(TableSlots.FIRST_OF_GRID + place);
        }
        for (int place : shape) if (inGrid(place).isEmpty()) ghosts.set(place, inGrid(FIRST_PLACE).copyWithCount(1));
    }

    /** Draws what is in the grid on the empty blueprint. Tools are drawn as good as new. */
    boolean drawBlueprint() {
        List<ItemStack> grid = grid().stream().map(stack -> stack.getItem() instanceof MaterialToolItem tool ? new ItemStack(tool) : stack).toList();
        if (!plan().is(GTPaper.EMPTY_BLUEPRINT.asItem()) || grid.stream().allMatch(ItemStack::isEmpty)) return false;
        refresh(true);
        ItemStack drawn = new UsbData(USB_TIER, UsbData.BLUEPRINT, new Blueprint(grid, result.copy()).write(level.registryAccess()))
                .writeTo(new ItemStack(GTPaper.BLUEPRINT, plan().getCount()));
        if (!result.isEmpty()) drawn.set(DataComponents.CUSTOM_NAME, result.getHoverName());
        inventory().setStackInSlot(TableSlots.PLAN, drawn);
        return true;
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag shown = new CompoundTag();
        ContainerHelper.saveAllItems(shown, ghosts, false, registries);
        if (!shown.isEmpty()) tag.put(GHOSTS, shown);
        tag.putBoolean(TOP_BLOCKED, isTopBlocked);
        tag.putBoolean(DRAWER_BLOCKED, isDrawerBlocked);
        tag.putBoolean(TOP_FILTERED, isTopFiltered);
        tag.putBoolean(DRAWER_FILTERED, isDrawerFiltered);
        tag.putBoolean(FLUSHING, isFlushing);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ghosts.clear();
        ContainerHelper.loadAllItems(tag.getCompound(GHOSTS), ghosts, registries);
        isTopBlocked = tag.getBoolean(TOP_BLOCKED);
        isDrawerBlocked = tag.getBoolean(DRAWER_BLOCKED);
        isTopFiltered = tag.getBoolean(TOP_FILTERED);
        isDrawerFiltered = tag.getBoolean(DRAWER_FILTERED);
        isFlushing = tag.getBoolean(FLUSHING);
        hasChanged = true;
        known = List.of();
    }
}
