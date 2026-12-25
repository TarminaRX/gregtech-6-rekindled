package gregtech.machine.storage.mass;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTMassStorage;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Holds many items of one kind. Its front shows how many, and clicks on it put items in and take them out. */
public final class MassStorageBlock extends MachineBlock implements ToolTarget {
    /** Whether duct tape holds it together. */
    public static final BooleanProperty TAPED = BooleanProperty.create("taped");

    public enum Kind {
        STANDARD("MultiTileEntityMassStorageStandard", 6, 0xFFFFFF, 1_000_000),
        LOGISTICS("MultiTileEntityMassStorageLogistics", 6, 0x00FFFF, 1_000_000),
        BARREL("MultiTileEntityMassStorageBarrel", 4, 0x202020, 0),
        BOX("MultiTileEntityMassStorageBox", 4, 0xFFFFFF, 0);

        private final String originalClass;
        private final int digits;
        private final int digitColor;
        private final int defaultCapacity;

        Kind(String originalClass, int digits, int digitColor, int defaultCapacity) {
            this.originalClass = originalClass;
            this.digits = digits;
            this.digitColor = digitColor;
            this.defaultCapacity = defaultCapacity;
        }

        public String originalClass() {
            return originalClass;
        }

        /** How many digits have room on the front. */
        public int digits() {
            return digits;
        }

        public int digitColor() {
            return digitColor;
        }

        /** Whether the front says 100% once it is full. Small boxes only turn their number red. */
        public boolean showsPercentWhenFull() {
            return this != BOX;
        }
    }

    private final Kind kind;
    private final int capacity;
    private final int flammability;

    public MassStorageBlock(Kind kind, MachineDefinition definition) {
        super(definition);
        this.kind = kind;
        this.capacity = definition.parameters().contains("gt.capacity") ? definition.parameters().getInt("gt.capacity") : kind.defaultCapacity;
        this.flammability = definition.parameters().getInt("gt.flammability");
        registerDefaultState(defaultBlockState().setValue(TAPED, false));
    }

    public Kind kind() {
        return kind;
    }

    public int capacity() {
        return capacity;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(TAPED));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MassStorageBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTMassStorage.MASS_STORAGE_ENTITY.get(),
                (tickLevel, pos, tickState, storage) -> storage.tick());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MassStorageBlockEntity storage) storage.showTape();
    }

    /** Works before the item in the hand does anything, also with an empty hand. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || hit.getDirection() != state.getValue(FACING)
                || !(level.getBlockEntity(pos) instanceof MassStorageBlockEntity storage) || storage.isTaped()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        FrontArea area = FrontArea.at(hit);
        if (area == FrontArea.BORDER) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) storage.click(player, area);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return context.getLevel().getBlockEntity(context.getClickedPos()) instanceof MassStorageBlockEntity storage
                ? storage.useTool(tool, context) : 0;
    }

    /** An explosion takes everything that is not taped. */
    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (level.getBlockEntity(pos) instanceof MassStorageBlockEntity storage) storage.destroyItems();
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MassStorageBlockEntity storage) storage.dropItems();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }
}
