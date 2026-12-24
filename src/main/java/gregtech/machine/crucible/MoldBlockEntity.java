package gregtech.machine.crucible;

import gregtech.machine.AutomationAccess;
import gregtech.machine.Climate;
import gregtech.machine.HeatDamage;
import gregtech.machine.melting.MoldProcess;
import gregtech.machine.melting.MoldShapes;
import gregtech.material.Material;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTDataComponents;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/** Connects a {@link MoldProcess} to the world. */
public final class MoldBlockEntity extends BlockEntity {
    /** Tells the model which squares are carved out. */
    public static final ModelProperty<Integer> SHAPE = new ModelProperty<>();

    private static final String SHAPE_TAG = "shape";
    private static final float MOST_DAMAGE = 5;
    /** Hoppers wait until a piece is nearly as cold as its surroundings. */
    private static final long WARM_TO_THE_TOUCH = 50;

    private final MoldProcess process;
    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private @Nullable Material displayedMaterial;
    private boolean displayedMolten;

    public MoldBlockEntity(BlockPos pos, BlockState state) {
        super(GTCrucibles.MOLD_ENTITY.get(), pos, state);
        MoldBlock block = (MoldBlock) state.getBlock();
        process = new MoldProcess(block.material(), block.isAcidProof());
    }

    public int shape() {
        return process.shape();
    }

    /** What is in the mold, or null. Known to clients. */
    public @Nullable Material displayedMaterial() {
        return displayedMaterial;
    }

    /** Whether it is still liquid. Known to clients. */
    public boolean isDisplayedMolten() {
        return displayedMolten;
    }

    public ItemStack casting() {
        return inventory.getStackInSlot(0);
    }

    public long temperature() {
        return process.temperature();
    }

    boolean isEmpty() {
        return process.content() == null && casting().isEmpty();
    }

    void setShape(int shape) {
        process.setShape(shape);
        setChanged();
        sendToClients();
    }

    void takeTemperatureOfSurroundings() {
        process.setTemperature(Climate.temperature(level, worldPosition));
        setChanged();
    }

    /** @return how much of the material it took */
    long fill(Material material, long available, long temperature) {
        if (!casting().isEmpty()) return 0;
        long taken = process.fill(material, available, temperature,
                (form, result) -> MaterialItemLookup.find(form, result).isPresent());
        if (taken > 0) updateDisplay();
        return taken;
    }

    void tick(Level level, BlockPos pos) {
        long outside = Climate.temperature(level, pos);
        if (process.content() != null && process.amount() <= 0 && casting().isEmpty()) process.empty(outside);
        switch (process.cool(outside)) {
            case MOLD_MELTED -> {
                inventory.setStackInSlot(0, ItemStack.EMPTY);
                CrucibleBlockEntity.fizz(level, pos);
                CrucibleBlockEntity.turnIntoLava(level, pos);
                return;
            }
            case SOLID -> {
                if (casting().isEmpty()) process.takeCasting().ifPresent(casting -> inventory.setStackInSlot(0,
                        MaterialItemLookup.stack(casting.form().name(), casting.material(), casting.count())));
            }
            case MOLTEN, EMPTY -> {}
        }
        setChanged();
        updateDisplay();
    }

    private void updateDisplay() {
        setChanged();
        if (displayedMaterial == process.content() && displayedMolten == process.isMolten()) return;
        displayedMaterial = process.content();
        displayedMolten = process.isMolten();
        sendToClients();
    }

    private void sendToClients() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Puts the finished piece into a hand or the inventory. It may still be hot. */
    boolean giveCastingTo(Player player, InteractionHand hand) {
        ItemStack casting = casting();
        if (casting.isEmpty()) return false;
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            player.setItemInHand(hand, inventory.extractItem(0, casting.getCount(), false));
        } else if (ItemStack.isSameItemSameComponents(held, casting) && held.getCount() < held.getMaxStackSize()) {
            int fits = Math.min(casting.getCount(), held.getMaxStackSize() - held.getCount());
            held.grow(inventory.extractItem(0, fits, false).getCount());
        } else {
            ItemStack rest = casting.copy();
            if (!player.getInventory().add(rest) && rest.getCount() == casting.getCount()) return false;
            inventory.setStackInSlot(0, rest);
        }
        HeatDamage.touch(player, process.temperature(), MOST_DAMAGE);
        return true;
    }

    void touch(Entity entity) {
        HeatDamage.touch(entity, process.temperature(), MOST_DAMAGE);
    }

    void dropItem() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), casting());
    }

    public IItemHandler automationAccess(@Nullable Direction side) {
        return new AutomationAccess(inventory, (slot, stack) -> false,
                slot -> process.temperature() - WARM_TO_THE_TOUCH < Climate.temperature(level, worldPosition));
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(SHAPE, process.shape());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.putInt(SHAPE_TAG, process.shape());
        tag.putLong("temperature", process.temperature());
        tag.putString("material", SavedMaterials.nameOf(process.content()));
        tag.putLong("amount", process.amount());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        long temperature = tag.contains("temperature") ? tag.getLong("temperature") : process.temperature();
        process.load(tag.getInt(SHAPE_TAG), temperature,
                SavedMaterials.find(tag.getString("material")), tag.getLong("amount"));
    }

    /** Clients only learn what they can see. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(SHAPE_TAG, process.shape());
        tag.putString("material", SavedMaterials.nameOf(displayedMaterial));
        tag.putBoolean("molten", displayedMolten);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        process.setShape(tag.getInt(SHAPE_TAG));
        displayedMaterial = SavedMaterials.find(tag.getString("material"));
        displayedMolten = tag.getBoolean("molten");
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
        // The carved squares are part of the block's model, which has to be built again.
        requestModelDataUpdate();
        sendToClients();
    }

    /** A mold keeps its shape as an item. Without one it carries nothing, so that uncarved molds stack. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (process.shape() != MoldShapes.UNCARVED) components.set(GTDataComponents.MOLD_SHAPE, process.shape());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        process.setShape(components.getOrDefault(GTDataComponents.MOLD_SHAPE, MoldShapes.UNCARVED));
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(SHAPE_TAG);
    }
}
