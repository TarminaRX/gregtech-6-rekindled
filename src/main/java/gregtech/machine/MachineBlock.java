package gregtech.machine;

import gregtech.tool.Turnable;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;

import java.util.function.UnaryOperator;

/** What all machines have in common: a front, a colour and a strength taken from the exported data. */
public abstract class MachineBlock extends BaseEntityBlock implements Turnable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** Looking further down or up than this places a machine upright. */
    private static final float STEEP = 65;

    private final MachineDefinition definition;
    private final int color;

    protected MachineBlock(MachineDefinition definition) {
        this(definition, UnaryOperator.identity());
    }

    /** @param changes what is different from other machines */
    protected MachineBlock(MachineDefinition definition, UnaryOperator<Properties> changes) {
        super(changes.apply(propertiesOf(definition)));
        this.definition = definition;
        this.color = definition.parameters().getInt("gt.color");
        registerDefaultState(stateDefinition.any().setValue(facingProperty(), Direction.NORTH));
    }

    public final MachineDefinition definition() {
        return definition;
    }

    /** The colour of the material as RGB. */
    public final int color() {
        return color;
    }

    /** The strength and sound of a machine. Those that an axe takes down are of wood and come off by hand as well. */
    public static Properties propertiesOf(MachineDefinition definition) {
        boolean isWooden = definition.harvestTool().equals("axe");
        // The original gives its resistance to explosions directly, on the scale that Minecraft still uses today.
        // Ordinary 1.7.10 blocks need a conversion (setResistance), but these do not go through it.
        Properties properties = Properties.of()
                .mapColor(isWooden ? MapColor.WOOD : MapColor.METAL)
                .sound(isWooden ? SoundType.WOOD : SoundType.STONE)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false);
        return isWooden ? properties : properties.requiresCorrectToolForDrops();
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected final MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Machines are only created from the exported data");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(facingProperty());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(facingProperty(), context.getHorizontalDirection().getOpposite());
    }

    /** The side towards the player, also if they look down or up. For machines that can face in all six directions. */
    protected static Direction facingTowardsPlayer(BlockPlaceContext context) {
        float pitch = context.getPlayer() == null ? 0 : context.getPlayer().getXRot();
        if (pitch >= STEEP) return Direction.UP;
        if (pitch <= -STEEP) return Direction.DOWN;
        return context.getHorizontalDirection().getOpposite();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(facingProperty(), rotation.rotate(state.getValue(facingProperty())));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(facingProperty())));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            machine.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
