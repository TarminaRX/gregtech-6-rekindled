package gregtech.block.misc;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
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

/** A stack of ingots, plates or scrap on the ground. A click with the same adds to it, any other takes one. */
public final class LaidItemsBlock extends Block implements EntityBlock {
    private static final int HIGHEST_TOWER = 255;

    private final LaidKind kind;

    public LaidItemsBlock(LaidKind kind) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.STONE).strength(0.25F, 0)
                .noOcclusion().dynamicShape().noLootTable().pushReaction(PushReaction.BLOCK).isValidSpawn((state, level, pos, type) -> false));
        this.kind = kind;
    }

    public LaidKind kind() {
        return kind;
    }

    @Override
    public LaidItemsBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LaidItemsBlockEntity(pos, state);
    }

    private static ItemStack stackAt(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof LaidItemsBlockEntity laid ? laid.stack() : ItemStack.EMPTY;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return box(0, 0, 0, 16, Math.max(1, kind.height(stackAt(level, pos).getCount())), 16);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int height = kind.solidHeight(stackAt(level, pos).getCount());
        return height == 0 ? Shapes.empty() : box(0, 0, 0, 16, height, 16);
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    // Adding and taking

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && hand == InteractionHand.MAIN_HAND) click(level, pos, player, held);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    static void click(Level level, BlockPos pos, Player player, ItemStack held) {
        if (!(level.getBlockEntity(pos) instanceof LaidItemsBlockEntity laid) || laid.stack().isEmpty()) {
            level.removeBlock(pos, false);
            return;
        }
        ItemStack stack = laid.stack();
        if (ItemStack.isSameItemSameComponents(held, stack)) {
            int added = Math.min(held.getCount(), LaidKind.MOST - stack.getCount());
            if (added <= 0) return;
            held.shrink(added);
            laid.setStack(stack.copyWithCount(stack.getCount() + added));
            playCollect(level, pos);
            return;
        }
        BlockPos top = topOf(level, pos, stack);
        LaidItemsBlockEntity highest = (LaidItemsBlockEntity) level.getBlockEntity(top);
        int left = highest.stack().getCount() - 1;
        if (left > 0) highest.setStack(highest.stack().copyWithCount(left));
        else level.removeBlock(top, false);
        playCollect(level, top);
        ItemStack taken = stack.copyWithCount(1);
        if (!player.getInventory().add(taken)) popResource(level, pos, taken);
    }

    /** Several stacks of the same on top of each other shrink from above. */
    private static BlockPos topOf(Level level, BlockPos pos, ItemStack stack) {
        BlockPos top = pos;
        for (int height = 1; height < HIGHEST_TOWER; height++) {
            if (!ItemStack.isSameItemSameComponents(stack, stackAt(level, pos.above(height)))) break;
            top = pos.above(height);
        }
        return top;
    }

    private static void playCollect(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1 + level.random.nextFloat());
    }

    // Leaving

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof LaidItemsBlockEntity laid && !laid.stack().isEmpty()
                ? List.of(laid.stack().copy()) : List.of();
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = stackAt(level, pos);
        return stack.isEmpty() ? stack : stack.copyWithCount(1);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return !(entity instanceof EnderDragon);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
