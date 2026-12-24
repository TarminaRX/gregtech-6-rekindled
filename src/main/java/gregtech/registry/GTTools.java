package gregtech.registry;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.tool.HardHammerItem;
import gregtech.tool.RockToolRecipe;
import gregtech.tool.ToolAssemblyRecipe;
import gregtech.tool.ToolDrops;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Tools made of a head and a handle, and the ways to craft them. */
public final class GTTools {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /** The form that hammer heads have as an item. */
    public static final MaterialForm HARD_HAMMER_HEAD = MaterialCatalog.get().form("toolHeadHammer");
    public static final DeferredItem<HardHammerItem> HARD_HAMMER = ITEMS.register("hard_hammer", HardHammerItem::new);

    /** Everything that works as a hard hammer, both in recipes and on an anvil. */
    public static final TagKey<Item> HARD_HAMMERS = TagKey.create(Registries.ITEM, GregTech.id("tools/hard_hammer"));

    public static final DeferredHolder<RecipeSerializer<?>, ToolAssemblyRecipe.Serializer> ASSEMBLY_SERIALIZER =
            SERIALIZERS.register("tool_assembly", ToolAssemblyRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>, RockToolRecipe.Serializer> ROCK_TOOL_SERIALIZER =
            SERIALIZERS.register("rock_tool", RockToolRecipe.Serializer::new);

    private GTTools() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        SERIALIZERS.register(modBus);
        // Like the original, the tab shows each kind of tool once and without a material.
        TABS.register("tools", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.tools"))
                .icon(HARD_HAMMER::toStack)
                .displayItems((parameters, output) -> output.accept(HARD_HAMMER))
                .build());
        TABS.register(modBus);
        NeoForge.EVENT_BUS.addListener(ToolDrops::convert);
    }
}
