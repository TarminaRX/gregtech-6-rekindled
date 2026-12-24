package gregtech.machine.burningbox;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.AutomationAccess;
import gregtech.machine.FireSpreader;
import gregtech.machine.MachineBlockEntity;
import gregtech.registry.GTMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** The fire in a solid burning box: turns fuel into heat and ashes. */
public final class SolidBurningBoxBlockEntity extends MachineBlockEntity {
    public static final int FUEL_SLOT = 0;
    public static final int ASH_SLOT = 1;
    private static final int CATCH_FIRE_CHANCE = 200;

    private final SolidBurningBoxBlock block;
    private final HeatGenerator heat;
    private final HandAccess handAccess;
    /** What the current fuel leaves behind. No new fuel can burn until it has moved to the ash slot. */
    private ItemStack pendingAshes = ItemStack.EMPTY;

    public SolidBurningBoxBlockEntity(BlockPos pos, BlockState state) {
        super(GTMachines.SOLID_BURNING_BOX_ENTITY.get(), pos, state, 1, 1);
        this.block = (SolidBurningBoxBlock) state.getBlock();
        this.heat = new HeatGenerator(block.rate(), block.efficiency());
        this.handAccess = new HandAccess(this, inventory(), block.rate());
    }

    boolean isLit() {
        return getBlockState().getValue(SolidBurningBoxBlock.LIT);
    }

    HandAccess handAccess() {
        return handAccess;
    }

    /** Heat that is left from the fuel burnt so far. */
    public long storedEnergy() {
        return heat.energy();
    }

    void tick(Level level, BlockPos pos, BlockState state) {
        BlockPos front = pos.relative(facing());
        if (state.getValue(SolidBurningBoxBlock.LIT)) {
            burn(level, pos, front);
            if (!heat.canBurn()) level.setBlockAndUpdate(pos, state.setValue(SolidBurningBoxBlock.LIT, false));
            setChanged();
        } else if (level.random.nextInt(CATCH_FIRE_CHANCE) == 0
                && level.getBlockState(front).getBlock() instanceof BaseFireBlock) {
            level.setBlockAndUpdate(pos, state.setValue(SolidBurningBoxBlock.LIT, true));
        }
    }

    private void burn(Level level, BlockPos pos, BlockPos front) {
        if (heat.canBurn()) {
            emitHeat(level, pos);
            heat.burnOneTick();
            // The better the box keeps its heat to itself, the smaller the danger.
            if (block.efficiency() < 1 || level.random.nextInt(block.efficiency()) == 0) {
                FireSpreader.lightRandomSpot(level, pos);
            }
        }
        if (heat.needsFuel()) {
            FireSpreader.lightAround(level, front);
            if (inventory().addWhole(ASH_SLOT, pendingAshes)) pendingAshes = ItemStack.EMPTY;
            if (pendingAshes.isEmpty() && hasAir(level, front)) burnFuel();
        }
    }

    private void emitHeat(Level level, BlockPos pos) {
        EnergyReceiver above = level.getCapability(GTCapabilities.ENERGY_RECEIVER, pos.above(), Direction.DOWN);
        if (above != null) above.insert(EnergyType.HEAT, 1, block.rate(), false);
    }

    private static boolean hasAir(Level level, BlockPos front) {
        BlockState state = level.getBlockState(front);
        return state.getCollisionShape(level, front).isEmpty() && state.getFluidState().isEmpty();
    }

    private void burnFuel() {
        ItemStack stack = inventory().getStackInSlot(FUEL_SLOT);
        SolidFuel.of(stack).filter(fuel -> stack.getCount() >= fuel.items()).ifPresent(fuel -> {
            heat.addFuel(fuel.energy());
            pendingAshes = fuel.residue().copy();
            inventory().extractItem(FUEL_SLOT, fuel.items(), false);
        });
    }

    @Override
    public @Nullable IItemHandler automationAccess(@Nullable Direction side) {
        if (side == facing()) return null;
        return new AutomationAccess(inventory(),
                (slot, stack) -> slot == FUEL_SLOT && SolidFuel.of(stack).isPresent(),
                slot -> slot == ASH_SLOT);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", heat.energy());
        tag.put("pending_ashes", pendingAshes.saveOptional(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        heat.setEnergy(tag.getLong("energy"));
        pendingAshes = ItemStack.parseOptional(registries, tag.getCompound("pending_ashes"));
    }
}
