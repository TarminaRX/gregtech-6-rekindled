package gregtech.registry;

import gregtech.GregTech;
import gregtech.recipe.ExactShapedRecipe;
import gregtech.recipe.pieces.PieceRecipe;
import gregtech.tool.AxeItem;
import gregtech.tool.BladeItem;
import gregtech.tool.ChiselItem;
import gregtech.tool.CrowbarItem;
import gregtech.tool.Felling;
import gregtech.tool.HardHammerItem;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.PlungerItem;
import gregtech.tool.RockToolRecipe;
import gregtech.tool.SawItem;
import gregtech.tool.ScissorsItem;
import gregtech.tool.ThermometerItem;
import gregtech.tool.ToolAssemblyRecipe;
import gregtech.tool.ToolCombat;
import gregtech.tool.ToolDrops;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/** Tools made of a head and a handle, and the ways to craft them. */
public final class GTTools {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final List<DeferredItem<? extends MaterialToolItem>> ALL = new ArrayList<>();

    // In the order of the original's creative tab.
    public static final DeferredItem<BladeItem> SWORD = register("sword", () -> new BladeItem(ToolTypes.SWORD));
    public static final DeferredItem<MaterialToolItem> PICKAXE = register("pickaxe", () -> new MaterialToolItem(ToolTypes.PICKAXE));
    public static final DeferredItem<MaterialToolItem> SHOVEL = register("shovel", () -> new MaterialToolItem(ToolTypes.SHOVEL));
    public static final DeferredItem<AxeItem> AXE = register("axe", () -> new AxeItem(ToolTypes.AXE));
    public static final DeferredItem<MaterialToolItem> HOE = register("hoe", () -> new MaterialToolItem(ToolTypes.HOE));
    public static final DeferredItem<SawItem> SAW = register("saw", SawItem::new);
    public static final DeferredItem<HardHammerItem> HARD_HAMMER = register("hard_hammer", HardHammerItem::new);
    public static final DeferredItem<MaterialToolItem> SOFT_HAMMER =
            register("soft_hammer", () -> new MaterialToolItem(ToolTypes.SOFT_HAMMER));
    public static final DeferredItem<WrenchItem> WRENCH = register("wrench", WrenchItem::new);
    public static final DeferredItem<MaterialToolItem> FILE = register("file", () -> new MaterialToolItem(ToolTypes.FILE));
    public static final DeferredItem<CrowbarItem> CROWBAR = register("crowbar", CrowbarItem::new);
    public static final DeferredItem<MaterialToolItem> SCREWDRIVER =
            register("screwdriver", () -> new MaterialToolItem(ToolTypes.SCREWDRIVER));
    public static final DeferredItem<MaterialToolItem> WIRE_CUTTER =
            register("wire_cutter", () -> new MaterialToolItem(ToolTypes.WIRE_CUTTER));
    public static final DeferredItem<BladeItem> KNIFE = register("knife", () -> new BladeItem(ToolTypes.KNIFE));
    public static final DeferredItem<PlungerItem> PLUNGER = register("plunger", PlungerItem::new);
    public static final DeferredItem<MaterialToolItem> ROLLING_PIN =
            register("rolling_pin", () -> new MaterialToolItem(ToolTypes.ROLLING_PIN));
    public static final DeferredItem<ChiselItem> CHISEL = register("chisel", ChiselItem::new);
    public static final DeferredItem<MaterialToolItem> BENDING_CYLINDER =
            register("bending_cylinder", () -> new MaterialToolItem(ToolTypes.BENDING_CYLINDER));
    public static final DeferredItem<MaterialToolItem> MONKEY_WRENCH =
            register("monkey_wrench", () -> new MaterialToolItem(ToolTypes.MONKEY_WRENCH));
    public static final DeferredItem<MaterialToolItem> MAGNIFYING_GLASS =
            register("magnifying_glass", () -> new MaterialToolItem(ToolTypes.MAGNIFYING_GLASS));
    public static final DeferredItem<ScissorsItem> SCISSORS = register("scissors", ScissorsItem::new);
    public static final DeferredItem<MaterialToolItem> PINCERS =
            register("pincers", () -> new MaterialToolItem(ToolTypes.PINCERS));
    public static final DeferredItem<MaterialToolItem> HAND_DRILL =
            register("hand_drill", () -> new MaterialToolItem(ToolTypes.HAND_DRILL));

    /** The only one that is not made of a material of choice. */
    public static final DeferredItem<ThermometerItem> THERMOMETER = ITEMS.register("thermometer", ThermometerItem::new);

    /** Everything that works as a hard hammer, both in recipes and on an anvil. */
    public static final TagKey<Item> HARD_HAMMERS = usableAs("hard_hammer");

    public static final DeferredHolder<RecipeSerializer<?>, ToolAssemblyRecipe.Serializer> ASSEMBLY_SERIALIZER =
            SERIALIZERS.register("tool_assembly", ToolAssemblyRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>, RockToolRecipe.Serializer> ROCK_TOOL_SERIALIZER =
            SERIALIZERS.register("rock_tool", RockToolRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>, ExactShapedRecipe.Serializer> EXACT_SHAPED_SERIALIZER =
            SERIALIZERS.register("exact_shaped", ExactShapedRecipe.Serializer::new);
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<PieceRecipe>> PIECES_SERIALIZER =
            SERIALIZERS.register("pieces", () -> new SimpleCraftingRecipeSerializer<>(PieceRecipe::new));

    private GTTools() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        SERIALIZERS.register(modBus);
        // Like the original, the tab shows each kind of tool once and without a material.
        TABS.register("tools", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.tools"))
                .icon(HARD_HAMMER::toStack)
                .displayItems((parameters, output) -> {
                    ALL.forEach(output::accept);
                    output.accept(THERMOMETER);
                    GTElectricTools.all().forEach(output::accept);
                })
                .build());
        TABS.register(modBus);
        NeoForge.EVENT_BUS.addListener(ToolDrops::convert);
        NeoForge.EVENT_BUS.addListener(ToolCombat::ignoreArmor);
        NeoForge.EVENT_BUS.addListener(Felling::slowDownByHeight);
    }

    public static List<DeferredItem<? extends MaterialToolItem>> all() {
        return Collections.unmodifiableList(ALL);
    }

    /** The tag of all items that recipes accept as a kind of tool. Every tool is in the one with its own name. */
    public static TagKey<Item> usableAs(String tool) {
        return TagKey.create(Registries.ITEM, GregTech.id("tools/" + tool));
    }

    private static <T extends MaterialToolItem> DeferredItem<T> register(String name, Supplier<T> factory) {
        DeferredItem<T> tool = ITEMS.register(name, factory);
        ALL.add(tool);
        return tool;
    }
}
