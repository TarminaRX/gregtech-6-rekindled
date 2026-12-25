package gregtech.machine.steam;

import gregtech.cover.Switchable;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.SwitchableSource;
import gregtech.machine.flux.FluxNeighbours;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSteamMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

/** Connects an {@link EngineProcess} to the world: where the steam comes from and where the strokes and the water go. */
public final class SteamEngineBlockEntity extends BlockEntity implements Switchable, SwitchableSource {
    private final EngineProcess process;
    /** What the colour of the engine shows. The only thing that clients know. */
    private int displayedTemperature;

    public SteamEngineBlockEntity(BlockPos pos, BlockState state) {
        super(GTSteamMachines.STEAM_ENGINE_ENTITY.get(), pos, state);
        process = ((SteamEngineBlock) state.getBlock()).createProcess();
    }

    public EngineProcess process() {
        return process;
    }

    public int displayedTemperature() {
        return displayedTemperature;
    }

    private Direction facing() {
        return getBlockState().getValue(SteamEngineBlock.FACING);
    }

    void tick(Level level, BlockPos pos) {
        if (process.steam() > 0 || process.energy() > 0) setChanged();
        process.tick(new Neighbours(level, pos, facing()));
        if (displayedTemperature != process.temperature()) {
            displayedTemperature = process.temperature();
            sendToClients();
        }
    }

    /** Stops it, or lets it run again. */
    void toggle() {
        process.toggle();
        setChanged();
    }

    @Override
    public boolean isSwitchedOn() {
        return !process.isStopped();
    }

    /** As in the original, this also starts one again that has overheated. One that is off cools down. */
    @Override
    public void switchOn(boolean on) {
        if (on != isSwitchedOn()) toggle();
    }

    @Override
    public boolean gives(EnergyType type, Direction side) {
        return type == EnergyType.PISTON && side == facing();
    }

    @Override
    public void followMachine(boolean on) {
        switchOn(on);
    }

    private void sendToClients() {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private record Neighbours(Level level, BlockPos pos, Direction facing) implements EngineProcess.Surroundings {
        @Override
        public void exhaust(long distilledWater) {
            Exhaust.release(level, pos, facing, distilledWater);
        }

        @Override
        public void strike(long strength) {
            EnergyReceiver target = level.getCapability(GTCapabilities.ENERGY_RECEIVER, pos.relative(facing), facing.getOpposite());
            if (target != null) target.insert(EnergyType.PISTON, strength, 1, false);
            else FluxNeighbours.give(level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(facing), facing.getOpposite()), EnergyType.PISTON, strength, 1);
        }

        @Override
        public void vent() {
            level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
        }
    }

    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return new Tank(side);
    }

    private final class Tank extends InputOnlyTanks {
        private final @Nullable Direction side;

        Tank(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return SteamBoilerBlockEntity.steam(process.steam());
        }

        @Override
        public int getTankCapacity(int tank) {
            return (int) process.steamCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return side == facing().getOpposite() && stack.is(GTFluids.get("steam"));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!isFluidValid(0, resource)) return 0;
            int accepted = (int) process.steamAccepted(resource.getAmount());
            if (action.execute() && accepted > 0) {
                process.addSteam(accepted);
                setChanged();
            }
            return accepted;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("steam", process.steam());
        tag.putLong("energy", process.energy());
        tag.putInt("temperature", process.temperature());
        tag.putInt("stroke", process.stroke());
        tag.putBoolean("active", process.isActive());
        tag.putBoolean("stopped", process.isStopped());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process.load(tag.getLong("steam"), tag.getLong("energy"), tag.getInt("temperature"), tag.getInt("stroke"),
                tag.getBoolean("active"), tag.getBoolean("stopped"));
        displayedTemperature = process.temperature();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("temperature", displayedTemperature);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        displayedTemperature = tag.getInt("temperature");
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
        // The colour is part of the block's model, which has to be drawn again.
        sendToClients();
    }
}
