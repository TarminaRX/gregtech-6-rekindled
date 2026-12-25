package gregtech.registry;

import gregtech.GregTech;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Things shaped from clay and hardened in a furnace.
 *
 * <p>What the bowl and the juicer of clay become are blocks, see {@link GTHandwork}.
 */
public final class GTClayware {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);

    public static final DeferredItem<Item> CLAY_BOWL = ITEMS.register("clay_bowl", RawClay::new);
    public static final DeferredItem<Item> CERAMIC_BOWL =
            DeferredItem.createItem(GregTech.id("ceramic_bowl"));

    private static final Map<String, DeferredItem<Item>> BY_ORIGINAL_ID = Map.of(
            "gregtech:gt.multiitem.randomtools:994", GTHandwork.CLAY_JUICER,
            "gregtech:gt.multitileentity:32722", DeferredItem.createItem(GTHandwork.JUICER.getId()),
            "gregtech:gt.multiitem.randomtools:995", CLAY_BOWL,
            "gregtech:gt.multitileentity:32706", CERAMIC_BOWL);

    private GTClayware() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(GTClayware::addToCreativeTab);
    }

    /** The item that an item of the original became, or empty if it is none of these. */
    public static Optional<Item> findOriginal(String item, int damage) {
        return Optional.ofNullable(BY_ORIGINAL_ID.get(item + ":" + damage)).map(DeferredItem::get);
    }

    /** All of them, by their name and damage value in the original. */
    static Map<String, DeferredItem<Item>> byOriginalId() {
        return BY_ORIGINAL_ID;
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) return;
        event.accept(CLAY_BOWL);
    }

    /** Clay that still has to be hardened. */
    static final class RawClay extends Item {
        RawClay() {
            super(new Properties());
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        }
    }
}
