package gregtech.drink;

import gregtech.drink.Drinks.Container;
import gregtech.fluid.FluidContainers;
import gregtech.fluid.world.WorldFluidBlock;
import gregtech.registry.GTFluids;
import gregtech.registry.GTWoodenBuckets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.List;
import java.util.Optional;

/**
 * A bucket of wood with hoops of some metal, empty or full. It scoops up waters and milk, and only clean water can be
 * poured out again. Lava goes in as well, but that is the end of both.
 */
public final class WoodenBucketItem extends Item {
    private final Container bucket;

    public WoodenBucketItem(Container bucket) {
        super(new Properties().stacksTo(1));
        this.bucket = bucket;
    }

    public Container bucket() {
        return bucket;
    }

    private boolean isEmptyOne() {
        return bucket.id() % GTWoodenBuckets.VARIANTS == 0;
    }

    private ItemStack emptied() {
        return GTWoodenBuckets.byId().get(bucket.id() - bucket.id() % GTWoodenBuckets.VARIANTS).toStack();
    }

    /** Water that is too dirty or too salty to be placed. Whoever sneaks throws it away. */
    private boolean isSpoiledWater() {
        int variant = bucket.id() % GTWoodenBuckets.VARIANTS;
        return variant == GTWoodenBuckets.SEA_WATER || variant == GTWoodenBuckets.DIRTY_WATER;
    }

    private boolean holdsWater() {
        return bucket.id() % GTWoodenBuckets.VARIANTS == GTWoodenBuckets.WATER;
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return !isEmptyOne();
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return isEmptyOne() ? ItemStack.EMPTY : emptied();
    }

    /** Goes before what the block does by itself. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (level.isClientSide || player == null || isEmptyOne()) return InteractionResult.PASS;
        if (isSpoiledWater()) {
            if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        } else {
            FluidStack fluid = FluidContainers.contentsOf(stack);
            BlockState cauldron = level.getBlockState(context.getClickedPos());
            boolean hasSpace = cauldron.is(Blocks.CAULDRON) || cauldron.is(Blocks.WATER_CAULDRON)
                    && cauldron.getValue(LayeredCauldronBlock.LEVEL) < LayeredCauldronBlock.MAX_FILL_LEVEL;
            if (!hasSpace || !GTFluids.is(fluid.getFluid(), "WATER")) return InteractionResult.PASS;
            level.setBlockAndUpdate(context.getClickedPos(),
                    Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL));
            level.playSound(null, context.getClickedPos(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1, 1);
        }
        player.setItemInHand(context.getHand(), emptied());
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isEmptyOne() && !holdsWater()) return InteractionResultHolder.pass(stack);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, isEmptyOne() ? ClipContext.Fluid.SOURCE_ONLY : ClipContext.Fluid.NONE);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
        BlockPos next = hit.getBlockPos().relative(hit.getDirection());
        if (!level.mayInteract(player, hit.getBlockPos()) || !player.mayUseItemAt(next, hit.getDirection(), stack)) return InteractionResultHolder.fail(stack);
        if (isEmptyOne()) {
            return scoop(level, hit.getBlockPos(), player, stack).map(full -> InteractionResultHolder.sidedSuccess(full, level.isClientSide))
                    .orElseGet(() -> InteractionResultHolder.pass(stack));
        }
        BlockState clicked = level.getBlockState(hit.getBlockPos());
        boolean goesInside = clicked.getBlock() instanceof LiquidBlockContainer container
                && container.canPlaceLiquid(player, level, hit.getBlockPos(), clicked, Fluids.WATER);
        if (!waterBucket().emptyContents(player, level, goesInside ? hit.getBlockPos() : next, hit, stack)) return InteractionResultHolder.fail(stack);
        return InteractionResultHolder.sidedSuccess(player.hasInfiniteMaterials() ? stack : emptied(), level.isClientSide);
    }

    private static BucketItem waterBucket() {
        return (BucketItem) Items.WATER_BUCKET;
    }

    /**
     * Fills an empty one with what lies in the world.
     *
     * @param player null for a dispenser
     * @return the full one, or empty if nothing happened. Lava leaves nothing of a player's bucket
     */
    private static Optional<ItemStack> scoop(Level level, BlockPos pos, Player player, ItemStack empty) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof WorldFluidBlock block) {
            FluidStack contents = block.contents(state);
            Optional<ItemStack> full = FluidContainers.fill(empty, contents).map(FluidContainers.Filled::container);
            if (full.isEmpty() || level.isClientSide) return full;
            if (!block.isEndless()) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1, 1);
            return full;
        }
        FluidState fluid = state.getFluidState();
        if (!fluid.isSource() || !(state.getBlock() instanceof BucketPickup source)) return Optional.empty();
        boolean isLava = fluid.is(Fluids.LAVA);
        if (!isLava && !fluid.is(Fluids.WATER) || isLava && player == null) return Optional.empty();
        if (source.pickupBlock(player, level, pos, state).isEmpty()) return Optional.empty();
        if (!level.isClientSide) {
            level.playSound(null, pos, isLava ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1, 1);
        }
        if (player != null && player.hasInfiniteMaterials()) return Optional.of(empty);
        return isLava ? Optional.of(ItemStack.EMPTY)
                : FluidContainers.fill(empty, new FluidStack(Fluids.WATER, FluidType.BUCKET_VOLUME)).map(FluidContainers.Filled::container);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!isEmptyOne() || target.isBaby() || !(target instanceof Cow || target instanceof Goat)) return InteractionResult.PASS;
        Level level = player.level();
        if (!level.isClientSide) {
            FluidContainers.fill(stack, new FluidStack(GTFluids.get("milk"), FluidType.BUCKET_VOLUME))
                    .ifPresent(milk -> player.setItemInHand(hand, milk.container()));
            level.playSound(null, target.blockPosition(), SoundEvents.COW_MILK, SoundSource.PLAYERS, 1, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Dispensers scoop and pour as well, but throw out all that they cannot do anything with. */
    public void registerDispensing() {
        DispenserBlock.registerBehavior(this, new DefaultDispenseItemBehavior() {
            @Override
            protected ItemStack execute(BlockSource source, ItemStack stack) {
                Direction side = source.state().getValue(DispenserBlock.FACING);
                BlockPos front = source.pos().relative(side);
                if (isEmptyOne()) {
                    boolean isLava = source.level().getFluidState(front).is(Fluids.LAVA);
                    return isLava ? stack : scoop(source.level(), front, null, stack).orElseGet(() -> super.execute(source, stack));
                }
                if (holdsWater() && waterBucket().emptyContents(null, source.level(), front, null, stack)) return emptied();
                return super.execute(source, stack);
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.wooden_bucket." + GTWoodenBuckets.contentName(bucket)).withStyle(ChatFormatting.GRAY));
    }
}
