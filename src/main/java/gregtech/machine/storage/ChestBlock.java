package gregtech.machine.storage;

import gregtech.machine.MachineDefinition;
import gregtech.registry.GTStorage;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** A single chest of metal, wood or stone. Pipes can use it from every side, and it never joins with another. */
public final class ChestBlock extends ContainerBlock implements ToolTarget {
    /** What a chest is made of, by the names of its textures. */
    public enum Look {
        METALCHEST, WOODCHEST, LOOTCHEST;

        public String texture() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Takes things without touching them, as pincers do. For tools of other mods. */
    public static final ItemAbility TAKE_ALL = ItemAbility.get("gregtech_take_all");

    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 14, 15);
    private static final int FULL_SIGNAL = 15;

    private final Look look;
    private final int flammability;

    public ChestBlock(MachineDefinition definition) {
        super(definition, Properties::noOcclusion);
        look = Look.valueOf(definition.parameters().getString("gt.texture").toUpperCase(Locale.ROOT));
        flammability = definition.parameters().getInt("gt.flammability");
    }

    public Look look() {
        return look;
    }

    int slots() {
        return definition().parameters().getInt("gt.invsize");
    }

    @Override
    public boolean takesCovers() {
        return false;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return false;
    }

    // Looks

    /** The client draws it, because of the lid. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return flammability;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return flammability;
    }

    // Use

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChestBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? createTickerHelper(type, GTStorage.CHEST_ENTITY.get(), (tickLevel, pos, tickState, chest) -> chest.moveLid()) : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!held.canPerformAction(TAKE_ALL)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.emptyInto(player) > 0) {
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2F, 1);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Pincers take as much as fits into the inventory. Each item costs a little, and finding nothing costs the least. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.PINCERS || context.getPlayer() == null
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ChestBlockEntity chest)) {
            return 0;
        }
        int moved = chest.emptyInto(context.getPlayer());
        if (moved > 0) context.getLevel().playSound(null, context.getClickedPos(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.2F, 1);
        return Math.max(LOOKING, moved);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        boolean isBlocked = level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), Direction.DOWN);
        if (!level.isClientSide && !isBlocked && level.getBlockEntity(pos) instanceof ChestBlockEntity chest) chest.open(player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Looks for players that left without closing it. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) chest.countVisitors();
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int parameter) {
        BlockEntity chest = level.getBlockEntity(pos);
        return chest != null && chest.triggerEvent(id, parameter);
    }

    // Redstone

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.isTriggered() ? FULL_SIGNAL : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ChestBlockEntity chest ? ItemHandlerHelper.calcRedstoneFromInventory(chest.inventory()) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(toolTooltip("pincers"));
    }
}
