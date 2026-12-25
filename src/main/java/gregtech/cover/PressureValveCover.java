package gregtech.cover;

import gregtech.machine.HeatDamage;
import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.registry.GTFluids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.List;
import java.util.function.Consumer;

/** Opens a pipe when it is full: into the tank in front of it, or if it is gas, into the air. Until then that side is closed. */
public final class PressureValveCover extends FittingCover {
    private static final float DAMAGE_FACTOR = 2;
    private static final float MOST_DAMAGE = 10;
    private static final double REACH = 2;
    private static final List<CoverPicture> FRONT = List.of(CoverPicture.of("pressurevalve/front"));
    private static final List<CoverPicture> SIDE = List.of(CoverPicture.of("pressurevalve/side"));

    @Override
    protected boolean fits(CoverSide side) {
        return side.host() instanceof FluidPipeBlockEntity pipe && pipe.type().size().tanks() == 1 && !isAtPipe(side);
    }

    private static boolean isAtPipe(CoverSide side) {
        return side.level().getBlockEntity(side.front()) instanceof FluidPipeBlockEntity;
    }

    @Override
    protected boolean allowsConnecting(CoverSide side) {
        return !isAtPipe(side);
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void afterBlock(CoverSide side, long time) {
        if (side.isStopped() || !(side.host() instanceof FluidPipeBlockEntity pipe)) return;
        if (ConnectorBlock.isConnected(pipe.getBlockState(), side.side()) && pipe.getBlockState().getBlock() instanceof ConnectorBlock block) {
            block.disconnect(side.level(), side.pos(), side.side());
        }
        if (pipe.amountIn(0) < pipe.type().capacity()) return;
        IFluidHandler target = side.tankInFront();
        FluidStack content = pipe.contentOf(0);
        if (target != null) {
            int taken = target.fill(content.copy(), FluidAction.EXECUTE);
            if (taken > 0) pipe.access(null).drain(content.copyWithAmount(taken), FluidAction.EXECUTE);
        } else if (GTFluids.isGas(content) && isOpen(side.level(), side.front())) {
            side.play(SoundEvents.FIRE_EXTINGUISH);
            long temperature = content.getFluidType().getTemperature(content);
            AABB around = new AABB(side.pos()).inflate(REACH);
            for (Entity entity : side.level().getEntitiesOfClass(Entity.class, around)) {
                HeatDamage.touch(entity, temperature, DAMAGE_FACTOR, MOST_DAMAGE);
            }
            while (!pipe.contentOf(0).isEmpty()) pipe.access(null).drain(pipe.contentOf(0), FluidAction.EXECUTE);
        }
    }

    private static boolean isOpen(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    @Override
    public int rodWidth() {
        return 4;
    }

    @Override
    public boolean isRod() {
        return true;
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return FRONT;
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return face == Face.FRONT ? FRONT : List.of();
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return SIDE;
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("pressure_valve").copy().withStyle(ChatFormatting.AQUA));
        lines.accept(line("pressure_valve.liquids").copy().withStyle(ChatFormatting.GOLD));
        lines.accept(line("pressure_valve.gases").copy().withStyle(ChatFormatting.GOLD));
        lines.accept(line("cover_controller"));
    }
}
