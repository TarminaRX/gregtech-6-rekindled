package gregtech.bee;

import gregtech.cover.MachineStatus;
import gregtech.machine.AutomationAccess;
import gregtech.machine.storage.garbage.EnderGarbage;
import gregtech.registry.GTBees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;
import java.util.Random;

/** The bees in a bumbliary. {@link HiveProcess} says what they do, and this connects them to the world. */
public final class BumbliaryBlockEntity extends BlockEntity implements HiveProcess.Surroundings, HiveProcess.Slots<ItemStack>, MachineStatus {
    private static final String INVENTORY = "inventory";
    private static final String LIFE = "life";
    private static final String REST = "rest";
    private static final String OFFSPRING = "offspring";
    /** An explosion takes two of three stacks. */
    private static final int LOST_OF_THREE = 2;

    private final HiveLayout layout;
    private final ItemStackHandler inventory;
    private final IItemHandler automation;
    private final HiveProcess<ItemStack> process;
    private final Random random = new Random();
    private boolean hasLookedAround;

    public BumbliaryBlockEntity(BlockPos pos, BlockState state) {
        super(GTBees.BUMBLIARY_ENTITY.get(), pos, state);
        layout = ((BumbliaryBlock) state.getBlock()).layout();
        inventory = new ItemStackHandler(layout.slots()) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        automation = new AutomationAccess(inventory, (slot, stack) -> false, layout::isAutomatic);
        process = new HiveProcess<>(layout, BeeStacks.INSTANCE, this);
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    /** What pipes can do, on every side. */
    public IItemHandler automation() {
        return automation;
    }

    public HiveProcess<ItemStack> process() {
        return process;
    }

    void tick() {
        lookAround();
        process.tick(level.getGameTime(), this, random);
        // Its age changes all the time, which nobody needs to be told about.
        if (process.life() > 0 || process.rest() < HiveProcess.REST) level.blockEntityChanged(worldPosition);
    }

    private void lookAround() {
        if (!hasLookedAround) process.lookAround(this);
        hasLookedAround = true;
    }

    /** What a thermometer says. */
    HiveClimate climate() {
        lookAround();
        return new HiveClimate(process.temperature(), process.humidity());
    }

    // Slots

    @Override
    public ItemStack get(int slot) {
        return inventory.getStackInSlot(slot);
    }

    @Override
    public void set(int slot, ItemStack stack) {
        inventory.setStackInSlot(slot, stack);
    }

    /** Bees do not survive it if somebody destroys their home while they have a queen. */
    void dropContents() {
        for (int slot = 0; slot < layout.slots(); slot++) {
            ItemStack stack = get(slot);
            if (process.life() > 0 && BeeStacks.itemOf(stack) != null) stack = process.killed(stack);
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    void loseToExplosion() {
        for (int slot = 0; slot < layout.slots(); slot++) {
            if (level.random.nextInt(3) >= LOST_OF_THREE) continue;
            EnderGarbage.of((ServerLevel) level).add(get(slot));
            set(slot, ItemStack.EMPTY);
        }
    }

    // The world around it

    @Override
    public boolean seesSky() {
        for (Direction side : Direction.values()) {
            BlockPos pos = worldPosition.relative(side);
            // What is not loaded counts as open.
            if (side != Direction.DOWN && level.dimensionType().hasSkyLight() && (!level.isLoaded(pos) || HiveClimate.seesSky(level, pos))) return true;
        }
        return false;
    }

    @Override
    public long temperature() {
        return HiveClimate.at(level, worldPosition).temperature();
    }

    @Override
    public float humidity() {
        return HiveClimate.at(level, worldPosition).humidity();
    }

    @Override
    public boolean isRaining() {
        return level.isRaining();
    }

    @Override
    public boolean isThundering() {
        return level.isThundering();
    }

    @Override
    public boolean isDay() {
        return HiveClimate.isDay(level);
    }

    @Override
    public boolean finds(BeeFamily family, int range, Random random) {
        return FlowerSearch.finds(level, worldPosition, family, range, random);
    }

    @Override
    public void sting(BeeKind queen) {
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(layout.stingRange()))) Stings.sting(target, queen);
    }

    // Visitors

    /** @param withScoop whether they may take the bees out */
    void open(Player player, boolean withScoop) {
        boolean isCreative = player.getAbilities().instabuild;
        if (!isCreative) process.disturb();
        if (process.hasQueen()) Stings.sting(player, BeeStacks.itemOf(get(layout.royal())).kind());
        boolean canTakeBees = withScoop || isCreative;
        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return getBlockState().getBlock().getName();
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player user) {
                return new BumbliaryMenu(id, playerInventory, BumbliaryBlockEntity.this, canTakeBees);
            }
        }, buffer -> buffer.writeBoolean(layout == HiveLayout.ADVANCED).writeBoolean(canTakeBees));
    }

    HiveLayout layout() {
        return layout;
    }

    // For sensors

    @Override
    public boolean couldWork() {
        return hasPower();
    }

    @Override
    public boolean hasPower() {
        return process.life() > 0 || process.rest() < HiveProcess.REST;
    }

    @Override
    public boolean isWorking() {
        return process.life() > 0;
    }

    @Override
    public boolean hasSucceeded() {
        return process.hasEnded();
    }

    // Loading and saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(INVENTORY, inventory.serializeNBT(registries));
        tag.putLong(LIFE, process.life());
        tag.putLong(REST, process.rest());
        ListTag offspring = new ListTag();
        process.offspring().forEach(child -> offspring.add(child.save(registries)));
        tag.put(OFFSPRING, offspring);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag contents = tag.getCompound(INVENTORY);
        // The size is that of the block, whatever was saved.
        contents.putInt("Size", layout.slots());
        inventory.deserializeNBT(registries, contents);
        List<ItemStack> offspring = tag.getList(OFFSPRING, Tag.TAG_COMPOUND).stream()
                .map(child -> ItemStack.parseOptional(registries, (CompoundTag) child)).filter(child -> BeeStacks.itemOf(child) != null).toList();
        process.restore(tag.getLong(LIFE), tag.getLong(REST), offspring);
    }
}
