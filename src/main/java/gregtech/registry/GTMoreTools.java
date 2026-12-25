package gregtech.registry;

import gregtech.GregTech;
import gregtech.tool.AxeItem;
import gregtech.tool.BuilderWandItem;
import gregtech.tool.ButcheryKnifeItem;
import gregtech.tool.ClubItem;
import gregtech.tool.ConstructionPickaxeItem;
import gregtech.tool.FlintAndTinderItem;
import gregtech.tool.GemPickaxeItem;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.PocketToolItem;
import gregtech.tool.PocketTools;
import gregtech.tool.SpadeItem;
import gregtech.tool.SweepingItem;
import gregtech.tool.ToolTypes;
import gregtech.tool.UniversalSpadeItem;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

/** Tools for special occasions. {@link GTTools} has the ordinary ones. */
public final class GTMoreTools {
    /**
     * @param originalId damage value in the original
     * @param usableAs   the tools that recipes take it for, apart from itself
     */
    public record Entry(int originalId, DeferredItem<? extends MaterialToolItem> item, String name, String tooltip, Set<String> usableAs) {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<String, Entry> ALL = new LinkedHashMap<>();

    public static final DeferredItem<ClubItem> CLUB = register(24, "club", "Club", "A blunt primitive Weapon and Rock Crusher", ClubItem::new);
    public static final DeferredItem<MaterialToolItem> SCOOP = register(28, "scoop", "Scoop", "", () -> new MaterialToolItem(ToolTypes.SCOOP));
    public static final DeferredItem<UniversalSpadeItem> UNIVERSAL_SPADE = register(32, "universal_spade", "Universal Spade", "", UniversalSpadeItem::new,
            "blade", "shovel", "crowbar", "saw", "saw_axe");
    public static final DeferredItem<ButcheryKnifeItem> BUTCHERY_KNIFE = register(36, "butchery_knife", "Butchery Knife", "Has a slow Attack Rate",
            ButcheryKnifeItem::new, "blade");
    public static final DeferredItem<SweepingItem> SENSE = register(40, "sense", "Sense", "Because a Scythe doesn't make Sense",
            () -> new SweepingItem(ToolTypes.SENSE), "blade");
    public static final DeferredItem<SweepingItem> PLOW = register(42, "plow", "Plow", "Used to get rid of Snow", () -> new SweepingItem(ToolTypes.PLOW));
    public static final DeferredItem<FlintAndTinderItem> FLINT_AND_TINDER = register(50, "flint_and_tinder", "Flint and Tinder", "",
            FlintAndTinderItem::new);
    public static final DeferredItem<MaterialToolItem> SMALL_BENDING_CYLINDER = register(56, "small_bending_cylinder", "Small Bending Cylinder", "",
            () -> new MaterialToolItem(ToolTypes.SMALL_BENDING_CYLINDER));
    public static final DeferredItem<AxeItem> DOUBLE_AXE = register(58, "double_axe", "Double Axe", "Chops down whole Trees and has a slow Attack Rate",
            () -> new AxeItem(ToolTypes.DOUBLE_AXE), "axe", "saw_axe");
    public static final DeferredItem<ConstructionPickaxeItem> CONSTRUCTION_PICKAXE = register(60, "construction_pickaxe", "Construction Pick",
            "Good for Bricks and alike, terrible for mining", ConstructionPickaxeItem::new, "pickaxe");
    public static final DeferredItem<SpadeItem> SPADE = register(68, "spade", "Spade", "for Snow, Grass, Mycelium, Podzol, Mud and Clay",
            SpadeItem::new, "shovel");
    public static final DeferredItem<GemPickaxeItem> GEM_PICKAXE = register(70, "gem_pickaxe", "Gem tipped Pickaxe",
            "Half of the Durability of a full Gem Pick", GemPickaxeItem::new, "pickaxe");
    public static final DeferredItem<BuilderWandItem> BUILDER_WAND = register(74, "builder_wand", "Builder Wand", "", BuilderWandItem::new);

    private static final Map<PocketTools, DeferredItem<PocketToolItem>> POCKET_TOOLS = registerPocketTools();
    /** The multitool with everything folded in. */
    public static final DeferredItem<PocketToolItem> POCKET_MULTITOOL = POCKET_TOOLS.get(PocketTools.CLOSED);

    private GTMoreTools() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(GTMoreTools::addToCreativeTab);
    }

    /** All of them, in the order of the original. */
    public static List<Entry> entries() {
        return List.copyOf(ALL.values());
    }

    public static List<DeferredItem<? extends MaterialToolItem>> all() {
        return ALL.values().stream().<DeferredItem<? extends MaterialToolItem>>map(Entry::item).toList();
    }

    public static Map<PocketTools, DeferredItem<PocketToolItem>> pocketTools() {
        return Collections.unmodifiableMap(POCKET_TOOLS);
    }

    private static Map<PocketTools, DeferredItem<PocketToolItem>> registerPocketTools() {
        Map<PocketTools, DeferredItem<PocketToolItem>> tools = new EnumMap<>(PocketTools.class);
        for (PocketTools tool : PocketTools.values()) {
            tools.put(tool, register(tool.originalId(), tool.path(), tool.englishName(), tool.tooltip(),
                    () -> new PocketToolItem(tool.properties(), tool.ordinary(), () -> POCKET_TOOLS.get(tool.next()).get()), tool.usableAs()));
        }
        return tools;
    }

    private static <T extends MaterialToolItem> DeferredItem<T> register(int originalId, String path, String name, String tooltip, Supplier<T> factory,
                                                                        String... usableAs) {
        DeferredItem<T> item = ITEMS.register(path, factory);
        ALL.put(path, new Entry(originalId, item, name, tooltip, new TreeSet<>(Set.of(usableAs))));
        return item;
    }

    /** Only the closed multitool, as the others are folded out of it. */
    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("tools"))) return;
        ALL.values().stream().filter(entry -> !(entry.item.get() instanceof PocketToolItem) || entry.item == POCKET_MULTITOOL)
                .forEach(entry -> event.accept(entry.item, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
    }
}
