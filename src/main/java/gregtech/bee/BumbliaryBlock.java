package gregtech.bee;

import com.mojang.serialization.MapCodec;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.CoverLimits;
import gregtech.registry.GTBees;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A home for bumblebees. It opens at the top, and only somebody with a scoop can take the bees out. */
public final class BumbliaryBlock extends BaseEntityBlock implements ToolTarget, CoverLimits {
    static final long THERMOMETER_EFFORT = 1000;

    private final MachineDefinition definition;
    private final HiveLayout layout;

    public BumbliaryBlock(MachineDefinition definition, HiveLayout layout) {
        super(MachineBlock.propertiesOf(definition));
        this.definition = definition;
        this.layout = layout;
    }

    public MachineDefinition definition() {
        return definition;
    }

    public HiveLayout layout() {
        return layout;
    }

    /** The colour of the material as RGB. */
    public int color() {
        return definition.parameters().getInt("gt.color");
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Machines are only created from the exported data");
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BumbliaryBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTBees.BUMBLIARY_ENTITY.get(), (tickLevel, pos, tickState, bumbliary) -> bumbliary.tick());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return side != Direction.UP;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BumbliaryBlockEntity bumbliary) bumbliary.open(player, false);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Scoops of this mod get here through {@link #useTool}. This is for those of others. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(GTBees.SCOOPS) || hit.getDirection() != Direction.UP) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BumbliaryBlockEntity bumbliary) {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            bumbliary.open(player, true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BumbliaryBlockEntity bumbliary)) return 0;
        if (tool == ToolTypes.THERMOMETER) return tellClimate(context, bumbliary.climate());
        if (!context.getItemInHand().is(GTBees.SCOOPS) || context.getClickedFace() != Direction.UP || context.getPlayer() == null) return 0;
        bumbliary.open(context.getPlayer(), true);
        return Hammerable.NORMAL_EFFORT;
    }

    static long tellClimate(UseOnContext context, HiveClimate climate) {
        ToolTarget.tell(context, "bee.climate", climate.temperature(), String.valueOf(climate.humidity()));
        return THERMOMETER_EFFORT;
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BumbliaryBlockEntity bumbliary) bumbliary.loseToExplosion();
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BumbliaryBlockEntity bumbliary) bumbliary.dropContents();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        int size = 2 * layout.range() + 1;
        lines.add(Component.translatable("tooltip.gregtech.bumbliary.range",
                Component.literal(size + "x" + size + "x" + size).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GREEN));
        lines.add(Component.translatable("tooltip.gregtech.bumbliary.scoop").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(thermometerTooltip());
    }

    static Component thermometerTooltip() {
        return Component.translatable("tooltip.gregtech.crucible.thermometer").withStyle(ChatFormatting.DARK_GRAY);
    }
}
