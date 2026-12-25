package gregtech.machine.multiblock;

import com.mojang.serialization.MapCodec;
import gregtech.machine.Lighters;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What large machines are built of, such as walls and coils.
 *
 * <p>As in the original, a click on one does not open the screen of its machine. Tools do work on the machine through it.
 */
public final class MultiblockPartBlock extends BaseEntityBlock implements ToolTarget {
    /** The part with the most looks has nine. All others show their first one for the numbers they do not have. */
    public static final int LAST_DESIGN = 8;
    /** How it looks inside a machine. 0 is how it looks alone. */
    public static final IntegerProperty DESIGN = IntegerProperty.create("design", 0, LAST_DESIGN);

    private final MachineDefinition definition;
    private final int color;
    private final int flammability;

    public MultiblockPartBlock(MachineDefinition definition) {
        super(MachineBlock.propertiesOf(definition));
        this.definition = definition;
        this.color = definition.parameters().getInt("gt.color");
        this.flammability = definition.parameters().getInt("gt.flammability");
        registerDefaultState(stateDefinition.any().setValue(DESIGN, 0));
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** Its number in the original, by which a {@link Structure} asks for it. */
    public int number() {
        return definition.id();
    }

    /** The colour of the material as RGB. */
    public int color() {
        return color;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Parts are only created from the exported data");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DESIGN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockPartBlockEntity(pos, state);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return flammability;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        MultiblockTooltips.addTools(lines);
    }

    // Changes

    /** Tells the machines around it that they may be complete now. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide || oldState.is(this)) return;
        for (Direction side : Direction.values()) {
            BlockPos neighbour = pos.relative(side);
            MultiblockMain main = level.isLoaded(neighbour) ? mainOf(level.getBlockEntity(neighbour)) : null;
            if (main != null) main.formation().onChange();
        }
    }

    private static @Nullable MultiblockMain mainOf(@Nullable BlockEntity entity) {
        return entity instanceof MultiblockPartBlockEntity part ? part.main() : entity instanceof MultiblockMain main ? main : null;
    }

    private static @Nullable MultiblockMain mainAt(Level level, BlockPos pos) {
        return level.isClientSide ? null : mainOf(level.getBlockEntity(pos));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            MultiblockMain main = mainAt(level, pos);
            if (main != null) main.formation().onChange();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        MultiblockMain main = mainAt(level, pos);
        if (main != null) main.onStep(pos, entity);
        super.stepOn(level, pos, state, entity);
    }

    // Clicks

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool == ToolTypes.WRENCH) return 0;
        MultiblockMain main = mainAt(context.getLevel(), context.getClickedPos());
        if (main == null) {
            if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
            ToolTarget.tell(context, "multiblock.no_main");
            return LOOKING;
        }
        BlockEntity entity = (BlockEntity) main;
        return entity.getBlockState().getBlock() instanceof ToolTarget block ? block.useTool(tool, atMain(context, entity.getBlockPos())) : 0;
    }

    private static UseOnContext atMain(UseOnContext context, BlockPos main) {
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), main, context.isInside());
        return new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(), hit);
    }

    /** Lights the machine it belongs to. */
    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        MultiblockMain main = ability == ItemAbilities.FIRESTARTER_LIGHT ? mainAt(context.getLevel(), context.getClickedPos()) : null;
        if (main instanceof BlockEntity entity && entity.getBlockState()
                .getToolModifiedState(atMain(context, entity.getBlockPos()), ability, simulate) != null) return state;
        return super.getToolModifiedState(state, context, ability, simulate);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        MultiblockMain main = mainAt(level, pos);
        if (main != null && helpToBuild(main, held, player, pos)) return ItemInteractionResult.SUCCESS;
        if (main instanceof BlockEntity entity && Lighters.isLighter(held)) {
            return entity.getBlockState().useItemOn(held, level, player, hand, hit.withPosition(entity.getBlockPos()));
        }
        return super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    /** A click with a part puts everything that is missing around that place there, instead of a single block. */
    static boolean helpToBuild(MultiblockMain main, ItemStack held, Player player, BlockPos clicked) {
        return Formation.partNumber(held) >= 0 && player instanceof ServerPlayer builder && main.formation().build(builder, clicked) > 0;
    }
}
