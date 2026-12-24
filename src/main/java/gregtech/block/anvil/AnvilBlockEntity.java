package gregtech.block.anvil;

import gregtech.registry.GTAnvils;
import gregtech.registry.GTDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Remembers what lies on an anvil and how worn it is. */
public final class AnvilBlockEntity extends BlockEntity {
    public static final int SLOTS = 2;
    private static final String DURABILITY = "durability";
    /** Items that do not fit into the inventory appear just above the anvil. */
    private static final double DROP_HEIGHT = 1.2;

    private final NonNullList<ItemStack> slots = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private long durability;

    public AnvilBlockEntity(BlockPos pos, BlockState state) {
        super(GTAnvils.BLOCK_ENTITY.get(), pos, state);
        durability = type().durability();
    }

    public AnvilType type() {
        return ((AnvilBlock) getBlockState().getBlock()).type();
    }

    /** The items on the two halves. Use {@link #setItem} or call {@link #itemsChanged} after changing one. */
    public List<ItemStack> items() {
        return slots;
    }

    public ItemStack item(int slot) {
        return slots.get(slot);
    }

    public void setItem(int slot, ItemStack stack) {
        slots.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack);
        itemsChanged();
    }

    public boolean isEmpty() {
        return slots.stream().allMatch(ItemStack::isEmpty);
    }

    void itemsChanged() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public long durability() {
        return durability;
    }

    void setDurability(long durability) {
        this.durability = durability;
        setChanged();
    }

    /** Puts an item into the inventory, or drops it if there is no space. */
    void give(Player player, ItemStack stack) {
        if (stack.isEmpty() || player.getInventory().add(stack) || level == null) return;
        ItemEntity drop = new ItemEntity(level,
                worldPosition.getX() + 0.5, worldPosition.getY() + DROP_HEIGHT, worldPosition.getZ() + 0.5, stack, 0, 0, 0);
        level.addFreshEntity(drop);
    }

    void dropItems() {
        if (level != null) Containers.dropContents(level, worldPosition, slots);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, slots, registries);
        tag.putLong(DURABILITY, durability);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        slots.clear();
        ContainerHelper.loadAllItems(tag, slots, registries);
        if (tag.contains(DURABILITY)) durability = tag.getLong(DURABILITY);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        durability = components.getOrDefault(GTDataComponents.ANVIL_DURABILITY, type().durability());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(GTDataComponents.ANVIL_DURABILITY, durability);
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(DURABILITY);
    }
}
