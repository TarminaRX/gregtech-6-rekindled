package gregtech.machine.tank.small;

import gregtech.drink.Drinking;
import gregtech.drink.Drinks;
import gregtech.machine.tank.LargeTank;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTFluids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

import java.util.List;

/** A cup, jug, thermos can or gas cylinder in the hand. Only those who sneak put it down. Everyone else drinks from it. */
public final class SmallContainerItem extends BlockItem {
    /** What it takes to raise the water in a cauldron by one, two or three levels. */
    private static final int[] CAULDRON_LEVELS = {0, 334, 667, 1000};
    private final SmallContainerBlock block;

    public SmallContainerItem(SmallContainerBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    /** Only a single one can be filled or emptied. */
    public static IFluidHandlerItem fluidAccess(ItemStack stack) {
        SmallContainerBlock block = ((SmallContainerItem) stack.getItem()).block;
        // It can hold more than the limit if that was lowered later.
        int capacity = Math.max(fluidIn(stack).getAmount(), limitOf(stack));
        return new FluidHandlerItemStack(GTDataComponents.STORED_FLUID, stack, capacity) {
            @Override
            public boolean canFillFluidType(FluidStack fluid) {
                return block.allows(fluid);
            }

            /** So that it stacks with new ones. */
            @Override
            protected void setContainerToEmpty() {
                container.remove(componentType);
            }
        };
    }

    public static FluidStack fluidIn(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.STORED_FLUID, SimpleFluidContent.EMPTY).copy();
    }

    private static int limitOf(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.FILL_LIMIT, ((SmallContainerItem) stack.getItem()).block.capacity());
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return stack.has(GTDataComponents.STORED_FLUID) ? 1 : super.getMaxStackSize(stack);
    }

    /** Goes before a cauldron's own reaction, which would not know what to do with a jug. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        FluidStack fluid = fluidIn(stack);
        if (level.isClientSide || !block.kind().isForScooping() || stack.getCount() != 1 || !GTFluids.is(fluid.getFluid(), "WATER")) return InteractionResult.PASS;
        BlockPos pos = context.getClickedPos();
        BlockState cauldron = level.getBlockState(pos);
        boolean hasWater = cauldron.is(Blocks.WATER_CAULDRON);
        if (!hasWater && !cauldron.is(Blocks.CAULDRON)) return InteractionResult.PASS;
        int present = hasWater ? cauldron.getValue(LayeredCauldronBlock.LEVEL) : 0;
        int added = LayeredCauldronBlock.MAX_FILL_LEVEL - present;
        while (added > 0 && fluid.getAmount() < CAULDRON_LEVELS[added]) added--;
        if (added == 0) return InteractionResult.PASS;
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, present + added));
        fluidAccess(stack).drain(CAULDRON_LEVELS[added], FluidAction.EXECUTE);
        level.playSound(null, pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 1, 1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        boolean sneaks = context.getPlayer() == null || context.getPlayer().isSecondaryUseActive();
        return sneaks ? super.useOn(context) : InteractionResult.PASS;
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        return block.kind().fitsBetweenFeet() || super.canPlace(context, state);
    }

    /** Whoever looks at water does not drink. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (block.kind().isForScooping() && stack.getCount() == 1) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.BLOCK && level.mayInteract(player, hit.getBlockPos())
                    && Scooping.isPossible(level.getBlockState(hit.getBlockPos()))) {
                if (!level.isClientSide) Scooping.scoop(fluidAccess(stack), level, hit.getBlockPos());
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
        }
        return block.kind().isForDrinks() ? Drinking.start(level, player, hand) : InteractionResultHolder.pass(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return block.kind().isForDrinks() ? Drinking.ticks(stack) : 0;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return block.kind().isForDrinks() ? Drinking.animation(stack) : UseAnim.NONE;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        return block.kind().isForDrinks() ? Drinking.finish(stack, entity) : stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FluidStack fluid = fluidIn(stack);
        lines.add(LargeTank.describe(fluid, fluid.getAmount(), limitOf(stack)).copy().withStyle(ChatFormatting.AQUA));
        if (block.kind().isForDrinks()) Drinks.gulpOf(fluid).ifPresent(drink -> drink.describe(lines));
        lines.add(line("heat_proof", ChatFormatting.GOLD, block.maximumTemperature()));
        block.strengths().forEach(strength -> lines.add(line(strength, ChatFormatting.GOLD)));
        if (block.kind().hasLimit()) lines.add(line("limit", ChatFormatting.AQUA));
    }

    static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.tank." + key, values).withStyle(color);
    }
}
