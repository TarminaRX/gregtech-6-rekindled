package gregtech.registry;

import gregtech.GregTech;
import gregtech.recipe.UnmirroredRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Tags with a number from 0 to 24. One of them in a machine chooses between recipes that need the same things otherwise,
 * and stays there.
 */
public final class GTSelectorTags {
    private static final String ORIGINAL_ID = "gregapi:gt.integrated_circuit";
    private static final int COUNT = 25;
    /** All of them have the same name. */
    public static final String NAME_KEY = "item.gregtech.selector_tag";
    public static final String TOOLTIP_KEY = NAME_KEY + ".configuration";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, GregTech.MOD_ID);

    private static final List<DeferredItem<Item>> ALL = IntStream.range(0, COUNT)
            .mapToObj(number -> ITEMS.<Item>register("selector_tag/" + number, () -> new SelectorTag(number))).toList();

    /** For recipes where the side of a tool matters, as it does for these. */
    public static final DeferredHolder<RecipeSerializer<?>, UnmirroredRecipe.Serializer> UNMIRRORED_SERIALIZER =
            SERIALIZERS.register("unmirrored_shaped", UnmirroredRecipe.Serializer::new);

    private GTSelectorTags() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        SERIALIZERS.register(modBus);
        modBus.addListener(GTSelectorTags::addToCreativeTab);
    }

    /** In the order of their numbers, starting with 0. */
    public static List<DeferredItem<Item>> all() {
        return ALL;
    }

    /** The item that an item of the original became, or empty if it is none of these. */
    public static Optional<Item> findOriginal(String item, int damage) {
        return item.equals(ORIGINAL_ID) && damage < COUNT ? Optional.of(ALL.get(damage).get()) : Optional.empty();
    }

    /** As in the original, only the one with a 0. The others are a screwdriver away. */
    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("technology"))) event.accept(ALL.getFirst());
    }

    private static final class SelectorTag extends Item {
        private final int number;

        private SelectorTag(int number) {
            super(new Properties());
            this.number = number;
        }

        @Override
        public String getDescriptionId() {
            return NAME_KEY;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(TOOLTIP_KEY, number).withStyle(ChatFormatting.GRAY));
        }
    }
}
