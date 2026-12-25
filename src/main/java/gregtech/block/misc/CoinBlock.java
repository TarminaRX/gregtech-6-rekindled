package gregtech.block.misc;

import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Coins in up to sixteen piles. An empty hand takes one from the pile it points at, and a coin goes on top. */
public final class CoinBlock extends Block implements EntityBlock {
    private static final VoxelShape OUTLINE = box(0, 0, 0, 16, 2, 16);

    public CoinBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.STONE).strength(1, 0)
                .noOcclusion().dynamicShape().noLootTable().pushReaction(PushReaction.BLOCK).isValidSpawn((state, level, pos, type) -> false));
    }

    @Override
    public CoinBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoinBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!(level.getBlockEntity(pos) instanceof CoinBlockEntity coins)) return Shapes.empty();
        VoxelShape shape = Shapes.empty();
        for (int pile = 0; pile < CoinBlockEntity.PILES; pile++) {
            int x = pile / 4 * 4;
            int z = pile % 4 * 4;
            if (coins.pile(pile) > 0) shape = Shapes.or(shape, box(x, 0, z, x + 4, coins.pile(pile), z + 4));
        }
        return shape;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && hit.getDirection() == Direction.UP && level.getBlockEntity(pos) instanceof CoinBlockEntity coins) {
            click(coins, CoinBlockEntity.pileAt(hit.getLocation().x - pos.getX(), hit.getLocation().z - pos.getZ()), player, held);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    static void click(CoinBlockEntity coins, int pile, Player player, ItemStack held) {
        Level level = coins.getLevel();
        BlockPos pos = coins.getBlockPos();
        if (held.isEmpty()) {
            if (coins.pile(pile) > 0 && (player.hasInfiniteMaterials() || player.getInventory().add(coins.stack(1)))) {
                coins.add(pile, -1);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1 + level.random.nextFloat());
            }
        } else if (coins.pile(pile) < CoinBlockEntity.HIGHEST_PILE && ItemStack.isSameItemSameComponents(held, coins.stack(1))) {
            held.consume(1, player);
            coins.add(pile, 1);
        }
        if (coins.total() == 0) level.removeBlock(pos, false);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof CoinBlockEntity coins ? coins.drops() : List.of();
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return level.getBlockEntity(pos) instanceof CoinBlockEntity coins ? coins.stack(1) : GTMiscBlocks.COIN_ITEM.toStack();
    }
}
