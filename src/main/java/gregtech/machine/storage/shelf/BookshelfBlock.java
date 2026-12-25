package gregtech.machine.storage.shelf;

import gregtech.machine.MachineDefinition;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMassStorage;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import org.jetbrains.annotations.Nullable;

/** Shows every single book, and is open in front and at the back. */
@EventBusSubscriber(modid = "gregtech")
public final class BookshelfBlock extends OpenShelfBlock implements ToolTarget {
    private static final String MAGICAL = "PROPERTIES.MAGICAL";
    private static final int SIGNAL = 15;
    /** Where the books begin. */
    private static final VoxelShape ALONG_X = box(2, 0, 0, 14, 16, 16);
    private static final VoxelShape ALONG_Z = box(0, 0, 2, 16, 16, 14);
    /** The four outer boards. */
    private static final VoxelShape BOARDS = Shapes.or(box(0, 0, 0, 16, 1, 16), box(0, 15, 0, 16, 16, 16));
    private static final VoxelShape BOARDS_ALONG_X = Shapes.or(BOARDS, box(0, 0, 0, 16, 16, 1), box(0, 0, 15, 16, 16, 16));
    private static final VoxelShape BOARDS_ALONG_Z = Shapes.or(BOARDS, box(0, 0, 0, 1, 16, 16), box(15, 0, 0, 16, 16, 16));

    private final boolean isMagical;

    public BookshelfBlock(MachineDefinition definition, @Nullable ShelfWood wood) {
        super(definition, wood);
        isMagical = wood == null && MaterialCatalog.get().material(definition.parameters().getString("gt.material")).hasTag(MAGICAL);
    }

    private static boolean isAlongX(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isAlongX(state) ? ALONG_X : ALONG_Z;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    /** Things only hold on to the boards. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return isAlongX(state) ? BOARDS_ALONG_X : BOARDS_ALONG_Z;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BookshelfBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTMassStorage.BOOKSHELF_ENTITY.get(),
                (tickLevel, pos, tickState, shelf) -> shelf.tick());
    }

    @Override
    public float getEnchantPowerBonus(BlockState state, LevelReader level, BlockPos pos) {
        float books = level.getBlockEntity(pos) instanceof BookshelfBlockEntity shelf ? shelf.enchantingPower() : 0;
        return (isMagical ? 1 : 0) + books;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        int slot = BookshelfBlockEntity.slotAt(state.getValue(FACING), hit.getDirection(), ClickedSide.of(hit));
        if (hand != InteractionHand.MAIN_HAND || slot < 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BookshelfBlockEntity shelf) shelf.click(player, slot);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Things that fit in go there and do nothing else, also if somebody sneaks. */
    @SubscribeEvent
    static void onClick(RightClickBlock event) {
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!(state.getBlock() instanceof BookshelfBlock) || event.getItemStack().isEmpty() || event.getFace() == null
                || event.getFace().getAxis() != state.getValue(FACING).getAxis()) {
            return;
        }
        event.setUseBlock(TriState.TRUE);
        if (BookLook.fits(event.getItemStack())) event.setUseItem(TriState.FALSE);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BookshelfBlockEntity shelf ? shelf.useTool(tool, context) : 0;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof BookshelfBlockEntity shelf && shelf.givesSignal() ? SIGNAL : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getSignal(state, level, pos, Direction.UP);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (level.getBlockEntity(pos) instanceof BookshelfBlockEntity shelf) {
            shelf.createLoot();
            shelf.explode();
        }
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        boolean isGone = !state.is(newState.getBlock());
        boolean gaveSignal = false;
        if (isGone && level.getBlockEntity(pos) instanceof BookshelfBlockEntity shelf) {
            gaveSignal = shelf.givesSignal();
            shelf.createLoot();
            shelf.dropAll();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (gaveSignal) level.updateNeighborsAt(pos, this);
    }
}
