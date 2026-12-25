package gregtech.machine.sensor;

import gregtech.GregTech;
import gregtech.block.ToolLevels;
import gregtech.cover.Adjustable;
import gregtech.cover.Gauge;
import gregtech.cover.MachineStatus;
import gregtech.cover.Machines;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyItem;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.BatteryBoxBlock;
import gregtech.machine.electric.BatteryBoxBlockEntity;
import gregtech.machine.processing.PacketLimits;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.wire.WireBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Everything that a portable scanner finds out about a block, and the energy that this takes. */
final class BlockReport {
    /** For every kind of question that the block can answer. */
    private static final long ENERGY_PER_ANSWER = 512;
    private static final int LEVEL_FOR_CLASSES = 10;
    private static final double RESISTANCE_TO_GHASTS = 4;
    private static final double RESISTANCE_TO_CREEPERS = 12;
    private static final double RESISTANCE_TO_TNT = 16;
    private static final double RESISTANCE_TO_DYNAMITE = 40;
    private static final TagKey<Block> WRENCH = TagKey.create(Registries.BLOCK, GregTech.id("machines/mined_with_wrench"));

    private final List<Component> lines = new ArrayList<>();
    private long energy;

    private BlockReport() {}

    static BlockReport of(Level level, BlockPos pos, Direction side, int scannerLevel) {
        BlockReport report = new BlockReport();
        BlockEntity entity = level.getBlockEntity(pos);
        report.describeBlock(level, pos, entity, scannerLevel);
        if (entity != null) report.describeMachine(SensorTarget.of(level, pos, side), entity, side);
        return report;
    }

    List<Component> lines() {
        return lines;
    }

    long energy() {
        return energy;
    }

    private static MutableComponent text(String key, Object... values) {
        return Component.translatable("message.gregtech.scanner." + key, values);
    }

    private void add(String key, Object... values) {
        lines.add(text(key, values));
    }

    // The block itself

    private void describeBlock(Level level, BlockPos pos, BlockEntity entity, int scannerLevel) {
        BlockState state = level.getBlockState(pos);
        add("position", pos.getX(), pos.getY(), pos.getZ());
        add("name", state.getBlock().getName());
        add("registry", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        if (scannerLevel >= LEVEL_FOR_CLASSES) {
            add("block_class", state.getBlock().getClass().toString());
            if (entity != null) add("entity_class", entity.getClass().toString());
        }
        double resistance = state.getBlock().getExplosionResistance();
        add("hardness", Float.toString(state.getDestroySpeed(level, pos)), "%d.%d".formatted((int) resistance, (int) (resistance * 10) % 10), proof(resistance));
        Component tool = text("tool." + toolFor(state));
        add(state.requiresCorrectToolForDrops() ? "tool" : "hand", tool, ToolLevels.requiredBy(state));
        if (state.is(BlockTags.BEACON_BASE_BLOCKS)) add("beacon");
    }

    private static Component proof(double resistance) {
        if (resistance < RESISTANCE_TO_GHASTS) return text("proof.terrible").withStyle(ChatFormatting.RED);
        if (resistance < RESISTANCE_TO_CREEPERS) return text("proof.ghast").withStyle(ChatFormatting.RED);
        if (resistance < RESISTANCE_TO_TNT) return text("proof.creeper").withStyle(ChatFormatting.YELLOW);
        return text(resistance <= RESISTANCE_TO_DYNAMITE ? "proof.tnt" : "proof.dynamite").withStyle(ChatFormatting.GREEN);
    }

    private static String toolFor(BlockState state) {
        if (state.is(WRENCH)) return "wrench";
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return "pickaxe";
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) return "axe";
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) return "shovel";
        return state.is(BlockTags.MINEABLE_WITH_HOE) ? "hoe" : "none";
    }

    // What is going on inside

    private void describeMachine(SensorTarget target, BlockEntity entity, Direction side) {
        double weight = ContentReadings.weightOfMetal(target);
        if (weight > 0) answer(() -> text("weight", String.format("%.2f", weight)));
        addGauge("temperature", HeatReadings.temperature(target));
        addGauge("pressure", HeatReadings.pressure(target, 1));
        addGauge("progress", ProgressReadings.progress(target));
        describeState(target.block() == null ? entity : target.block());
        describeEnergy(target.block() == null ? entity : target.block());
        describeTanks(target, side);
        if (entity instanceof WireBlockEntity || entity instanceof AxleBlockEntity) {
            Gauge power = entity instanceof WireBlockEntity ? PowerReadings.electricity(target) : PowerReadings.rotation(target);
            answer(() -> text("power", power.value()));
        }
    }

    private void answer(Supplier<Component> line) {
        energy += ENERGY_PER_ANSWER;
        lines.add(line.get());
    }

    private void addGauge(String key, Gauge gauge) {
        if (gauge.maximum() > 0) answer(() -> text(key, gauge.value(), gauge.maximum()));
    }

    private void describeState(BlockEntity machine) {
        List<Component> states = new ArrayList<>();
        Switchable switchable = Machines.switchOf(machine);
        if (switchable != null) states.add(text("state", text(switchable.isSwitchedOn() ? "on" : "off")));
        if (machine instanceof Adjustable adjustable && adjustable.isAdjustable() && adjustable.setting() != Adjustable.UNKNOWN) states.add(text("mode", adjustable.setting()));
        MachineStatus status = Machines.statusOf(machine);
        if (status != null) states.add(text("running", text(activityOf(status))));
        if (states.isEmpty()) return;
        energy += states.size() * ENERGY_PER_ANSWER;
        MutableComponent line = Component.empty();
        for (int i = 0; i < states.size(); i++) line.append(i == 0 ? "" : " --- ").append(states.get(i));
        lines.add(line);
    }

    private static String activityOf(MachineStatus status) {
        if (status.answers() > 3 && status.hasSucceeded()) return "successfully";
        if (status.isWorking()) return "actively";
        return status.hasPower() ? "passively" : status.couldWork() ? "possible" : "impossible";
    }

    private void describeEnergy(BlockEntity machine) {
        if (machine instanceof BasicMachineBlockEntity basic) {
            BasicMachineBlock block = (BasicMachineBlock) basic.getBlockState().getBlock();
            addInput(block.processSettings().limits(), block.processSettings().energyType().unit());
        } else if (machine instanceof BatteryBoxBlockEntity box) {
            BatteryBoxBlock block = (BatteryBoxBlock) box.getBlockState().getBlock();
            addInput(box.process().input(), block.input().unit());
            long stored = 0;
            long capacity = 0;
            for (int slot = 0; slot < box.inventory().getSlots(); slot++) {
                ItemStack stack = box.inventory().getStackInSlot(slot);
                if (!(stack.getItem() instanceof EnergyItem battery)) continue;
                stored += battery.stored(stack);
                capacity += battery.capacity(stack);
            }
            long total = stored;
            long most = capacity;
            answer(() -> text("stored", total, most, block.output().unit()));
        }
    }

    private void addInput(PacketLimits limits, String unit) {
        answer(() -> text("input", limits.minimum(), limits.maximum(), unit));
    }

    private void describeTanks(SensorTarget target, Direction side) {
        IFluidHandler tanks = target.level().getCapability(Capabilities.FluidHandler.BLOCK, target.touched(), side);
        if (tanks == null) return;
        energy += ENERGY_PER_ANSWER;
        for (int tank = 0; tank < tanks.getTanks(); tank++) {
            FluidStack fluid = tanks.getFluidInTank(tank);
            add("tank", tank, fluid.getAmount(), tanks.getTankCapacity(tank), fluid.isEmpty() ? "" : fluid.getHoverName());
        }
    }
}
