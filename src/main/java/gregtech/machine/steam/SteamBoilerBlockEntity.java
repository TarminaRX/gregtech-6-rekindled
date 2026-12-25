package gregtech.machine.steam;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.HeatDamage;
import gregtech.machine.tank.LargeTank;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSteamMachines;
import gregtech.tool.ToolTarget;
import gregtech.tool.Plungeable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/** Connects a {@link BoilerProcess} to the world: water, heat, steam and what happens if there is too much of it. */
public final class SteamBoilerBlockEntity extends BlockEntity implements EnergyReceiver, Plungeable {
    private static final int LIMESCALE_CHANCE = 10;
    private static final float MOST_CONTACT_DAMAGE = 10;

    private final BoilerProcess process;
    private final FluidTank water = new FluidTank(BoilerProcess.WATER_CAPACITY, stack -> GTFluids.is(stack.getFluid(), "WATER")) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    public SteamBoilerBlockEntity(BlockPos pos, BlockState state) {
        super(GTSteamMachines.STEAM_BOILER_ENTITY.get(), pos, state);
        process = new BoilerProcess(((SteamBoilerBlock) state.getBlock()).output());
    }

    public BoilerProcess process() {
        return process;
    }

    public FluidStack water() {
        return water.getFluid();
    }

    void tick(Level level, BlockPos pos) {
        if (process.heat() > 0 || process.steam() > 0) setChanged();
        boilWater(level);
        process.coolDown();
        emitSteam(level, pos);
        if (process.bursts()) {
            explode();
            return;
        }
        BlockState state = getBlockState();
        if (state.getValue(SteamBoilerBlock.PRESSURE) != process.gauge()) {
            // Only its looks change, so the neighbours do not need to know.
            level.setBlock(pos, state.setValue(SteamBoilerBlock.PRESSURE, process.gauge()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private void boilWater(Level level) {
        int boiling = (int) process.boilingWater(water.getFluidAmount());
        if (boiling <= 0) return;
        water.drain(boiling, FluidAction.EXECUTE);
        boolean leavesLimescale = !water.isEmpty() && water.getFluid().getFluid() != GTFluids.get("ic2distilledwater");
        if (leavesLimescale && level.random.nextInt(LIMESCALE_CHANCE) == 0) process.addLimescale(boiling);
        process.boil(boiling);
    }

    private void emitSteam(Level level, BlockPos pos) {
        int amount = (int) process.steamToEmit();
        if (amount <= 0) return;
        IFluidHandler above = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.above(), Direction.DOWN);
        if (above != null) process.removeSteam(above.fill(steam(amount), FluidAction.EXECUTE));
    }

    static FluidStack steam(long amount) {
        return amount <= 0 ? FluidStack.EMPTY : new FluidStack(GTFluids.get("steam"), (int) amount);
    }

    void explode() {
        level.removeBlock(worldPosition, false);
        explode(level, worldPosition);
    }

    /** The block itself has to be gone already, or it would dampen the explosion. */
    void explode(Level level, BlockPos pos) {
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                process.explosionStrength(), Level.ExplosionInteraction.BLOCK);
    }

    void touch(Entity entity) {
        float burn = process.burn();
        if (burn > 0) HeatDamage.apply(entity, Math.min(MOST_CONTACT_DAMAGE, burn));
    }

    /** @return how much limescale came out, or 0 if there was none or the boiler did not survive it */
    long scrapeOut(Player player) {
        if (process.efficiency() >= BoilerProcess.FULL_EFFICIENCY) return 0;
        if (process.isDangerousToOpen()) {
            explode();
            return 0;
        }
        float burn = process.burn();
        if (burn > 0) HeatDamage.apply(player, burn);
        setChanged();
        return process.removeLimescale();
    }

    /** Lets the water out, or if there is none, the steam. */
    @Override
    public long plunge() {
        long amount = water.isEmpty() ? process.steam() : water.getFluidAmount();
        if (water.isEmpty()) process.removeSteam(amount);
        else water.setFluid(FluidStack.EMPTY);
        setChanged();
        return amount;
    }

    /** What a magnifying glass shows. */
    long inspect(UseOnContext context) {
        int limescale = BoilerProcess.FULL_EFFICIENCY - process.efficiency();
        if (limescale == 0) ToolTarget.tell(context, "boiler.no_limescale");
        else ToolTarget.tell(context, "boiler.limescale", String.format("%.2f", limescale / 100.0));
        if (water.isEmpty()) ToolTarget.tell(context, "boiler.no_water");
        else ToolTarget.tell(context, LargeTank.describe(water.getFluid(), water.getFluidAmount(), water.getCapacity()));
        return ToolTarget.LOOKING;
    }

    /** Takes any amount of heat, even more than is good for it. */
    @Override
    public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
        if (type != EnergyType.HEAT) return 0;
        if (!simulate) {
            process.addHeat(Math.abs(packetSize * packets));
            setChanged();
        }
        return packets;
    }

    /** Water goes in through every side except the top, which is for steam. */
    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return new Tanks(side != null && side != Direction.UP);
    }

    private final class Tanks extends InputOnlyTanks {
        private static final int WATER = 0;
        private final boolean acceptsWater;

        Tanks(boolean acceptsWater) {
            this.acceptsWater = acceptsWater;
        }

        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == WATER ? water.getFluid() : steam(process.steam());
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == WATER ? water.getCapacity() : (int) process.capacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return acceptsWater && tank == WATER && water.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return acceptsWater ? water.fill(resource, action) : 0;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("water", water.writeToNBT(registries, new CompoundTag()));
        tag.putLong("steam", process.steam());
        tag.putLong("heat", process.heat());
        tag.putInt("efficiency", process.efficiency());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        water.readFromNBT(registries, tag.getCompound("water"));
        int efficiency = tag.contains("efficiency") ? tag.getInt("efficiency") : BoilerProcess.FULL_EFFICIENCY;
        process.load(tag.getLong("heat"), tag.getLong("steam"), efficiency);
    }
}
