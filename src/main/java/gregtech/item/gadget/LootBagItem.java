package gregtech.item.gadget;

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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Supplier;

/** Holds something of a loot table for each time that it names one. Nobody knows what before it is opened. */
public final class LootBagItem extends Item {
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
        LootParams nothing = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
        return tables.stream().flatMap(table -> level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, table))
                .getRandomItems(nothing).stream()).toList();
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
