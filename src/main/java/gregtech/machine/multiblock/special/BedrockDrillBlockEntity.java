package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.AutomationAccess;
import gregtech.machine.multiblock.MultiblockMainBlockEntity;
import gregtech.machine.multiblock.process.BedrockDrillProcess;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.SpecialMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Stands on bedrock and connects a {@link BedrockDrillProcess} to the world. */
public final class BedrockDrillBlockEntity extends MultiblockMainBlockEntity implements BedrockDrillProcess.Surroundings {
    /** Where the bedrock has to be, seen from the main block. */
    private static final int FLOOR = -5;
    private static final String LUBRICANT = "LUBRICANT";

    private static @Nullable BedrockFloor floor;

    private final BedrockDrillProcess process =
            new BedrockDrillProcess(DrilledRocks.COUNT, RandomSource.create().nextInt(DrilledRocks.COUNT));
    private final EnergyInput rotation = EnergyInput.exploding(this, EnergyType.ROTATION,
            BedrockDrillProcess.INPUT.maximum(), BedrockDrillProcess.EXPLOSION_STRENGTH, this::insert);
    private final FluidTank lubricant = new FluidTank((int) BedrockDrillProcess.LUBRICANT_CAPACITY, BedrockDrillBlockEntity::isLubricant) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final ItemStackHandler piece = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IItemHandler access = new AutomationAccess(piece, (slot, stack) -> false, slot -> true);
    /** Not saved, because it looks again right after loading. */
    private List<Material> ores = List.of();

    public BedrockDrillBlockEntity(BlockPos pos, BlockState state) {
        super(SpecialMultiblocks.BEDROCK_DRILL_ENTITY.get(), pos, state);
    }

    private static BedrockFloor floor() {
        if (floor == null) floor = new BedrockFloor(BedrockFloor.BEDROCK);
        return floor;
    }

    /** Lets tests use other ores, as long as there are none in bedrock. They have to put null back. */
    static void useFloor(@Nullable BedrockFloor other) {
        floor = other;
    }

    public BedrockDrillProcess process() {
        return process;
    }

    /** One entry for each chance of an ore. */
    List<Material> ores() {
        return ores;
    }

    @Override
    protected void work(long ticksSinceLoading) {
        process.tick(ores, this);
    }

    private long insert(long speed, long packets, boolean simulate) {
        if (!simulate) setChanged();
        return process.insert(speed, packets, simulate);
    }

    // Structure

    /**
     * The original wants the main block at height 5 or above, which only says that the bedrock below it has to be in the
     * world. The world does not begin at 0 any more, so this counts from its bottom.
     */
    @Override
    public boolean isRight(Map<Integer, Integer> counts) {
        if (!super.isRight(counts) || worldPosition.getY() + FLOOR < level.getMinBuildHeight()) return false;
        List<Material> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition.offset(-1, FLOOR, -1), worldPosition.offset(1, FLOOR, 1))) {
            Optional<List<Material>> here = floor().oresIn(level.getBlockState(pos));
            if (here.isEmpty()) return false;
            found.addAll(here.get());
        }
        ores = List.copyOf(found);
        return true;
    }

    // What it digs

    @Override
    public boolean makeRoom() {
        ItemStack last = piece.getStackInSlot(0);
        if (last.isEmpty()) return true;
        BlockPos above = worldPosition.above();
        IItemHandler target = level.isLoaded(above) ? level.getCapability(Capabilities.ItemHandler.BLOCK, above, Direction.DOWN) : null;
        if (target != null) piece.setStackInSlot(0, ItemHandlerHelper.insertItem(target, last, false));
        return piece.getStackInSlot(0).isEmpty();
    }

    @Override
    public boolean isComplete() {
        return formation().isFormed();
    }

    @Override
    public boolean useLubricant(long amount) {
        if (lubricant.getFluidAmount() < amount) return false;
        lubricant.drain((int) amount, FluidAction.EXECUTE);
        return true;
    }

    @Override
    public int random(int bound) {
        return level.random.nextInt(bound);
    }

    private boolean isNether() {
        return level.dimension() == Level.NETHER;
    }

    @Override
    public void digOre(String material, int rock) {
        piece.setStackInSlot(0, DrilledRocks.ore(MaterialCatalog.get().material(material), rock, isNether()));
    }

    @Override
    public void digRock(int rock) {
        piece.setStackInSlot(0, DrilledRocks.rock(rock, isNether()));
    }

    @Override
    public void digBedrockDust() {
        piece.setStackInSlot(0, MaterialItemLookup.stack("dust", MaterialCatalog.get().material("Bedrock"), 1));
    }

    void dropContents() {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), piece.getStackInSlot(0));
        piece.setStackInSlot(0, ItemStack.EMPTY);
    }

    // Access

    private static boolean isLubricant(FluidStack fluid) {
        return GTFluids.is(fluid.getFluid(), LUBRICANT);
    }

    /** What the magnifying glass says, with the original's words. */
    Component describeLubricant() {
        FluidStack fluid = lubricant.getFluid();
        return fluid.isEmpty() ? Component.translatableWithFallback("message.gregtech.multiblock.no_lubricant", "WARNING: NO LUBRICANT!!!")
                : Component.translatableWithFallback("message.gregtech.multiblock.lubricant", "%s L of %s", fluid.getAmount(), fluid.getHoverName());
    }

    public IItemHandler itemAccess(@Nullable Direction side) {
        return access;
    }

    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return lubricant;
    }

    public EnergyReceiver energyReceiver(@Nullable Direction side) {
        return rotation;
    }

    @Override
    public IFluidHandler partFluids(BlockPos part, @Nullable Direction side) {
        return lubricant;
    }

    @Override
    public EnergyReceiver partEnergy(BlockPos part, @Nullable Direction side) {
        return rotation;
    }

    // Saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", process.energy());
        tag.putInt("rock", process.rock());
        tag.put("lubricant", lubricant.writeToNBT(registries, new CompoundTag()));
        tag.put("piece", piece.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("energy"), tag.getInt("rock"));
        lubricant.readFromNBT(registries, tag.getCompound("lubricant"));
        piece.deserializeNBT(registries, tag.getCompound("piece"));
    }
}
