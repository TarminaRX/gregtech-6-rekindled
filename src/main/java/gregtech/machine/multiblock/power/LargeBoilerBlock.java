package gregtech.machine.multiblock.power;

import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockMainBlock;
import gregtech.machine.multiblock.process.LargeBoilerProcess;
import gregtech.machine.steam.BoilerProcess;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;

import java.util.List;

/** The main block of a large boiler, with a gauge on its front. */
public final class LargeBoilerBlock extends MultiblockMainBlock {
    /** The reading of the gauge. */
    public static final IntegerProperty PRESSURE = IntegerProperty.create("pressure", 0, BoilerProcess.GAUGE_STEPS);

    private final long output;

    public LargeBoilerBlock(MachineDefinition definition) {
        super(definition);
        this.output = definition.parameters().getLong("gt.output.su");
        registerDefaultState(defaultBlockState().setValue(PRESSURE, 0));
    }

    LargeBoilerProcess createProcess() {
        return new LargeBoilerProcess(output);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PRESSURE);
    }

    @Override
    public LargeBoilerBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeBoilerBlockEntity(pos, state);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof LargeBoilerBlockEntity boiler)) return 0;
        if (tool == ToolTypes.CHISEL && context.getPlayer() != null) return boiler.scrapeOut(context.getPlayer());
        if (tool == ToolTypes.THERMOMETER) {
            ToolTarget.tell(context, "boiler.heat", boiler.process().process().heat(), boiler.process().process().capacity());
            return Hammerable.NORMAL_EFFORT;
        }
        // Instead of telling that it is complete, it tells about its insides.
        if (tool == ToolTypes.MAGNIFYING_GLASS && boiler.formation().isFormed()) return boiler.inspect(context);
        return super.useTool(tool, context);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (!level.isClientSide && !player.hasInfiniteMaterials()
                && level.getBlockEntity(pos) instanceof LargeBoilerBlockEntity boiler && boiler.process().isDangerousToRemove()) {
            boiler.explode();
            return false;
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    /** Explosions set each other off. */
    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        LargeBoilerBlockEntity boiler = level.getBlockEntity(pos) instanceof LargeBoilerBlockEntity found ? found : null;
        super.onBlockExploded(state, level, pos, explosion);
        if (!level.isClientSide && boiler != null && boiler.process().isDangerousToRemove()) boiler.explode(level);
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        PowerTooltips.addBoiler(createProcess().process(), output, lines);
    }
}
