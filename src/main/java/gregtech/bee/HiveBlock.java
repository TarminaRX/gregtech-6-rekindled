package gregtech.bee;

import com.mojang.serialization.MapCodec;
import gregtech.machine.storage.CoverLimits;
import gregtech.registry.GTBees;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/** Where wild bumblebees live. A scoop takes it along, and everything else only what is inside. */
public final class HiveBlock extends BaseEntityBlock implements ToolTarget, CoverLimits {
    /** That of a jack o'lantern, as in the original. */
    private static final float STRENGTH = 1;
    /** It burns like nothing else. */
    private static final int FLAMMABILITY = 300;

    public HiveBlock() {
        super(Properties.of().mapColor(MapColor.PLANT).sound(SoundType.WOOD).strength(STRENGTH).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK).ignitedByLava());
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new HiveBlock());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HiveBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean canHarvestBlock(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        return player.getMainHandItem().is(GTBees.SCOOPS) || super.canHarvestBlock(state, level, pos, player);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HiveBlockEntity hive) hive.harvest();
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof HiveBlockEntity hive) hive.dropContents();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return entity.getType() != EntityType.ENDER_DRAGON && super.canEntityDestroy(state, level, pos, entity);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = super.getCloneItemStack(state, target, level, pos, player);
        if (level.getBlockEntity(pos) instanceof HiveBlockEntity hive) stack.applyComponents(hive.collectComponents());
        return stack;
    }

    @Override
    public boolean takesCovers() {
        return false;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return false;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.THERMOMETER) return 0;
        return BumbliaryBlock.tellClimate(context, HiveClimate.at(context.getLevel(), context.getClickedPos()));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(BumbliaryBlock.thermometerTooltip());
    }
}
