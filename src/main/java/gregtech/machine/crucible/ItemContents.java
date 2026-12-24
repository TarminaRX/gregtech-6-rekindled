package gregtech.machine.crucible;

import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;
import gregtech.block.anvil.AnvilType;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTAnvils;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSteamMachines;
import gregtech.registry.GTTanks;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.fixes.ItemStackTheFlatteningFix;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What is left of an item when it melts. */
public final class ItemContents {
    private static final String MACHINES = "gregtech:gt.multitileentity";
    private static final String CLAY_PARTS = "gregtech:gt.multiitem.randomtools";
    private static final int VARIANTS = 16;
    static final int ANY_META = -1;
    /** Items that got yet another name after the one that Minecraft's own conversion of old worlds gives. */
    private static final Map<String, String> RENAMED = Map.of(
            "minecraft:sign", "minecraft:oak_sign",
            "minecraft:grass", "minecraft:short_grass",
            "minecraft:cooked_fished", "minecraft:cooked_cod",
            "minecraft:clownfish", "minecraft:tropical_fish",
            "minecraft:speckled_melon", "minecraft:glistering_melon_slice",
            "minecraft:stone_slab", "minecraft:smooth_stone_slab",
            "minecraft:stone_stairs", "minecraft:cobblestone_stairs");

    /** What vanilla has gained since the original. It would be lost otherwise, although the original has all of it. */
    private static final Map<Item, Content> NEWER_ITEMS = Map.ofEntries(
            newer(Items.COPPER_INGOT, "ingot", "Copper"),
            newer(Items.COPPER_BLOCK, "blockIngot", "Copper"),
            newer(Items.IRON_NUGGET, "nugget", "Iron"),
            newer(Items.NETHERITE_INGOT, "ingot", "Netherite"),
            newer(Items.RAW_COPPER, "oreRaw", "Copper"),
            newer(Items.RAW_COPPER_BLOCK, "blockRaw", "Copper"),
            newer(Items.RAW_IRON, "oreRaw", "Iron"),
            newer(Items.RAW_IRON_BLOCK, "blockRaw", "Iron"),
            newer(Items.RAW_GOLD, "oreRaw", "Gold"),
            newer(Items.RAW_GOLD_BLOCK, "blockRaw", "Gold"));

    /** @param meta damage value in the original, or "any" */
    private record Entry(String item, JsonPrimitive meta, boolean scalesWithDamage, List<MaterialAmount> contents) {
        boolean isForAnyMeta() {
            return meta.getAsString().equals("any");
        }
    }

    private static final Map<Item, Entry> BY_ITEM = new HashMap<>();

    static {
        MaterialCatalog catalog = MaterialCatalog.get();
        Map<Integer, Item> machines = machinesById();
        Map<Integer, Item> clayParts = new HashMap<>(GTCrucibles.clayPartsById());
        GTTanks.clayPartsById().forEach((id, item) -> clayParts.put(id, item.get()));
        List<Entry> entries = ReferenceDataLoader.read("item-contents.json", new TypeToken<List<Entry>>() {});
        entries.forEach(entry -> entry.contents().forEach(part -> catalog.material(part.material())));
        // Records for a certain damage value go before those for any.
        for (boolean forAnyMeta : new boolean[] {false, true}) {
            for (Entry entry : entries) {
                if (entry.isForAnyMeta() != forAnyMeta) continue;
                switch (entry.item()) {
                    case MACHINES -> addIfPresent(machines, entry);
                    case CLAY_PARTS -> addIfPresent(clayParts, entry);
                    default -> vanillaItems(entry.item(), entry.isForAnyMeta() ? ANY_META : entry.meta().getAsInt()).forEach(item -> BY_ITEM.putIfAbsent(item, entry));
                }
            }
        }
    }

    private ItemContents() {}

    /** Reads the data, if that has not happened yet. Needs all items to be registered. */
    public static void load() {}

    /** The materials in one piece, or empty if nothing is known about it. Such things are simply lost. */
    public static Optional<List<MaterialAmount>> of(ItemStack stack) {
        Entry entry = BY_ITEM.get(stack.getItem());
        if (entry == null) {
            return Optional.ofNullable(NEWER_ITEMS.get(stack.getItem()))
                    .or(() -> MaterialItemLookup.contentOf(stack))
                    .map(content -> of(content.form(), content.material()));
        }
        if (!entry.scalesWithDamage() || !stack.isDamaged()) return Optional.of(entry.contents());
        int left = stack.getMaxDamage() - stack.getDamageValue();
        return Optional.of(entry.contents().stream()
                .map(part -> new MaterialAmount(part.material(),
                        MaterialUnits.convert(left, stack.getMaxDamage(), part.amount(), Rounding.DOWN)))
                .toList());
    }

    private static List<MaterialAmount> of(MaterialForm form, Material material) {
        int pieces = piecesOfOre(form);
        if (pieces > 0) {
            MaterialAmount mineral = material.resultOf(ProcessingStep.CRUSHING);
            return List.of(new MaterialAmount(mineral.material(), mineral.amount() * material.oreMultiplier() * pieces));
        }
        List<MaterialAmount> contents = new ArrayList<>();
        contents.add(new MaterialAmount(material.name(), form.amount()));
        contents.addAll(form.byproducts());
        contents.removeIf(part -> part.amount() <= 0);
        return contents;
    }

    private static Map.Entry<Item, Content> newer(Item item, String form, String material) {
        return Map.entry(item, new Content(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material)));
    }

    /** How many pieces of raw ore a form is worth, or 0 if it is not ore. */
    private static int piecesOfOre(MaterialForm form) {
        return switch (form.name()) {
            case "blockRaw" -> 9;
            case "crateGtRaw" -> 16;
            case "crateGt64Raw" -> 64;
            default -> form.hasTag(MaterialTags.STANDARD_ORE_FORM) ? 1 : form.hasTag(MaterialTags.DENSE_ORE_FORM) ? 2 : 0;
        };
    }

    private static Map<Integer, Item> machinesById() {
        Map<Integer, Item> machines = new HashMap<>();
        GTMachines.all().forEach(block -> machines.put(block.get().definition().id(), block.asItem()));
        GTSteamMachines.all().forEach(block -> machines.put(block.get().definition().id(), block.asItem()));
        GTCrucibles.all().forEach(block -> machines.put(block.get().definition().id(), block.asItem()));
        GTTanks.byId().forEach((id, block) -> machines.put(id, block.asItem()));
        for (AnvilType type : AnvilType.ALL) machines.put(type.originalId(), GTAnvils.byType().get(type).asItem());
        return machines;
    }

    private static void addIfPresent(Map<Integer, Item> items, Entry entry) {
        Item item = entry.isForAnyMeta() ? null : items.get(entry.meta().getAsInt());
        if (item != null) BY_ITEM.put(item, entry);
    }

    /**
     * The items that an old one has become. Colours and kinds of wood, for example, are items of their own now.
     *
     * @param meta damage value in the original, or {@link #ANY_META}
     */
    static Set<Item> vanillaItems(String oldName, int meta) {
        Set<Item> items = new LinkedHashSet<>();
        int first = meta == ANY_META ? 0 : meta;
        int last = meta == ANY_META ? VARIANTS - 1 : meta;
        for (int variant = first; variant <= last; variant++) {
            String flattened = ItemStackTheFlatteningFix.updateItem(oldName, variant);
            String name = flattened == null ? oldName : flattened;
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(RENAMED.getOrDefault(name, name))).ifPresent(items::add);
        }
        items.remove(Items.AIR);
        return items;
    }
}
