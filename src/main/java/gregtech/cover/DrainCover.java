package gregtech.cover;

import gregtech.fluid.world.FiniteFluidBlock;
import gregtech.fluid.world.WorldFluidBlock;
import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.List;
import java.util.function.Consumer;

/**
 * Collects the liquid in front of it, rain, and what some creatures leave behind when they walk on it.
 *
 * <p>The original can also collect experience and sewage, but only with fluids of other mods.
 */
public final class DrainCover extends FittingCover {
    private static final int RAIN_INTERVAL = 100;
    private static final int RAIN_PHASE = 10;
    private static final float TOO_COLD_FOR_RAIN = 0.2F;
    private static final int RAIN_AMOUNT = 10_000;

    private static final int LIQUID_INTERVAL = 20;
    private static final int LIQUID_PHASE = 5;
    /** What a river gives at once. It never runs dry. */
    private static final int RIVER_AMOUNT = 16_000;
    private static final int RIVER_DEPTH = 15;

    private static final List<CoverPicture> FRONT = List.of(CoverPicture.of("drain/front"));
    private static final List<CoverPicture> BACK = List.of(CoverPicture.of("drain/back"));
    private static final List<CoverPicture> SIDES = List.of(CoverPicture.of("drain/sides"));

    @Override
    protected boolean fits(CoverSide side) {
        return CoverHosts.hasTank(side);
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    @Override
    protected void beforeBlock(CoverSide side, long time) {
        if (side.isStopped() || !side.level().isLoaded(side.front())) return;
        if (time % RAIN_INTERVAL == RAIN_PHASE) collectRain(side);
        if (time % LIQUID_INTERVAL == LIQUID_PHASE || side.covers().hasNews()) collectLiquid(side);
    }

    private static void collectRain(CoverSide side) {
        Level level = side.level();
        if (side.side() == Direction.DOWN || !level.isRaining()) return;
        BlockPos front = side.front();
        Biome biome = level.getBiome(front).value();
        Biome.ClimateSettings climate = biome.getModifiedClimateSettings();
        if (climate.downfall() <= 0 || climate.temperature() < TOO_COLD_FOR_RAIN || !isRainedOn(level, front, side.side())) return;
        int amount = Math.max(1, (int) (climate.downfall() * RAIN_AMOUNT)) * (level.isThundering() ? 2 : 1);
        side.fillHost(new FluidStack(GTFluids.get("water"), amount), FluidAction.EXECUTE);
    }

    /** On top it falls right in. Beside the block it has to land on something and then flows in. */
    private static boolean isRainedOn(Level level, BlockPos front, Direction side) {
        BlockState state = level.getBlockState(front);
        if (!state.getFluidState().isEmpty() || state.isFaceSturdy(level, front, side.getOpposite())
                || state.isFaceSturdy(level, front, Direction.UP)) return false;
        if (state.getBlock() instanceof SlabBlock || state.getBlock() instanceof StairBlock) return level.isRainingAt(front.above());
        BlockPos ground = front.below();
        return level.isRainingAt(front) && (side == Direction.UP || level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP));
    }

    /** Only if there is room for the whole block, and never against gravity. */
    private static void collectLiquid(CoverSide side) {
        Level level = side.level();
        BlockPos front = side.front();
        BlockState state = level.getBlockState(front);
        if (state.getBlock() instanceof WorldFluidBlock) {
            collectWorldFluid(side, state);
            return;
        }
        FluidState liquid = level.getFluidState(front);
        if (!liquid.isSource() || !(level.getBlockState(front).getBlock() instanceof LiquidBlock)) return;
        FluidStack content = new FluidStack(liquid.getType(), FluidType.BUCKET_VOLUME);
        boolean isWater = level.getBlockState(front).is(Blocks.WATER);
        if (isWater && isInRiver(level, front)) {
            side.fillHost(content.copyWithAmount(RIVER_AMOUNT), FluidAction.EXECUTE);
            return;
        }
        Direction against = liquid.getFluidType().getDensity(content) < 0 ? Direction.UP : Direction.DOWN;
        if (side.side() == against && !GTFluids.isGas(content)) return;
        if (side.fillHostWithAll(content)) level.setBlockAndUpdate(front, Blocks.AIR.defaultBlockState());
    }

    /** The sea, rivers and swamps never run dry. Oil and the like come in eighths, and are taken as far as there is room. */
    private static void collectWorldFluid(CoverSide side, BlockState state) {
        WorldFluidBlock block = (WorldFluidBlock) state.getBlock();
        FluidStack content = block.contents(state);
        if (content.isEmpty()) return;
        if (!(block instanceof FiniteFluidBlock finite)) {
            side.fillHost(content.copyWithAmount(RIVER_AMOUNT), FluidAction.EXECUTE);
            return;
        }
        // Oil falls into it, and gas rises into it.
        if (side.side() == (block.kind().isGas() ? Direction.UP : Direction.DOWN)) return;
        int eighths = 0;
        while (eighths < FiniteFluidBlock.eighthsIn(state) && side.fillHostWithAll(content.copyWithAmount(FiniteFluidBlock.EIGHTH))) eighths++;
        if (eighths > 0) finite.take(side.level(), side.front(), eighths);
    }

    private static boolean isInRiver(Level level, BlockPos pos) {
        int surface = ((ServerLevel) level).getChunkSource().getGenerator().getSeaLevel() - 1;
        return pos.getY() <= surface && pos.getY() >= surface - RIVER_DEPTH && level.getBiome(pos).is(BiomeTags.IS_RIVER);
    }

    @Override
    protected void onStep(CoverSide side, Entity entity) {
        if (side.isStopped() || side.level().getGameTime() % LIQUID_INTERVAL != LIQUID_PHASE) return;
        if (entity.getType() == EntityType.SQUID) drip(side, "squidink", 1);
        else if (entity instanceof Slime slime && entity.getType() == EntityType.SLIME) drip(side, "slime", slime.getSize());
        else if (entity instanceof Slime slime && entity.getType() == EntityType.MAGMA_CUBE) drip(side, "blaze", slime.getSize());
    }

    private static void drip(CoverSide side, String fluid, int amount) {
        side.fillHost(new FluidStack(GTFluids.get(fluid), Math.max(1, amount)), FluidAction.EXECUTE);
    }

    @Override
    public List<CoverPicture> surface(int design) {
        return FRONT;
    }

    @Override
    public List<CoverPicture> plate(int design, Face face) {
        return face == Face.FRONT ? FRONT : face == Face.BACK ? BACK : SIDES;
    }

    @Override
    public List<CoverPicture> holder(int design) {
        return SIDES;
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("drain.blocks"));
        lines.accept(line("drain.rain"));
        lines.accept(line("drain.rivers"));
        lines.accept(line("cover_controller"));
    }
}
