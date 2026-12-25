package gregtech.machine.multiblock.tank;

import gregtech.machine.MachineDefinition;
import gregtech.machine.crucible.MetalReceiver;
import gregtech.machine.crucible.MetalSource;
import gregtech.machine.crucible.MetalTaker;
import gregtech.machine.melting.CrucibleProcess;
import gregtech.machine.multiblock.MultiblockMainBlock;
import gregtech.machine.multiblock.process.CrucibleSize;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/** The bottom of a crucible of 3x3x3 blocks, which is open at the top. It has no front. */
public final class LargeCrucibleBlock extends MultiblockMainBlock implements MetalSource, MetalReceiver {
    private static final int FULL_HARDNESS_FACTOR = 100;

    private final Material material;
    private final boolean acidProof;

    public LargeCrucibleBlock(MachineDefinition definition) {
        super(definition);
        this.material = MaterialCatalog.get().material(definition.parameters().getString("gt.material"));
        this.acidProof = definition.parameters().getBoolean("gt.acidproof");
    }

    public Material material() {
        return material;
    }

    public boolean isAcidProof() {
        return acidProof;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    public boolean canTurn(BlockState state) {
        return false;
    }

    @Override
    public LargeCrucibleBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeCrucibleBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof LargeCrucibleBlockEntity crucible) crucible.interior().takeTemperatureOfSurroundings();
    }

    /** A crucible with something in it is hard to take away by accident. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        float progress = super.getDestroyProgress(state, player, level, pos);
        boolean full = level.getBlockEntity(pos) instanceof LargeCrucibleBlockEntity crucible && crucible.interior().displayedLevel() > 0;
        return full ? progress / FULL_HARDNESS_FACTOR : progress;
    }

    /** Only an item that has not melted yet is left. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof LargeCrucibleBlockEntity crucible) crucible.interior().dropItem();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LargeCrucibleBlockEntity crucible) crucible.onStep(pos, entity);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public boolean pour(Level level, BlockPos pos, Direction side, MetalTaker taker, Set<BlockPos> visited) {
        return level.getBlockEntity(pos) instanceof LargeCrucibleBlockEntity crucible && crucible.interior().pourInto(taker);
    }

    @Override
    public long catchMetal(Level level, BlockPos pos, Material metal, long available, long temperature) {
        return level.getBlockEntity(pos) instanceof LargeCrucibleBlockEntity crucible ? crucible.interior().fill(metal, available, temperature) : 0;
    }

    /** Tools also work from the outside, on any part. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof LargeCrucibleBlockEntity crucible) {
            if (tool == ToolTypes.THERMOMETER) return ToolTarget.tellTemperature(context, crucible.interior().process().temperature());
            if (tool == ToolTypes.SHOVEL && context.getClickedFace() == Direction.UP && context.getPlayer() != null && crucible.isComplete()) {
                return crucible.interior().useShovel(context.getPlayer());
            }
        }
        return super.useTool(tool, context);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        ItemInteractionResult building = super.useItemOn(held, state, level, pos, player, hand, hit);
        if (building.consumesAction() || hit.getDirection() != Direction.UP
                || !(level.getBlockEntity(pos) instanceof LargeCrucibleBlockEntity crucible) || !crucible.isComplete()) return building;
        if (!level.isClientSide) crucible.interior().useHand(player, hand);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return hit.getDirection() == Direction.UP && level.getBlockEntity(pos) instanceof LargeCrucibleBlockEntity crucible && crucible.isComplete()
                ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        CrucibleProcess process = new CrucibleProcess(CrucibleSize.LARGE, material, acidProof);
        lines.add(line("heat", ChatFormatting.AQUA));
        lines.add(line("thermal_mass", ChatFormatting.YELLOW, process.ownWeight()));
        lines.add(line("melts_down", ChatFormatting.DARK_RED, process.maximumTemperature()));
        if (acidProof) lines.add(line("acid_proof", ChatFormatting.GOLD));
        lines.add(line("fire_far", ChatFormatting.DARK_RED, CrucibleSize.LARGE.dangerRange() + 1));
        lines.add(line("contact", ChatFormatting.DARK_RED));
        lines.add(line("shovel", ChatFormatting.DARK_GRAY));
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.crucible." + key, values).withStyle(color);
    }
}
