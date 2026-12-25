package gregtech.block.mortar;

import gregtech.recipe.MortarRecipes;
import gregtech.recipe.viewer.RecipeViewerLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A bowl with a pestle. Clicking it with an item grinds one piece. It holds nothing, so automation cannot use it. */
public final class MortarBlock extends Block {
    private static final VoxelShape OUTLINE = box(2, 0, 2, 14, 6, 14);
    /** Things can fall into the bowl. The pestle does not stop them. */
    private static final VoxelShape HOLLOW = Shapes.or(
            box(2, 0, 2, 14, 1, 14),
            box(2, 0, 2, 4, 6, 14), box(12, 0, 2, 14, 6, 14),
            box(2, 0, 2, 14, 6, 4), box(2, 0, 12, 14, 6, 14));
    /** The corner of the top where the original has a symbol that opens the recipe viewer. */
    private static final double SYMBOL_SIZE = 4 / 16.0;
    private static final int LIGHT_BLOCKED = 3;

    private final MortarType type;

    public MortarBlock(MortarType type) {
        super(propertiesOf(type));
        this.type = type;
    }

    private static Properties propertiesOf(MortarType type) {
        CompoundTag parameters = type.definition().parameters();
        return BlockBehaviour.Properties.of()
                .strength(parameters.getFloat("gt.hardness"), parameters.getFloat("gt.resistance"))
                .sound(SoundType.STONE)
                .noOcclusion();
    }

    public MortarType type() {
        return type;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HOLLOW;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return LIGHT_BLOCKED;
    }

    /** Never lets the held item do anything of its own, even if there is nothing to grind. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide && hitsSymbol(pos, hit)) RecipeViewerLinks.open(MortarRecipes.MORTAR.settings().name());
        // The original turns away machines that pretend to be players.
        if (!level.isClientSide && !player.isFakePlayer() && !hitsSymbol(pos, hit)) {
            new MortarGrinding(player, pos).grind(held);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean hitsSymbol(BlockPos pos, BlockHitResult hit) {
        Vec3 location = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        return hit.getDirection() == Direction.UP && location.x <= SYMBOL_SIZE && location.z <= SYMBOL_SIZE;
    }
}
