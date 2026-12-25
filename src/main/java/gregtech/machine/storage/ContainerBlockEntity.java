package gregtech.machine.storage;

import gregtech.machine.MachineBlockEntity;
import gregtech.machine.storage.garbage.EnderGarbage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Slots with a name. They can wait for the first visitor with their contents, as chests in dungeons do. */
public abstract class ContainerBlockEntity extends MachineBlockEntity implements Nameable, SlotsMenu.Host {
    private static final String NAME = "CustomName";
    private static final String LOOT = "loot_table";
    private static final String LOOT_SEED = "loot_seed";
    /** An explosion takes two of three stacks. */
    private static final int LOST_OF_THREE = 2;

    private @Nullable Component name;
    private @Nullable SeededContainerLoot loot;

    protected ContainerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state, slots, 0, Item.ABSOLUTE_MAX_STACK_SIZE);
    }

    /** Whether somebody may do anything with this block. Asking can change something, see {@link SafeBlockEntity}. */
    public boolean mayUse(Player player) {
        return true;
    }

    @Override
    public final boolean isUsableBy(Player player) {
        return Container.stillValidBlockEntity(this, player) && mayUse(player);
    }

    @Override
    public MachineBlockEntity menuOwner() {
        return this;
    }

    // Loot

    public void setLoot(@Nullable SeededContainerLoot loot) {
        this.loot = loot;
        setChanged();
    }

    /** Whether its contents do not exist yet. */
    public final boolean hasLoot() {
        return loot != null;
    }

    /** Creates its contents, if nobody was here before. */
    protected final void createLoot() {
        if (loot == null || !(level instanceof ServerLevel serverLevel)) return;
        SeededContainerLoot waiting = loot;
        setLoot(null);
        fill(serverLevel, waiting);
    }

    /** Only called once. */
    protected void fill(ServerLevel level, SeededContainerLoot loot) {}

    // Losing it

    /** Called before the contents drop, also when it explodes. */
    protected void beforeRemoval() {}

    protected void loseToExplosion() {
        ServerLevel serverLevel = (ServerLevel) level;
        for (int slot = 0; slot < inventory().getSlots(); slot++) {
            if (level.random.nextInt(3) >= LOST_OF_THREE) continue;
            EnderGarbage.of(serverLevel).add(inventory().getStackInSlot(slot));
            inventory().setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    // Names, saving

    @Override
    public Component getName() {
        return name == null ? getBlockState().getBlock().getName() : name;
    }

    @Override
    public Component getDisplayName() {
        return getName();
    }

    @Override
    public @Nullable Component getCustomName() {
        return name;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (name != null) tag.putString(NAME, Component.Serializer.toJson(name, registries));
        if (loot == null) return;
        tag.putString(LOOT, loot.lootTable().location().toString());
        tag.putLong(LOOT_SEED, loot.seed());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        name = tag.contains(NAME) ? parseCustomNameSafe(tag.getString(NAME), registries) : null;
        ResourceLocation table = tag.contains(LOOT) ? ResourceLocation.tryParse(tag.getString(LOOT)) : null;
        loot = table == null ? null : new SeededContainerLoot(ResourceKey.create(Registries.LOOT_TABLE, table), tag.getLong(LOOT_SEED));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        name = components.get(DataComponents.CUSTOM_NAME);
        loot = components.get(DataComponents.CONTAINER_LOOT);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(DataComponents.CUSTOM_NAME, name);
        components.set(DataComponents.CONTAINER_LOOT, loot);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(NAME);
        tag.remove(LOOT);
        tag.remove(LOOT_SEED);
    }
}
