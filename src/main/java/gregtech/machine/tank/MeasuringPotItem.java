package gregtech.machine.tank;

import gregtech.fluid.world.WorldFluidBlock;
import gregtech.registry.GTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

import java.util.List;

/** A measuring pot in the hand. It scoops up water and lava, waters cauldrons, and is only placed while sneaking. */
public final class MeasuringPotItem extends BlockItem {
    /** Rivers never run dry, down to this far below their surface. */
    private static final int RIVER_DEPTH = 15;

    private final MeasuringPotBlock block;

    public MeasuringPotItem(MeasuringPotBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    public static IFluidHandlerItem fluidAccess(ItemStack stack) {
        MeasuringPotBlock block = ((MeasuringPotItem) stack.getItem()).block;
        // It can hold more than the limit if that was lowered later.
        int capacity = Math.max(fluidIn(stack).getAmount(), stack.getOrDefault(GTDataComponents.FILL_LIMIT, block.capacity()));
        return new FluidHandlerItemStack(GTDataComponents.STORED_FLUID, stack, capacity) {
            @Override
            public boolean canFillFluidType(FluidStack fluid) {
                return block.allows(fluid);
            }

            @Override
            protected void setContainerToEmpty() {
                container.remove(componentType);
            }
        };
    }

    private static FluidStack fluidIn(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.STORED_FLUID, SimpleFluidContent.EMPTY).copy();
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return stack.has(GTDataComponents.STORED_FLUID) ? 1 : super.getMaxStackSize(stack);
    }

    /** Goes before a cauldron's own reaction, which would not know what to do with a pot. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        FluidStack fluid = fluidIn(stack);
        if (level.isClientSide || stack.getCount() != 1 || !fluid.is(Fluids.WATER)) return InteractionResult.PASS;
        int used = CauldronFilling.fill(level, context.getClickedPos(), fluid.getAmount());
        if (used <= 0) return InteractionResult.PASS;
        fluidAccess(stack).drain(used, FluidAction.EXECUTE);
        level.playSound(null, context.getClickedPos(), SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 1, 1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        boolean sneaks = context.getPlayer() == null || context.getPlayer().isShiftKeyDown();
        return sneaks ? super.useOn(context) : InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (stack.getCount() != 1 || hit.getType() != HitResult.Type.BLOCK || !level.mayInteract(player, hit.getBlockPos())) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.getBlockState(hit.getBlockPos()).getBlock() instanceof WorldFluidBlock block) {
            if (!level.isClientSide) scoop(stack, level, hit.getBlockPos(), block);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        FluidState source = level.getFluidState(hit.getBlockPos());
        boolean isScoopable = source.isSource() && (source.is(Fluids.WATER) || source.is(Fluids.LAVA));
        if (!isScoopable) return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) scoop(stack, level, hit.getBlockPos(), source.getType());
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Fluids of the original: natural waters give as much as fits, and of oil it is all or nothing. */
    private static void scoop(ItemStack stack, Level level, BlockPos pos, WorldFluidBlock block) {
        FluidStack content = block.contents(level.getBlockState(pos));
        IFluidHandlerItem tank = fluidAccess(stack);
        if (block.isEndless()) {
            tank.fill(content, FluidAction.EXECUTE);
        } else if (tank.fill(content, FluidAction.SIMULATE) == content.getAmount()) {
            tank.fill(content, FluidAction.EXECUTE);
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()); // Removing a fluid would leave it there.
        }
    }

    /** Anything but a river gives a whole bucket or nothing. */
    private static void scoop(ItemStack stack, Level level, BlockPos pos, Fluid fluid) {
        FluidStack bucket = new FluidStack(fluid, FluidType.BUCKET_VOLUME);
        IFluidHandlerItem tank = fluidAccess(stack);
        if (fluid == Fluids.WATER && isRiver(level, pos)) {
            tank.fill(bucket, FluidAction.EXECUTE);
        } else if (level.getBlockState(pos).is(fluid == Fluids.WATER ? Blocks.WATER : Blocks.LAVA)
                && tank.fill(bucket, FluidAction.SIMULATE) == FluidType.BUCKET_VOLUME) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()); // Removing a fluid would leave it there.
            tank.fill(bucket, FluidAction.EXECUTE);
        }
    }

    @SuppressWarnings("deprecation") // Its replacement needs a server level or a chunk generator.
    private static boolean isRiver(Level level, BlockPos pos) {
        int surface = level.getSeaLevel() - 1;
        return level.getBiome(pos).is(BiomeTags.IS_RIVER) && pos.getY() <= surface && pos.getY() >= surface - RIVER_DEPTH;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        FluidStack fluid = fluidIn(stack);
        lines.add(LargeTank.describe(fluid, fluid.getAmount(), stack.getOrDefault(GTDataComponents.FILL_LIMIT, block.capacity()))
                .copy().withStyle(ChatFormatting.AQUA));
        lines.add(BarrelItem.line("heat_proof", ChatFormatting.GOLD, block.maximumTemperature()));
        lines.add(BarrelItem.line("liquid_proof", ChatFormatting.GOLD));
        BarrelItem.addLimits(lines, block.limits());
        lines.add(BarrelItem.line("limit", ChatFormatting.AQUA));
    }
}
