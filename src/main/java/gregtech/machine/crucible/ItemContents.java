package gregtech.machine.crucible;

import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;
import gregtech.block.misc.CoinData;
import gregtech.block.misc.CoinItem;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.material.ReferenceDataLoader;
import gregtech.recipe.IndicatorPlants;
import gregtech.registry.GTReactors;
import gregtech.registry.GTPlants;
import gregtech.registry.GTBooks;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTFood;
import gregtech.registry.GTGround;
import gregtech.registry.GTMiscBlocks;
import gregtech.registry.GTRocks;
import gregtech.registry.GTSlabs;
import gregtech.registry.GTSuits;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.stream.Stream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What is left of an item when it melts. */
public final class ItemContents {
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

    /** @param meta damage value in the original, or "any". The item and this are null if it is not from the export */
    private record Entry(String item, JsonPrimitive meta, boolean scalesWithDamage, List<MaterialAmount> contents) {
        boolean isForAnyMeta() {
            return meta.getAsString().equals("any");
        }
    }

    private static final int UNITS_PER_BLOCK = 9;
    private static final Map<Item, Entry> BY_ITEM = new HashMap<>();

    static {
        MaterialCatalog catalog = MaterialCatalog.get();
        List<Entry> entries = ReferenceDataLoader.read("item-contents.json", new TypeToken<List<Entry>>() {});
        entries.forEach(entry -> entry.contents().forEach(part -> catalog.material(part.material())));
        // Records for a certain damage value go before those for any.
        for (boolean forAnyMeta : new boolean[] {false, true}) {
            for (Entry entry : entries) {
                if (entry.isForAnyMeta() != forAnyMeta) continue;
                int meta = entry.isForAnyMeta() ? OldItems.ANY_META : entry.meta().getAsInt();
                OldItems.find(entry.item(), meta).forEach(item -> BY_ITEM.putIfAbsent(item, entry));
            }
        }
        // These are missing in the export.
        GTRocks.rocks().forEach((rock, shapes) -> shapes.forEach((shape, block) ->
                BY_ITEM.put(block.asItem(), new Entry(null, null, false, shape.contents(rock.material(), UNITS_PER_BLOCK * MaterialUnits.UNIT)))));
        GTSlabs.rocks().forEach((rock, shapes) -> shapes.forEach((shape, slab) ->
                BY_ITEM.put(slab.asItem(), new Entry(null, null, false, shape.contents(rock.material(), UNITS_PER_BLOCK * MaterialUnits.UNIT / 2)))));
        for (DyeColor color : DyeColor.values()) {
            add(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(color.getName() + "_stained_glass")),
                    "Glass", UNITS_PER_BLOCK * MaterialUnits.UNIT);
        }
        GTGround.all().forEach(ground -> {
            boolean isClayOrTurf = ground.kind() == GTGround.Kind.CLAY || ground == GTGround.TURF;
            if (isClayOrTurf) add(ground.asItem(), ground.material(), 4 * MaterialUnits.UNIT);
        });
        GTGround.balls().values().stream().filter(ball -> ball.material() != null).forEach(ball -> add(ball.asItem(), ball.material(), MaterialUnits.UNIT));
        GTSelectorTags.all().forEach(tag -> add(tag.get(), "Iron", GTSelectorTags.IRON_CONTENTS));
        MaterialAmount glowstone = IndicatorPlants.glowstoneInGlowtus();
        GTPlants.glowtus().forEach(glowtus -> add(glowtus.asItem(), glowstone.material(), glowstone.amount()));
        GTTrees.all().forEach(tree -> {
            String wood = tree.type().material();
            List<MaterialAmount> log = List.of(new MaterialAmount(wood, 8 * MaterialUnits.UNIT), new MaterialAmount("Bark", MaterialUnits.UNIT));
            BY_ITEM.put(tree.log().asItem(), new Entry(null, null, false, log));
            BY_ITEM.put(tree.bark().asItem(), new Entry(null, null, false, log));
            add(tree.beam().asItem(), wood, 8 * MaterialUnits.UNIT);
            add(tree.planks().asItem(), wood, MaterialUnits.UNIT);
            add(tree.slab().asItem(), wood, MaterialUnits.UNIT / 2);
        });
        // Worn pieces hold less.
        GTReactors.radiationSuit().forEach((type, piece) -> {
            int plates = switch (type) {
                case HELMET -> 5;
                case CHESTPLATE -> 8;
                case LEGGINGS -> 7;
                default -> 4;
            };
            MaterialAmount lead = new MaterialAmount("Lead", plates * MaterialUnits.UNIT);
            List<MaterialAmount> pane = type == ArmorItem.Type.HELMET ? of(new ItemStack(Items.GLASS_PANE)).orElse(List.of()) : List.of();
            BY_ITEM.put(piece.get(), new Entry(null, null, true, Stream.concat(Stream.of(lead), pane.stream()).toList()));
        });
        GTSuits.contents(item -> BY_ITEM.get(item).contents()).forEach((item, contents) -> BY_ITEM.put(item, new Entry(null, null, true, contents)));
        GTWoods.contents().forEach((item, contents) -> BY_ITEM.put(item, new Entry(null, null, false, contents)));
        GTFood.contents().forEach((item, contents) -> BY_ITEM.put(item, new Entry(null, null, false, contents)));
        GTBuildingBlocks.contents().forEach((item, contents) -> BY_ITEM.put(item, new Entry(null, null, false, contents)));
        GTMiscBlocks.contents().forEach((item, contents) -> BY_ITEM.put(item, new Entry(null, null, false, contents)));
        GTBooks.contents().forEach((item, contents) -> BY_ITEM.put(item, new Entry(null, null, false, contents)));
    }

    private ItemContents() {}

    /** Reads the data, if that has not happened yet. Needs all items to be registered. */
    public static void load() {}

    /** The materials in one piece, or empty if nothing is known about it. Such things are simply lost. */
    public static Optional<List<MaterialAmount>> of(ItemStack stack) {
        CoinData coin = CoinItem.dataOf(stack);
        if (coin != null) return Optional.of(coin.contents());
        Entry entry = BY_ITEM.get(stack.getItem());
        if (entry == null) {
            return formOf(stack).map(content -> of(content.form(), content.material()));
        }
        if (!entry.scalesWithDamage() || !stack.isDamaged()) return Optional.of(entry.contents());
        int left = stack.getMaxDamage() - stack.getDamageValue();
        return Optional.of(entry.contents().stream()
                .map(part -> new MaterialAmount(part.material(),
                        MaterialUnits.convert(left, stack.getMaxDamage(), part.amount(), Rounding.DOWN)))
                .toList());
    }

    /** Which form of which material it is, also for vanilla items that are newer than the original. */
    public static Optional<Content> formOf(ItemStack stack) {
        return Optional.ofNullable(NEWER_ITEMS.get(stack.getItem())).or(() -> MaterialItemLookup.contentOf(stack));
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

    private static void add(Item item, String material, long amount) {
        List<MaterialAmount> contents = List.of(new MaterialAmount(MaterialCatalog.get().material(material).name(), amount));
        if (BY_ITEM.put(item, new Entry(null, null, false, contents)) != null) throw new IllegalStateException("Two contents of " + item);
    }
}
