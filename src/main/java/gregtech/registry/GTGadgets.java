package gregtech.registry;

import com.mojang.serialization.Codec;
import gregtech.GregTech;
import gregtech.item.DescribedItem;
import gregtech.item.FuelItem;
import gregtech.item.gadget.ChunkEraserItem;
import gregtech.item.gadget.CompassItem;
import gregtech.item.gadget.ExtinguisherItem;
import gregtech.item.gadget.LighterItem;
import gregtech.item.gadget.LootBagItem;
import gregtech.item.gadget.RemoteActivatorItem;
import gregtech.material.MaterialCatalog;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Small things from the original's "gt.multiitem.randomtools" that lie in a pocket: lighters, compasses, bags with
 * loot and parts for crafting. {@code import_gadget_textures.py} reads the numbers and paths below.
 */
public final class GTGadgets {
    /** Tables that bags take their loot from. */
    public static final ResourceLocation SAPLINGS = GregTech.id("bag/saplings");
    public static final ResourceLocation SEEDS = GregTech.id("bag/seeds");
    public static final ResourceLocation GEMS = GregTech.id("bag/gems");
    public static final ResourceLocation FLAWLESS_GEMS = GregTech.id("bag/flawless_gems");
    public static final ResourceLocation MISC = GregTech.id("bag/misc");
    /** What the models of compasses ask for. */
    public static final ResourceLocation NEEDLE = GregTech.id("needle");

    private static final int PELLET_BURN_TIME = 200;
    private static final int FIRST_COMPASS = 11_000;

    /**
     * @param id       damage value in the original
     * @param tooltip  what it is for, or empty
     * @param usableAs the tools that recipes take it for
     * @param isHidden whether the creative tab leaves it out
     */
    public record Entry(int id, DeferredItem<? extends Item> item, String name, String tooltip, List<String> usableAs, boolean isHidden) implements ItemLike {
        @Override
        public Item asItem() {
            return item.get();
        }
    }

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final Map<Integer, Entry> SMALL_THINGS = new TreeMap<>();
    private static final Map<Integer, Entry> TECHNOLOGICAL = new TreeMap<>();
    /** What was used is a damage value of its own in the original. */
    private static final Map<Integer, Integer> USED = Map.of(1999, 1998, 5002, 5003, 5005, 5006, 5008, 5009, 5011, 5012);

    /** How often a lighter still works, if it is not full any more. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> USES_LEFT = COMPONENTS.registerComponentType("uses_left",
            builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<GlobalPos>>> REMOTE_TARGETS = COMPONENTS.registerComponentType("remote_targets",
            builder -> builder.persistent(RemoteActivatorItem.CODEC).networkSynchronized(RemoteActivatorItem.STREAM_CODEC));

    static {
        plain(0, "compound/bronze", "Bronze Compound", "Put in Furnace to smelt it");
        plain(1, "compound/brass", "Brass Compound", "Put in Furnace to smelt it");
        plain(2, "compound/bismuth_bronze", "Bismuth Bronze Compound", "Put in Furnace to smelt it");
        plain(3, "compound/arsenic_copper", "Arsenic Copper Compound", "Put in Furnace to smelt it");
        plain(4, "compound/arsenic_bronze", "Arsenic Bronze Compound", "Put in Furnace to smelt it");
        add(1998, "spray_can/extinguisher", "Fire Extinguisher (CO2)", "Extinguishes Fire", ExtinguisherItem::new);
    }

    public static final DeferredItem<LighterItem> MATCH = lighter(5000, "match", "Match", "", LighterItem.Type.once(9000));
    public static final DeferredItem<LighterItem> MATCH_BOX = lighter(5003, "match_box", "Match Box", "This is not a Car", LighterItem.Type.box(64, 9000));
    public static final DeferredItem<Item> EMPTY_LIGHTER = plain(5004, "lighter/invar_empty", "Lighter (Empty)", "Requires Canning Machine to be filled");
    public static final DeferredItem<LighterItem> LIGHTER = lighter(5006, "lighter/invar", "Lighter", "", refillable(100, 10_000, EMPTY_LIGHTER, EMPTY_LIGHTER));
    public static final DeferredItem<Item> EMPTY_SHINY_LIGHTER =
            plain(5007, "lighter/platinum_empty", "Shiny Lighter (Empty)", "Requires Canning Machine to be filled");
    public static final DeferredItem<LighterItem> SHINY_LIGHTER = lighter(5009, "lighter/platinum", "Shiny Lighter", "A known Master of Pranks is engraved on it",
            refillable(1000, 10_000, EMPTY_SHINY_LIGHTER, EMPTY_SHINY_LIGHTER));
    public static final DeferredItem<Item> EMPTY_PLASTIC_LIGHTER =
            plain(5010, "lighter/plastic_empty", "Plastic Lighter (Empty)", "Requires Canning Machine to be filled");
    /** Only good for one filling. */
    public static final DeferredItem<Item> BROKEN_PLASTIC_LIGHTER = hidden(5013, "lighter/plastic_broken", "Plastic Lighter (Broken)", "",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<LighterItem> PLASTIC_LIGHTER = lighter(5012, "lighter/plastic", "Plastic Lighter", "",
            refillable(100, 9000, EMPTY_PLASTIC_LIGHTER, BROKEN_PLASTIC_LIGHTER));

    static {
        add(5014, "fire_starter/grass", "Fire Starter", "(Made with Dry Grass)", () -> new LighterItem(LighterItem.Type.once(5000), new Item.Properties().stacksTo(1)));
        add(5015, "fire_starter/bark", "Fire Starter", "(Made with Dry Tree Bark)", () -> new LighterItem(LighterItem.Type.once(5500), new Item.Properties().stacksTo(1)));
        add(5999, "wood_pellet", "Wood Pellet", "", () -> new FuelItem(PELLET_BURN_TIME));

        plain(7990, "magic_research_paper/introduction", "Magic Research Paper (Introduction)", "");
        for (int page = 1; page <= 8; page++) plain(7990 + page, "magic_research_paper/page_" + page, "Magic Research Paper (Page " + page + " / 8)", "");

        toolTips("robot_tip/", 8000, "Robot Arm ", " Tip", "Infinitely usable inside an Autocrafter");
        toolTips("tool_token/", 8500, "Single Use ", "", "Non-Functional-Tool for Crafting only");

        add(9000, "remote_activator", "Remote Activator", "Activates up to 64 Blocks within a Range of 128m", RemoteActivatorItem::new);
        hidden(9998, "chunk_eraser", "Chunk Eraser", "Deletes Chunks except for the very Bottom", () -> new ChunkEraserItem(false));
        hidden(9999, "worldgen_debug_wand", "Worldgen Debug Wand", "Deletes a single Chunk, except for bottom most Bedrock and GT6 Ores", () -> new ChunkEraserItem(true));

        for (CompassItem.Target target : CompassItem.Target.values()) {
            register(SMALL_THINGS, FIRST_COMPASS + target.ordinal(), "compass/" + target.name().toLowerCase(Locale.ROOT), target.englishName(), target.tooltip(),
                    List.of(), target != CompassItem.Target.NORTH, () -> new CompassItem(target));
        }
        add(13_000, "bag/sapling", "Bagged Sapling", "Loot: A Sapling", () -> new LootBagItem(() -> List.of(new ItemStack(Items.OAK_SAPLING),
                new ItemStack(Items.SPRUCE_SAPLING), new ItemStack(Items.BIRCH_SAPLING), new ItemStack(Items.JUNGLE_SAPLING, 4),
                new ItemStack(Items.ACACIA_SAPLING), new ItemStack(Items.DARK_OAK_SAPLING, 4)), SAPLINGS));
        add(13_001, "bag/seeds", "Seed Pouch", "Loot: Some random Seeds", () -> new LootBagItem(() -> List.of(new ItemStack(Items.WHEAT_SEEDS),
                new ItemStack(Items.PUMPKIN_SEEDS), new ItemStack(Items.MELON_SEEDS)), SEEDS));
        add(13_002, "bag/gems", "Gem Pouch", "Loot: Gems, one of which Flawless", () -> new LootBagItem(() -> List.of(part("gemFlawless", "Diamond"),
                part("gem", "Emerald")), FLAWLESS_GEMS, GEMS, GEMS));
        add(13_003, "bag/misc", "Loot Pouch", "Loot: Misc Items", () -> new LootBagItem(() -> List.of(MATCH_BOX.toStack(), old(OldItems.MACHINES, 32_713),
                old("gregtech:gt.multiitem.cans", 74), part("chemtube", "MacGuffium"), old("gregtech:gt.multiitem.food", 31_999), part("rockGt", "SkyStone"),
                part("dust", "Zeolite")), MISC));

        // Circuits of a mod that does not exist for this version. Machines can still make them.
        List<String> chips = List.of("Redstone", "Iron", "Gold", "Diamond", "Ender", "Quartz", "Comparator", "Emerald");
        for (int chip = 0; chip < chips.size(); chip++) {
            String name = chips.get(chip);
            String path = name.toLowerCase(Locale.ROOT);
            register(TECHNOLOGICAL, 30_280 + chip, "circuit_board/bc_" + path, "Circuit Board (BC " + name + ")", "Needs to be soldered properly", List.of(), true, DescribedItem::new);
            register(TECHNOLOGICAL, 30_380 + chip, "circuit/bc_" + path, "Circuit (BC " + name + ")", "Made for tweaking Recipes", List.of(), true, DescribedItem::new);
        }
    }

    private GTGadgets() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(GTGadgets::addToCreativeTab);
    }

    public static List<Entry> entries() {
        List<Entry> entries = new ArrayList<>(SMALL_THINGS.values());
        entries.addAll(TECHNOLOGICAL.values());
        return entries;
    }

    /** By damage values in the original. */
    public static Map<Integer, Entry> smallThings() {
        return Collections.unmodifiableMap(SMALL_THINGS);
    }

    /** The same, with those that are used up a little next to the full ones. */
    static Map<Integer, Item> smallThingsWithUsed() {
        Map<Integer, Item> items = new TreeMap<>();
        SMALL_THINGS.forEach((id, entry) -> items.put(id, entry.asItem()));
        USED.forEach((used, full) -> items.put(used, SMALL_THINGS.get(full).asItem()));
        return items;
    }

    static Map<Integer, Entry> technological() {
        return Collections.unmodifiableMap(TECHNOLOGICAL);
    }

    public static CompassItem compass(CompassItem.Target target) {
        return (CompassItem) SMALL_THINGS.get(FIRST_COMPASS + target.ordinal()).asItem();
    }

    /** Adds the text under the name of an item with {@code .tooltip} added, if it has one. */
    public static void addDescription(Item item, List<Component> lines) {
        String key = item.getDescriptionId() + ".tooltip";
        if (Language.getInstance().has(key)) lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }

    private static ItemStack part(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }

    private static ItemStack old(String item, int meta) {
        return OldItems.find(item, meta).stream().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private static LighterItem.Type refillable(int uses, int chance, Supplier<? extends Item> refillable, Supplier<? extends Item> empty) {
        return new LighterItem.Type(uses, chance, () -> new ItemStack(empty.get()), () -> new ItemStack(refillable.get()), () -> new ItemStack(empty.get()));
    }

    /** What an arm of a robot holds, or a cheap copy of it. */
    private static void toolTips(String path, int first, String before, String after, String tooltip) {
        List<List<String>> tools = List.of(List.of("Wrench", "wrench"), List.of("Screwdriver", "screwdriver"), List.of("Saw", "saw", "saw_axe"),
                List.of("Hammer", "hard_hammer"), List.of("Cutter", "wire_cutter", "scissors"), List.of("Chisel", "chisel"),
                List.of("Rubber Hammer", "soft_hammer"), List.of("Blade", "sword", "blade"), List.of("Drill", "hand_drill"), List.of("File", "file"));
        for (int number = 0; number < tools.size(); number++) {
            List<String> tool = tools.get(number);
            register(SMALL_THINGS, first + number, path + tool.getFirst().toLowerCase(Locale.ROOT).replace(' ', '_'), before + tool.getFirst() + after, tooltip,
                    tool.subList(1, tool.size()), false, DescribedItem::new);
        }
    }

    private static DeferredItem<LighterItem> lighter(int id, String path, String name, String tooltip, LighterItem.Type type) {
        return add(id, path, name, tooltip, () -> new LighterItem(type, new Item.Properties()));
    }

    private static DeferredItem<Item> plain(int id, String path, String name, String tooltip) {
        return add(id, path, name, tooltip, () -> tooltip.isEmpty() ? new Item(new Item.Properties()) : new DescribedItem());
    }

    private static <T extends Item> DeferredItem<T> hidden(int id, String path, String name, String tooltip, Supplier<T> factory) {
        return register(SMALL_THINGS, id, path, name, tooltip, List.of(), true, factory);
    }

    private static <T extends Item> DeferredItem<T> add(int id, String path, String name, String tooltip, Supplier<T> factory) {
        return register(SMALL_THINGS, id, path, name, tooltip, List.of(), false, factory);
    }

    private static <T extends Item> DeferredItem<T> register(Map<Integer, Entry> family, int id, String path, String name, String tooltip, List<String> usableAs,
                                                             boolean isHidden, Supplier<T> factory) {
        DeferredItem<T> item = ITEMS.register(path, factory);
        if (family.put(id, new Entry(id, item, name, tooltip, usableAs, isHidden)) != null) throw new IllegalStateException("Two items with the number " + id);
        return item;
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("tools"))) entries().stream().filter(entry -> !entry.isHidden).forEach(event::accept);
    }
}
