package gregtech.machine.handwork;

import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.CoverLimits;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What all blocks for work by hand have in common: numbers from the exported data, and a click that never opens a screen. */
public abstract class HandworkBlock extends Block implements EntityBlock, ToolTarget, CoverLimits {
    private static final int LIGHT_BLOCKED = 3;

    private final MachineDefinition definition;
    private final Material material;
    private final int color;
    private final int flammability;

    protected HandworkBlock(MachineDefinition definition) {
        super(propertiesOf(definition));
        this.definition = definition;
        this.material = MaterialCatalog.get().material(definition.parameters().getString("gt.material"));
        this.color = definition.parameters().getInt("gt.color");
        this.flammability = definition.parameters().getInt("gt.flammability");
    }

    private static Properties propertiesOf(MachineDefinition definition) {
        boolean isWooden = isMinedWithAxe(definition);
        Properties properties = BlockBehaviour.Properties.of()
                .mapColor(isWooden ? MapColor.WOOD : MapColor.STONE)
                .sound(isWooden ? SoundType.WOOD : SoundType.STONE)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .noOcclusion()
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                // Pistons cannot move anything with a block entity.
                .pushReaction(PushReaction.BLOCK);
        // Most of them are blocks of a kind that comes off by hand. Only the mold for coins is made like a block of iron.
        return definition.originalBlock().contains(".iron.") ? properties.requiresCorrectToolForDrops() : properties;
    }

    private static boolean isMinedWithAxe(MachineDefinition definition) {
        return definition.harvestTool().equals("axe");
    }

    public final MachineDefinition definition() {
        return definition;
    }

    public final boolean isMinedWithAxe() {
        return isMinedWithAxe(definition);
    }

    /** The colour of the material as RGB. */
    public final int color() {
        return color;
    }

    /** From this many Kelvin on, a fluid is too hot for it. */
    final long meltingPoint() {
        return material.meltingPoint();
    }

    /** What its tooltip says between the recipes and the tools, below {@code tooltip.gregtech.handwork.} */
    public abstract List<Component> description();

    protected abstract VoxelShape shape(BlockState state);

    /** What a click with the main hand does. Called on the server only. */
    protected abstract void click(Level level, BlockPos pos, Hand hand, BlockHitResult hit);

    /** Whether a click on that side is one on this block, or only one with the held item. */
    protected boolean reactsTo(BlockState state, ItemStack held, Direction side) {
        return true;
    }

    /** What only the player who clicks hears. */
    protected void playClickSound(Level level, BlockPos pos, BlockState state, BlockHitResult hit) {}

    @Override
    protected final ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                                    InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !reactsTo(state, held, hit.getDirection())) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) playClickSound(level, pos, state, hit);
        else click(level, pos, new Hand(player), hit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Whether a click hit the corner of the top where the original has a symbol that opens the recipe viewer. */
    protected static boolean hitsSymbol(BlockPos pos, BlockHitResult hit, double sizeInX, double sizeInZ) {
        Vec3 location = locationIn(pos, hit);
        return hit.getDirection() == Direction.UP && location.x <= sizeInX / 16 && location.z <= sizeInZ / 16;
    }

    protected static Vec3 locationIn(BlockPos pos, BlockHitResult hit) {
        return hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
    }

    /** The ticker of a block entity that only does something on the server. */
    @SuppressWarnings("unchecked") // The types are the same, which the compiler cannot know.
    protected static <E extends BlockEntity, T extends BlockEntity> @Nullable BlockEntityTicker<T> serverTicker(
            Level level, BlockEntityType<T> actual, BlockEntityType<E> expected, BlockEntityTicker<? super E> ticker) {
        return !level.isClientSide && actual == expected ? (BlockEntityTicker<T>) ticker : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return LIGHT_BLOCKED;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof HandworkBlockEntity work) work.dropContents();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
