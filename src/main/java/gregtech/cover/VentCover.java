package gregtech.cover;

import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.List;
import java.util.function.Consumer;

/** Fills the block it hangs on with the air in front of it. */
public final class VentCover extends FittingCover {
    private static final int INTERVAL = 360;
    private static final int FIRST_TIME = 30;
    /** So that the vents of a block take turns. */
    private static final int DELAY_BETWEEN_SIDES = 60;
    private static final int AMOUNT = 256_000;

    private static final List<CoverPicture> FRONT = List.of(CoverPicture.of("vent/front"));
    private static final List<CoverPicture> BACK = List.of(CoverPicture.of("vent/back"));
    private static final List<CoverPicture> SIDES = List.of(CoverPicture.of("vent/sides"));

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
        if (time % INTERVAL != FIRST_TIME + DELAY_BETWEEN_SIDES * side.side().ordinal() || side.isStopped()) return;
        Level level = side.level();
        BlockPos front = side.front();
        if (!level.isLoaded(front) || !isAir(level, front)) return;
        side.fillHost(new FluidStack(GTFluids.get(airAt(level, front)), AMOUNT), FluidAction.EXECUTE);
    }

    /** Anything that one can walk through, but no liquid. */
    private static boolean isAir(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    private static String airAt(Level level, BlockPos pos) {
        if (level.dimension() == Level.OVERWORLD) return "air";
        if (level.dimension() == Level.NETHER) return "netherair";
        if (level.dimension() == Level.END) return "enderair";
        Holder<Biome> biome = level.getBiome(pos);
        if (biome.is(BiomeTags.IS_END)) return "enderair";
        return biome.is(BiomeTags.IS_NETHER) ? "netherair" : "air";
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
        lines.accept(line("cover_controller"));
    }
}
