package gregtech.machine.crucible;

import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.registry.GTCrucibles;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A deep mold for whole blocks of metal. Metal only gets in from above, through a faucet. */
public final class BasinBlock extends FoundryBlock implements EntityBlock, MetalReceiver {
    /** The form of everything that is cast in it. */
    public static final String CASTING = "blockSolid";

    public BasinBlock(MachineDefinition definition) {
        super(definition, BlockBehaviour.Properties.of().requiresCorrectToolForDrops());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BasinBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return serverTicker(level, type, GTCrucibles.BASIN_ENTITY.get(), (tickLevel, pos, tickState, basin) -> basin.tick(tickLevel, pos));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof BasinBlockEntity basin) basin.takeTemperatureOfSurroundings();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CrucibleBlock.WALLS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BasinBlockEntity basin) basin.dropItem();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BasinBlockEntity basin) basin.touch(entity);
    }

    @Override
    public long catchMetal(Level level, BlockPos pos, Material material, long available, long temperature) {
        return level.getBlockEntity(pos) instanceof BasinBlockEntity basin ? basin.fill(material, available, temperature) : 0;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BasinBlockEntity basin) basin.giveCastingTo(player, hand);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BasinBlockEntity basin)) return 0;
        if (tool == ToolTypes.THERMOMETER) return ToolTarget.tellTemperature(context, basin.temperature());
        return tool == ToolTypes.PINCERS && context.getClickedFace() == Direction.UP && basin.giveCastingTo(context.getPlayer(), context.getHand()) ? 2000 : 0;
    }
}
