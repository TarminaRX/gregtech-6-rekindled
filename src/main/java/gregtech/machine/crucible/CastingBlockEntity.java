package gregtech.machine.crucible;

import gregtech.fluid.MaterialFluids;
import gregtech.machine.AutomationAccess;
import gregtech.machine.Climate;
import gregtech.machine.HeatDamage;
import gregtech.registry.GTTools;
import gregtech.machine.melting.MoldProcess;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Connects a {@link MoldProcess} to the world. Molds and basins only differ in what they cast. */
public abstract class CastingBlockEntity extends BlockEntity implements MetalTaker {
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

    protected CastingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, MoldProcess process) {
        super(type, pos, state);
        this.process = process;
    }

    protected final MoldProcess process() {
        return process;
    }

    /** What is inside, or null. Known to clients. */
    public final @Nullable Material displayedMaterial() {
        return displayedMaterial;
    }

    /** Whether it is still liquid. Known to clients. */
    public final boolean isDisplayedMolten() {
        return displayedMolten;
    }

    public final ItemStack casting() {
        return inventory.getStackInSlot(0);
    }

    public final long temperature() {
        return process.temperature();
    }

    final boolean isEmpty() {
        return process.content() == null && casting().isEmpty();
    }

    final void takeTemperatureOfSurroundings() {
        process.setTemperature(Climate.temperature(level, worldPosition));
        setChanged();
    }

    @Override
    public final long fill(Material material, long available, long temperature) {
        if (!casting().isEmpty()) return 0;
        long taken = process.fill(material, available, temperature, CastingBlockEntity::exists);
        if (taken > 0) updateDisplay();
        return taken;
    }

    private static boolean exists(MaterialForm form, Material material) {
        return MaterialItemLookup.find(form, material).isPresent();
    }

    /** Pipes can bring molten metal as a fluid. They have to bring enough for the whole piece at once. */
    public final IFluidHandler fluidAccess(@Nullable Direction side) {
        return new MoltenInput(this);
    }

    final int fillWith(FluidStack fluid, FluidAction action) {
        if (fluid.isEmpty() || GTFluids.isGas(fluid) || !isEmpty()) return 0;
        Optional<MaterialAmount> contents = MaterialFluids.contentsOf(fluid.getFluid(), fluid.getAmount());
        if (contents.isEmpty()) return 0;
        Material material = MaterialCatalog.get().material(contents.get().material());
        long taken = process.amountTaken(material, contents.get().amount(), CastingBlockEntity::exists);
        if (taken <= 0) return 0;
        if (action.execute()) {
            process.pour(material, Math.max(fluid.getFluidType().getTemperature(fluid), material.meltingPoint()));
            updateDisplay();
        }
        return Math.min(fluid.getAmount(), MaterialFluids.amountHolding(fluid.getFluid(), taken));
    }

    final void tick(Level level, BlockPos pos) {
        long outside = Climate.temperature(level, pos);
        boolean wasEmptied = process.content() != null && process.amount() <= 0 && casting().isEmpty();
        if (wasEmptied) process.empty(outside);
        if (process.content() == null) refill(level, pos, wasEmptied);
        switch (process.cool(outside)) {
            case MOLD_MELTED -> {
                inventory.setStackInSlot(0, ItemStack.EMPTY);
                CrucibleInterior.fizz(level, pos);
                CrucibleInterior.turnIntoLava(level, pos);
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

    /**
     * Called in every tick without contents.
     *
     * @param wasEmptied whether the last piece has just been taken out
     */
    protected void refill(Level level, BlockPos pos, boolean wasEmptied) {}

    private void updateDisplay() {
        setChanged();
        if (displayedMaterial == process.content() && displayedMolten == process.isMolten()) return;
        displayedMaterial = process.content();
        displayedMolten = process.isMolten();
        sendToClients();
    }

    protected final void sendToClients() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Puts the finished piece into a hand or the inventory. It may still be hot. */
    final boolean giveCastingTo(Player player, InteractionHand hand) {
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
        // Pincers keep the heat away.
        if (!held.is(GTTools.PINCERS)) HeatDamage.touch(player, process.temperature(), MOST_DAMAGE);
        return true;
    }

    final void touch(Entity entity) {
        HeatDamage.touch(entity, process.temperature(), MOST_DAMAGE);
    }

    final void dropItem() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), casting());
    }

    public final IItemHandler automationAccess(@Nullable Direction side) {
        return new AutomationAccess(inventory, (slot, stack) -> false,
                slot -> process.temperature() - WARM_TO_THE_TOUCH < Climate.temperature(level, worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.putLong("temperature", process.temperature());
        tag.putString("material", SavedMaterials.nameOf(process.content()));
        tag.putLong("amount", process.amount());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        long temperature = tag.contains("temperature") ? tag.getLong("temperature") : process.temperature();
        process.load(temperature, SavedMaterials.find(tag.getString("material")), tag.getLong("amount"));
    }

    /** Clients only learn what they can see. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("material", SavedMaterials.nameOf(displayedMaterial));
        tag.putBoolean("molten", displayedMolten);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        displayedMaterial = SavedMaterials.find(tag.getString("material"));
        displayedMolten = tag.getBoolean("molten");
    }

    @Override
    public final ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }
}
