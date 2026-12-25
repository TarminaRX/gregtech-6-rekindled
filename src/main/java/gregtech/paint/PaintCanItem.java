package gregtech.paint;

import gregtech.machine.extender.ExtenderBlockEntity;
import gregtech.mixin.CollarInvoker;
import gregtech.pipe.item.ItemPipeBlock;
import gregtech.registry.GTBuildingBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A can that paints blocks and animals, or one that takes paint off blocks. An empty can is left in the end.
 *
 * <p>As with cans of foam, a full one just has no number on it.
 */
public final class PaintCanItem extends Item {
    /** All in tenths of a block. */
    public static final int PAINT = 5120;
    public static final int REMOVER = 2560;
    static final int BLOCK = 10;
    static final int ANIMAL = 50;

    private final @Nullable DyeColor color;

    /** @param color null if it removes paint */
    public PaintCanItem(@Nullable DyeColor color) {
        super(new Properties());
        this.color = color;
    }

    private int left(ItemStack can) {
        return can.getOrDefault(GTBuildingBlocks.SPRAY_LEFT, color == null ? REMOVER : PAINT);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack can, UseOnContext context) {
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        if (context.getLevel().isClientSide || player == null || can.getCount() != 1 || !player.mayUseItemAt(pos, context.getClickedFace(), can)) return InteractionResult.PASS;
        if (!spray(context.getLevel(), pos, context.getClickedFace())) return InteractionResult.PASS;
        use(can, player, context.getHand(), BLOCK);
        return InteractionResult.SUCCESS;
    }

    private boolean spray(Level level, BlockPos pos, Direction side) {
        if (color != null) return ColoredBlocks.paint(level, pos, color) || Painting.paint(level, pos, color);
        // Only the remover goes through extenders, as in the original.
        BlockPos target = level.getBlockEntity(pos) instanceof ExtenderBlockEntity extender ? behind(level, extender, side) : pos;
        return target != null && (ColoredBlocks.strip(level, target) || Painting.strip(level, target));
    }

    /** Where an extender leads to, or null if there is nothing. */
    private static @Nullable BlockPos behind(Level level, ExtenderBlockEntity extender, Direction side) {
        Direction direction = extender.targetOf(side);
        BlockPos target = direction == null ? null : extender.getBlockPos().relative(direction);
        if (extender.modes().relaysEverything()) return target == null || level.getBlockEntity(target) instanceof ExtenderBlockEntity ? null : target;
        boolean leadsToPipe = extender.modes().relaysItems() && target != null && level.getBlockState(target).getBlock() instanceof ItemPipeBlock;
        return leadsToPipe ? target : extender.getBlockPos();
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack can, Player player, LivingEntity animal, InteractionHand hand) {
        if (color == null || can.getCount() != 1 || !colorAnimal(animal, color)) return InteractionResult.PASS;
        if (!player.level().isClientSide) use(can, player, hand, ANIMAL);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    /** The wool of sheep and the collars of tame wolves. Cats had none in the original. */
    private static boolean colorAnimal(LivingEntity animal, DyeColor color) {
        switch (animal) {
            case Sheep sheep when !sheep.isSheared() && sheep.getColor() != color -> sheep.setColor(color);
            case Wolf wolf when wolf.isTame() && wolf.getCollarColor() != color -> ((CollarInvoker) wolf).gregtech$setCollarColor(color);
            case Cat cat when cat.isTame() && cat.getCollarColor() != color -> ((CollarInvoker) cat).gregtech$setCollarColor(color);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void use(ItemStack can, Player player, InteractionHand hand, int amount) {
        if (player.hasInfiniteMaterials()) return;
        int left = left(can) - amount;
        if (left > 0) can.set(GTBuildingBlocks.SPRAY_LEFT, left);
        else player.setItemInHand(hand, GTBuildingBlocks.EMPTY_CAN.toStack());
    }

    @Override
    public void appendHoverText(ItemStack can, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        boolean isUsed = can.has(GTBuildingBlocks.SPRAY_LEFT);
        lines.add(Component.translatable("tooltip.gregtech.spray_can." + (isUsed ? "used" : "full")).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.gregtech.spray_can.left", left(can) / BLOCK + "." + left(can) % BLOCK).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.gregtech.spray_can.unstackable").withStyle(ChatFormatting.GRAY));
    }
}
