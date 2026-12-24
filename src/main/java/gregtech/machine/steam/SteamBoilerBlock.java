package gregtech.machine.steam;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSteamMachines;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/** Boils water with the heat of a burning box below and gives off steam upwards. The gauge on its front shows the pressure. */
public final class SteamBoilerBlock extends MachineBlock implements ToolTarget {
    /** The reading of the gauge. */
    public static final IntegerProperty PRESSURE = IntegerProperty.create("pressure", 0, BoilerProcess.GAUGE_STEPS);

    /** Smaller than the block, so that whoever leans against it gets burnt. */
    private static final VoxelShape COLLISION_SHAPE = box(2, 2, 2, 14, 14, 14);

    private final long output;

    public SteamBoilerBlock(MachineDefinition definition) {
        super(definition);
        this.output = definition.parameters().getLong("gt.output.su");
        registerDefaultState(defaultBlockState().setValue(PRESSURE, 0));
    }

    /** Steam per tick. */
    public long output() {
        return output;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PRESSURE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamBoilerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTSteamMachines.STEAM_BOILER_ENTITY.get(),
                (tickLevel, pos, tickState, boiler) -> boiler.tick(tickLevel, pos));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPE;
    }

    /** Torches and the like still see a full block. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SteamBoilerBlockEntity boiler) boiler.touch(entity);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return tool == ToolTypes.CHISEL && context.getPlayer() != null
                && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof SteamBoilerBlockEntity boiler
                ? boiler.scrapeOut(context.getPlayer()) : 0;
    }

    /** Buckets and other containers of water. The original needs a funnel for this, which does not exist yet. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        boolean holdsWater = FluidUtil.getFluidContained(held).filter(fluid -> GTFluids.is(fluid.getFluid(), "WATER")).isPresent();
        if (!holdsWater) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SteamBoilerBlockEntity boiler) {
            FluidUtil.interactWithFluidHandler(player, hand, boiler.waterInput());
        }
        // Even if it is full, the water must not end up on the floor.
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Taking away a boiler under pressure is the last mistake one makes with it. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (!level.isClientSide && !player.hasInfiniteMaterials()
                && level.getBlockEntity(pos) instanceof SteamBoilerBlockEntity boiler && boiler.process().isDangerousToRemove()) {
            boiler.explode();
            return false;
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    /** Explosions set each other off. */
    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        SteamBoilerBlockEntity boiler = level.getBlockEntity(pos) instanceof SteamBoilerBlockEntity found ? found : null;
        super.onBlockExploded(state, level, pos, explosion);
        if (!level.isClientSide && boiler != null && boiler.process().isDangerousToRemove()) boiler.explode(level, pos);
    }
}
