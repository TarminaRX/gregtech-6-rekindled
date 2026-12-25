package gregtech.machine.tank;

import gregtech.block.Attachment;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTFluids;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A tap or funnel. It hangs on a tank and lets players use it with the container in their hand.
 *
 * <p>The original only allows them on some of its own blocks. Here they work on everything with a fluid capability.
 */
public abstract class FittingBlock extends Block implements ToolTarget {
    private final MachineDefinition definition;
    private final DirectionProperty facing;
    private final boolean isPlastic;
    private final int color;
    private final boolean acidProof;

    /** @param facing the sides it can hang on */
    protected FittingBlock(MachineDefinition definition, DirectionProperty facing, boolean isPlastic) {
        super(Properties.of()
                .mapColor(MapColor.NONE)
                .sound(isPlastic ? SoundType.WOOD : SoundType.STONE)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .noCollission()
                .noOcclusion());
        this.definition = definition;
        this.facing = facing;
        this.isPlastic = isPlastic;
        this.color = definition.parameters().getInt("gt.color");
        this.acidProof = definition.parameters().getBoolean("gt.acidproof");
    }

    public final MachineDefinition definition() {
        return definition;
    }

    /** The colour of the material as RGB. */
    public final int color() {
        return color;
    }

    public final boolean isAcidProof() {
        return acidProof;
    }

    /** Plastic ones are taken down with an axe, all others with a pickaxe. */
    public final boolean isMinedWithAxe() {
        return isPlastic;
    }

    public final DirectionProperty facing() {
        return facing;
    }

    /** What a click with a container or an empty hand does. Called on the server only. */
    protected abstract void use(Level level, BlockPos pos, IFluidHandler tank, Player player, InteractionHand hand);

    /** Neither of them is for gas. */
    protected final boolean canHandle(FluidStack fluid) {
        return !fluid.isEmpty() && !GTFluids.isGas(fluid) && (acidProof || !GTFluids.is(fluid.getFluid(), "ACID"));
    }

    protected static void splash(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 1, 1);
    }

    @Override
    protected final ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                                    Player player, InteractionHand hand, BlockHitResult hit) {
        useOn(state, level, pos, player, hand);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected final InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void useOn(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (level.isClientSide) return;
        Direction side = state.getValue(facing);
        BlockPos target = pos.relative(side);
        IFluidHandler tank = level.getBlockEntity(target) instanceof FittingAccess access ? access.fittingFluids(side.getOpposite())
                : level.getCapability(Capabilities.FluidHandler.BLOCK, target, side.getOpposite());
        if (tank != null) use(level, pos, tank, player, hand);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean canStand = facing.getPossibleValues().contains(Direction.DOWN);
        return defaultBlockState().setValue(facing, Attachment.facingFor(context, canStand));
    }

    @Override
    protected final BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(facing, rotation.rotate(state.getValue(facing)));
    }

    @Override
    protected final BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(facing)));
    }

    @Override
    protected abstract void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder);
}
