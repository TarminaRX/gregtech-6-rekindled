package gregtech.machine.handwork;

import gregtech.machine.MachineDefinition;
import gregtech.recipe.SharpenerRecipes;
import gregtech.registry.GTHandwork;
import gregtech.tool.ToolProperties;
import gregtech.tool.Turnable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Sharpens tool heads and grinds enchantments off. It needs a stone, which wears down, and ten clicks for each item. Only
 * its top and its front can be used.
 */
public final class GrindstoneBlock extends HandworkBlock implements Turnable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** How often the stone can still be used. 0 if there is none. */
    public static final IntegerProperty STONE = IntegerProperty.create("stone", 0, 16);

    private static final VoxelShape OUTLINE = box(2, 0, 2, 14, 15, 14);

    public GrindstoneBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(STONE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STONE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public List<Component> description() {
        return List.of(GTHandwork.recipesOf(SharpenerRecipes.SHARPENER), GTHandwork.line("usage.grindstone.stone"),
                GTHandwork.line("usage.grindstone"), GTHandwork.line("click_top_and_front"));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GrindstoneBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shape(BlockState state) {
        return OUTLINE;
    }

    @Override
    protected boolean reactsTo(BlockState state, ItemStack held, Direction side) {
        return side == Direction.UP || side == state.getValue(FACING);
    }

    @Override
    protected void click(Level level, BlockPos pos, Hand hand, BlockHitResult hit) {
        if (!hitsSymbol(pos, hit, level.getBlockState(pos)) && level.getBlockEntity(pos) instanceof GrindstoneBlockEntity stone) stone.use(hand);
    }

    private static boolean hitsSymbol(BlockPos pos, BlockHitResult hit, BlockState state) {
        boolean isLongInZ = state.getValue(FACING).getAxis() == Direction.Axis.Z;
        return hitsSymbol(pos, hit, isLongInZ ? 8 : 4, isLongInZ ? 4 : 8);
    }

    @Override
    protected void playClickSound(Level level, BlockPos pos, BlockState state, BlockHitResult hit) {
        if (state.getValue(STONE) > 0 && !hitsSymbol(pos, hit, state)) level.playLocalSound(pos, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 1, 1, false);
    }

    /** Wrenches turn it by themselves. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return 0;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return super.getDrops(state, params).stream().map(stack -> StatefulDrops.remember(stack, state, STONE)).toList();
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return StatefulDrops.remember(super.getCloneItemStack(state, target, level, pos, player), state, STONE);
    }
}
