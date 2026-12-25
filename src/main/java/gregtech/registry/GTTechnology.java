package gregtech.registry;

import gregtech.GregTech;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Molds and parts that machines work with, from the original's "gt.multiitem.technological": so far everything that a
 * press takes or makes. {@code import_technology_textures.py} reads the numbers and paths below.
 */
public final class GTTechnology {
    private static final String ORIGINAL_ID = "gregtech:gt.multiitem.technological";
    private static final String TAB = "technology";
    private static final int TAB_ICON = 30501;

    /**
     * @param id       damage value in the original
     * @param path     path of the identifier, which ends up in saved worlds
     * @param tooltip  what it is for, or empty
     * @param isHidden whether the creative tab leaves it out, because it is only useful with other mods
     */
    public record Entry(int id, String path, String name, String tooltip, boolean isHidden) {}

    private static final List<Entry> MOLDS_AND_CIRCUIT_PARTS = List.of(
            item(10800, "food_mold/empty", "Empty Food Grade Mold", ""),
            item(10801, "food_mold/bun", "Food Grade Mold (Bun)", ""),
            item(10802, "food_mold/bread", "Food Grade Mold (Bread)", ""),
            item(10803, "food_mold/baguette", "Food Grade Mold (Baguette)", ""),
            item(10804, "food_mold/cylinder", "Food Grade Mold (Cylinder)", ""),
            item(10805, "food_mold/toast", "Food Grade Mold (Toast)", ""),
            item(10896, "bullet_casing_mold/small", "Bullet Casing Mold (Small)", ""),
            item(10897, "bullet_casing_mold/medium", "Bullet Casing Mold (Medium)", ""),
            item(10898, "bullet_casing_mold/large", "Bullet Casing Mold (Large)", ""),
            hidden(29987, "electrode/copper", "Electrode (Copper)", "Needs Glass Tube"),
            hidden(29988, "electrode/tin", "Electrode (Tin)", "Needs Glass Tube"),
            hidden(29989, "electrode/bronze", "Electrode (Bronze)", "Needs Glass Tube"),
            hidden(29990, "electrode/iron", "Electrode (Iron)", "Needs Glass Tube"),
            hidden(29991, "electrode/gold", "Electrode (Gold)", "Needs Glass Tube"),
            hidden(29992, "electrode/diamond", "Electrode (Diamond)", "Needs Glass Tube"),
            hidden(29993, "electrode/obsidian", "Electrode (Obsidian)", "Needs Glass Tube"),
            hidden(29994, "electrode/blaze", "Electrode (Blaze)", "Needs Glass Tube"),
            hidden(29995, "electrode/rubber", "Electrode (Rubber)", "Needs Glass Tube"),
            hidden(29996, "electrode/emerald", "Electrode (Emerald)", "Needs Glass Tube"),
            hidden(29997, "electrode/apatite", "Electrode (Apatite)", "Needs Glass Tube"),
            hidden(29998, "electrode/lapis", "Electrode (Lapis)", "Needs Glass Tube"),
            hidden(29999, "electrode/ender", "Electrode (Ender)", "Needs Glass Tube"),
            item(30000, "circuit_plate/empty", "Circuit Plate", "Needs Circuit Wiring"),
            item(30001, "circuit_wiring/copper", "Circuit Wiring (Copper)", "Needs to be placed on an empty Circuit Plate"),
            item(30002, "circuit_plate/copper", "Circuit Plate (Copper)", "Needs Circuit Parts"),
            item(30003, "circuit_wiring/gold", "Circuit Wiring (Gold)", "Needs to be placed on an empty Circuit Plate"),
            item(30004, "circuit_plate/gold", "Circuit Plate (Gold)", "Needs Circuit Parts"),
            item(30005, "circuit_wiring/platinum", "Circuit Wiring (Platinum)", "Needs to be placed on an empty Circuit Plate"),
            item(30006, "circuit_plate/platinum", "Circuit Plate (Platinum)", "Needs Circuit Parts"),
            item(30011, "circuit_wiring/magic", "Circuit Wiring (Magic)", "Needs to be placed on an empty Circuit Plate"),
            item(30012, "circuit_plate/magic", "Circuit Plate (Magic)", "Needs Circuit Parts"),
            item(30013, "circuit_wiring/enderium", "Circuit Wiring (Enderium)", "Needs to be placed on an empty Circuit Plate"),
            item(30014, "circuit_plate/enderium", "Circuit Plate (Enderium)", "Needs Circuit Parts"),
            item(30015, "circuit_wiring/signalum", "Circuit Wiring (Signalum)", "Needs to be placed on an empty Circuit Plate"),
            item(30016, "circuit_plate/signalum", "Circuit Plate (Signalum)", "Needs Circuit Parts"),
            hidden(30099, "circuit_plate/hsla", "Circuit Plate (HSLA)", "Needs Circuit Parts"),
            item(30101, "circuit_part/basic", "Circuit Part (Basic)", "Needs to be placed on a Copper Circuit Plate"),
            item(30102, "circuit_part/good", "Circuit Part (Good)", "Needs to be placed on a Copper Circuit Plate"),
            item(30103, "circuit_part/advanced", "Circuit Part (Advanced)", "Needs to be placed on a Gold Circuit Plate"),
            item(30104, "circuit_part/elite", "Circuit Part (Elite)", "Needs to be placed on a Gold Circuit Plate"),
            item(30105, "circuit_part/master", "Circuit Part (Master)", "Needs to be placed on a Platinum Circuit Plate"),
            item(30106, "circuit_part/ultimate", "Circuit Part (Ultimate)", "Needs to be placed on a Platinum Circuit Plate"),
            item(30111, "circuit_part/magic", "Circuit Part (Magic)", "Needs to be placed on a Magical Circuit Plate"),
            item(30113, "circuit_part/enderium", "Circuit Part (Enderium)", "Needs to be placed on an Enderium Circuit Plate"),
            item(30115, "circuit_part/signalum", "Circuit Part (Signalum)", "Needs to be placed on a Signalum Circuit Plate"),
            item(30198, "circuit_part/ender_pearl", "Circuit Part (Enderpearl)", "Needs to be placed on a Circuit Plate"),
            item(30199, "circuit_part/ender_eye", "Circuit Part (Ender Eye)", "Needs to be placed on a Circuit Plate"),
            item(30201, "circuit_board/basic", "Circuit Board (Basic)", "Needs to be soldered properly"),
            item(30202, "circuit_board/good", "Circuit Board (Good)", "Needs to be soldered properly"),
            item(30203, "circuit_board/advanced", "Circuit Board (Advanced)", "Needs to be soldered properly"),
            item(30204, "circuit_board/elite", "Circuit Board (Elite)", "Needs to be soldered properly"),
            item(30205, "circuit_board/master", "Circuit Board (Master)", "Needs to be soldered properly"),
            item(30206, "circuit_board/ultimate", "Circuit Board (Ultimate)", "Needs to be soldered properly"),
            item(30211, "circuit_board/magic", "Circuit Board (Magic)", "Needs to be soldered properly"),
            item(30213, "circuit_board/enderium", "Circuit Board (Enderium)", "Needs to be soldered properly"),
            item(30215, "circuit_board/signalum", "Circuit Board (Signalum)", "Needs to be soldered properly"),
            hidden(30298, "circuit_board/hsla_circuit", "Circuit Board (HSLA Circuit)", "Needs to be soldered properly"),
            hidden(30299, "circuit_board/power_module", "Circuit Board (Power Module)", "Needs to be soldered properly"),
            item(30401, "crystal_circuit/diamond", "Crystal Circuit (Diamond)", "Logic Diamond"),
            item(30402, "crystal_circuit/ruby", "Crystal Circuit (Ruby)", "Control Ruby"),
            item(30403, "crystal_circuit/emerald", "Crystal Circuit (Emerald)", "Storage Emerald"),
            item(30404, "crystal_circuit/sapphire", "Crystal Circuit (Sapphire)", "Conversion Sapphire"),
            item(30500, "crystal_processor/empty", "Crystal Processor Socket", "Base for Crystal Circuits"),
            item(30501, "crystal_processor/diamond", "Crystal Processor (Diamond)", "Logic Processor Circuit"),
            item(30502, "crystal_processor/ruby", "Crystal Processor (Ruby)", "Control Processor Circuit"),
            item(30503, "crystal_processor/emerald", "Crystal Processor (Emerald)", "Storage Processor Circuit"),
            item(30504, "crystal_processor/sapphire", "Crystal Processor (Sapphire)", "Conversion Processor Circuit")
    );
    private static final List<Entry> ENTRIES = Stream.of(MOLDS_AND_CIRCUIT_PARTS, CoverItems.ENTRIES, SlicerBlades.ENTRIES, FinishedCircuits.ENTRIES, ElectricComponents.ENTRIES,
                    LaserEmitters.ENTRIES).flatMap(List::stream).sorted(Comparator.comparingInt(Entry::id)).toList();

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final Map<Integer, DeferredItem<Item>> BY_ID = registerAll();

    private GTTechnology() {}

    public static void register(IEventBus modBus) {
        TABS.register(TAB, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + GregTech.MOD_ID + "." + TAB))
                .icon(() -> BY_ID.get(TAB_ICON).toStack())
                .displayItems((parameters, output) -> visible().forEach(output::accept))
                .build());
        ITEMS.register(modBus);
        TABS.register(modBus);
    }

    public static List<Entry> entries() {
        return ENTRIES;
    }

    /** @param id damage value in the original */
    public static DeferredItem<Item> get(int id) {
        DeferredItem<Item> item = BY_ID.get(id);
        if (item == null) throw new IllegalArgumentException("No technological item with the number " + id);
        return item;
    }

    /** The item that an item of the original became, or empty if it is none of these. */
    public static Optional<Item> findOriginal(String item, int damage) {
        return item.equals(ORIGINAL_ID) ? Optional.ofNullable(BY_ID.get(damage)).map(DeferredHolder::get) : Optional.empty();
    }

    private static Stream<DeferredItem<Item>> visible() {
        return ENTRIES.stream().filter(entry -> !entry.isHidden).map(entry -> BY_ID.get(entry.id));
    }

    static Entry item(int id, String path, String name, String tooltip) {
        return new Entry(id, path, name, tooltip, false);
    }

    static Entry hidden(int id, String path, String name, String tooltip) {
        return new Entry(id, path, name, tooltip, true);
    }

    private static Map<Integer, DeferredItem<Item>> registerAll() {
        Map<Integer, DeferredItem<Item>> items = new LinkedHashMap<>();
        for (Entry entry : ENTRIES) items.put(entry.id, ITEMS.register(entry.path, () -> new Part(entry)));
        return Collections.unmodifiableMap(items);
    }

    private static final class Part extends Item {
        private final boolean hasTooltip;

        private Part(Entry entry) {
            super(new Properties());
            this.hasTooltip = !entry.tooltip.isEmpty();
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            if (hasTooltip) lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        }
    }
}
