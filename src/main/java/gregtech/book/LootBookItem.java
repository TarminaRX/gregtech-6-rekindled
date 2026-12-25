package gregtech.book;

import gregtech.registry.GTBooks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A dusty book that turns into a random one of a kind of treasure when it is used on a block, as the original's
 * {@code Behavior_Drop_Loot} does. What comes out lies in front of the side that was clicked.
 */
public final class LootBookItem extends Item {
    public static final String TOOLTIP = "item.gregtech.loot.tooltip";

    private final ResourceKey<LootTable> loot;
    private final List<Integer> examples;

    /** @param examples the books that the original's recipe viewer shows for it, by their damage values */
    public LootBookItem(ResourceKey<LootTable> loot, List<Integer> examples) {
        super(new Properties());
        this.loot = loot;
        this.examples = List.copyOf(examples);
    }

    /** What an unboxinator shows when there is no world to draw from. */
    public List<ItemStack> examples() {
        return examples.stream().map(id -> new ItemStack(GTBooks.get(id))).toList();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        ItemStack found = roll(level, Vec3.atCenterOf(pos));
        // Until the treasure exists, the book stays as it is.
        if (found.isEmpty()) return InteractionResult.FAIL;
        context.getItemInHand().consume(1, context.getPlayer());
        level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, found));
        if (context.getPlayer() != null) {
            level.playSound(null, context.getPlayer().blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1, 1);
        }
        return InteractionResult.CONSUME;
    }

    /** One thing of a whole chest, like the original's {@code ChestGenHooks.getOneItem}. Empty while there is no such treasure. */
    public ItemStack roll(ServerLevel level, Vec3 origin) {
        LootTable table = level.getServer().reloadableRegistries().getLootTable(loot);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, origin).create(LootContextParamSets.CHEST);
        List<ItemStack> items = new ArrayList<>(table.getRandomItems(params, level.random));
        items.removeIf(ItemStack::isEmpty);
        return items.isEmpty() ? ItemStack.EMPTY : items.get(level.random.nextInt(items.size()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(TOOLTIP).withStyle(ChatFormatting.GRAY));
    }
}
