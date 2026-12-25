package gregtech.item.gadget;

import gregtech.machine.storage.DungeonLoot;
import gregtech.registry.GTGadgets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Holds one stack of a kind of treasure for each time that it names one, as {@code Behavior_Drop_Loot} did. Nobody knows
 * what before it is opened.
 */
public final class LootBagItem extends Item {
    /** The tables that bags name, and the kinds of treasure of the original that they stand for. */
    private static final Map<String, String> OLD_NAMES = Map.of("bag/saplings", "gt.saplings", "bag/seeds", "gt.seeds", "bag/gems", "gt.gems",
            "bag/flawless_gems", "gt.flawless", "bag/misc", "gt.misc");
    private final Supplier<List<ItemStack>> examples;
    private final List<ResourceLocation> tables;

    /** @param examples see {@link #examples()}, with an empty stack for what does not exist */
    public LootBagItem(Supplier<List<ItemStack>> examples, ResourceLocation... tables) {
        super(new Properties());
        this.examples = examples;
        this.tables = List.of(tables);
    }

    /** What the original shows in the recipe viewer instead of the real loot, or nothing if some of that does not exist. */
    public List<ItemStack> examples() {
        List<ItemStack> all = examples.get();
        return all.stream().anyMatch(ItemStack::isEmpty) ? List.of() : all;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.PASS;
        Vec3 place = Vec3.atCenterOf(context.getClickedPos().relative(context.getClickedFace()));
        ItemStack bag = context.getItemInHand();
        bag.consume(1, context.getPlayer());
        roll(level).forEach(stack -> level.addFreshEntity(dropped(level, place, stack)));
        level.playSound(null, BlockPos.containing(place), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1, 1);
        return InteractionResult.SUCCESS;
    }

    /** What is in one bag this time. */
    public List<ItemStack> roll(ServerLevel level) {
        return tables.stream().map(table -> DungeonLoot.rollOne(level, BlockPos.ZERO, kindOf(table))).filter(stack -> !stack.isEmpty()).toList();
    }

    /** The kind of treasure of the original that a table of a bag stands for, or the table itself. */
    static ResourceKey<LootTable> kindOf(ResourceLocation table) {
        String oldName = OLD_NAMES.get(table.getPath());
        DungeonLoot.Kind kind = oldName == null ? null : DungeonLoot.byOldName().get(oldName);
        return kind != null ? kind.table() : ResourceKey.create(Registries.LOOT_TABLE, table);
    }

    private static ItemEntity dropped(ServerLevel level, Vec3 place, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, place.x, place.y, place.z, stack);
        item.setDefaultPickUpDelay();
        return item;
    }

    @Override
    public void appendHoverText(ItemStack bag, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GTGadgets.addDescription(this, lines);
        lines.add(Component.translatable("tooltip.gregtech.gadget.open_loot").withStyle(ChatFormatting.GRAY));
    }
}
