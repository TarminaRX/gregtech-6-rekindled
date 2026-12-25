package gregtech.energy;

import gregtech.config.GTConfig.Server;
import gregtech.config.Setting;
import gregtech.cover.ButtonPanelCover;
import gregtech.cover.CanvasCover;
import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.cover.DrainCover;
import gregtech.cover.PanelCover;
import gregtech.cover.VentCover;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.Collection;
import java.util.Set;

/**
 * What fire, water, rain, thunder and too much energy do to a machine, as the settings in {@code machines} want it. With the original's
 * defaults, a machine that runs next to fire or water, or in the rain, breaks now and then, and too much energy only makes a noise.
 *
 * <p>A machine keeps one of these and asks it every tick; it checks every 600 ticks, as the original's {@code doDefaultStructuralChecks}.
 */
public final class MachineHazards {
    /** The original checks in the tick that is 5 after a multiple of 600. */
    static final int INTERVAL = 600;
    static final int OFFSET = 5;
    private static final Set<EnergyType> WEAK_TO_FIRE = Set.of(EnergyType.ELECTRICITY, EnergyType.COLD);
    private static final Set<EnergyType> WEAK_TO_WATER = Set.of(EnergyType.ELECTRICITY, EnergyType.HEAT, EnergyType.COLD);
    private static final Set<EnergyType> WEAK_TO_THUNDER = Set.of(EnergyType.ELECTRICITY);
    /** All but cold, time and flux explode with force; the rest only pops. */
    private static final Set<EnergyType> NOT_EXPLODING = Set.of(EnergyType.COLD, EnergyType.TIME, EnergyType.FLUX);
    private static final double STRONG = 4;
    private static final double WEAK = 0.1;
    /** Highest voltage of each tier, from ULV up. */
    private static final long[] VOLTAGES = {8, 32, 128, 512, 2048, 8192, 32768, 131072, 524288, 2097152, 8388608, 33554432, 134217728,
            536870912, Integer.MAX_VALUE, Long.MAX_VALUE};

    /** Whether a side of a machine keeps the weather out, by itself or with a cover. */
    public interface Proofing {
        Proofing NONE = (hazard, side) -> false;

        boolean keepsOut(Hazard hazard, Direction side);
    }

    public enum Hazard { FIRE, WATER, RAIN, THUNDER }

    private int noises;

    /**
     * Checks the surroundings of a running machine every 600 ticks, and destroys it if something is wrong and the settings want that.
     *
     * @param ticks a counter of the machine that goes up by one every tick
     * @return false if the machine is gone or something was wrong, as the original's check
     */
    public boolean check(BlockEntity machine, long ticks, Collection<EnergyType> types, Proofing proofing) {
        if (ticks % INTERVAL != OFFSET) return true;
        return checkNow(machine, types, proofing);
    }

    /** The check itself, whatever the time. */
    public boolean checkNow(BlockEntity machine, Collection<EnergyType> types, Proofing proofing) {
        Level level = machine.getLevel();
        if (level == null || level.isClientSide) return true;
        BlockPos pos = machine.getBlockPos();
        RandomSource random = level.random;
        for (EnergyType type : types) {
            if (WEAK_TO_FIRE.contains(type)) {
                for (Direction side : Direction.values()) {
                    if (!keepsOut(machine, proofing, Hazard.FIRE, side) && level.getBlockState(pos.relative(side)).is(BlockTags.FIRE) && random.nextInt(10) == 0) {
                        return hit(level, pos, type, Server.EXPLODE_BY_FIRE, Server.BREAK_BY_FIRE);
                    }
                }
            }
            if (WEAK_TO_WATER.contains(type)) {
                for (Direction side : Direction.values()) {
                    if (side == Direction.DOWN) continue;
                    if (!keepsOut(machine, proofing, Hazard.WATER, side) && isLiquid(level.getBlockState(pos.relative(side)))) {
                        return hit(level, pos, type, Server.EXPLODE_BY_WATER, Server.BREAK_BY_WATER);
                    }
                    if (!keepsOut(machine, proofing, Hazard.RAIN, side) && level.isRaining() && random.nextInt(100) == 0
                            && level.isRainingAt(pos.relative(side))) {
                        return hit(level, pos, type, Server.EXPLODE_BY_RAIN, Server.BREAK_BY_RAIN);
                    }
                }
            }
            if (WEAK_TO_THUNDER.contains(type)) {
                for (Direction side : Direction.values()) {
                    if (side == Direction.DOWN) continue;
                    if (!keepsOut(machine, proofing, Hazard.THUNDER, side) && level.isThundering() && random.nextInt(1000) == 0
                            && level.isRainingAt(pos.relative(side))) {
                        return hit(level, pos, type, Server.EXPLODE_BY_THUNDER, Server.BREAK_BY_THUNDER);
                    }
                }
            }
        }
        return true;
    }

    /**
     * A packet that was too big for the machine. The caller makes its own noise, which the original makes in any case.
     *
     * @return whether the machine is gone
     */
    public static boolean overcharge(Level level, BlockPos pos, long packetSize, EnergyType type) {
        if (level.isClientSide) return false;
        if (Server.EXPLODE_BY_OVERLOAD.get()) {
            destroy(level, pos, NOT_EXPLODING.contains(type) ? WEAK : tier(packetSize));
            return true;
        }
        if (Server.BREAK_BY_OVERLOAD.get()) {
            destroy(level, pos, WEAK);
            return true;
        }
        return false;
    }

    /** How hard too much voltage blows up a machine: the number of its tier, from 0 for 8 or less. */
    static int tier(long packetSize) {
        long size = Math.abs(packetSize);
        for (int tier = 0; tier < VOLTAGES.length; tier++) if (size <= VOLTAGES[tier]) return tier;
        return VOLTAGES.length;
    }

    private boolean hit(Level level, BlockPos pos, EnergyType type, Setting<Boolean> explodes, Setting<Boolean> breaks) {
        if (explodes.get()) {
            destroy(level, pos, NOT_EXPLODING.contains(type) ? WEAK : STRONG);
        } else if (breaks.get()) {
            destroy(level, pos, WEAK);
        } else if (noises++ % 256 == 0) {
            level.playSound(null, pos, OverchargeSounds.of(type), SoundSource.BLOCKS, 1, 1);
        }
        return false;
    }

    /** Gone, and with force from 1 up an explosion. What was inside drops, as when the block is removed in any other way. */
    private static void destroy(Level level, BlockPos pos, double strength) {
        level.removeBlock(pos, false);
        if (strength < 1) {
            level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1, 1);
        } else {
            level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, (float) strength, Level.ExplosionInteraction.BLOCK);
        }
    }

    private static boolean keepsOut(BlockEntity machine, Proofing proofing, Hazard hazard, Direction side) {
        if (proofing.keepsOut(hazard, side)) return true;
        CoverSide cover = Covers.at(machine, side);
        if (cover == null) return false;
        // Plates and the like close a side, while attachments do not, as in the original.
        return cover.cover() instanceof PanelCover || cover.cover() instanceof CanvasCover || cover.cover() instanceof VentCover
                || cover.cover() instanceof DrainCover || cover.cover() instanceof ButtonPanelCover;
    }

    /** Water, lava and the like, but not a block that only has some water in it, which 1.7.10 did not know. */
    static boolean isLiquid(BlockState state) {
        FluidState fluid = state.getFluidState();
        return !fluid.isEmpty() && fluid.createLegacyBlock().getBlock() == state.getBlock();
    }
}
