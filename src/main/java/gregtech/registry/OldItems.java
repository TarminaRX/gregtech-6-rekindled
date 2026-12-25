package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.RockShape;
import gregtech.block.anvil.AnvilType;
import gregtech.block.mortar.MortarType;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.datafix.fixes.ItemStackTheFlatteningFix;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Finds the items of today by the names and damage values that they had in the original, for exported data.
 *
 * <p>Items that are a form of a certain material are not in here, see {@link MaterialItemLookup}.
 */
public final class OldItems {
    /** The damage value that stands for all of them, also in the exported data. */
    public static final int ANY_META = Short.MAX_VALUE;
    public static final String MACHINES = GregTech.MOD_ID + ":gt.multitileentity";
    public static final String SMALL_THINGS = GregTech.MOD_ID + ":gt.multiitem.randomtools";
    public static final String TECHNOLOGICAL = GregTech.MOD_ID + ":gt.multiitem.technological";

    private static final String PLANKS = GregTech.MOD_ID + ":gt.block.planks";
    private static final int VARIANTS = 16;
    private static final int SMOOTH_STONE = 8;
    private static final String MATERIAL_ITEMS = GregTech.MOD_ID + ":gt.meta.";
    private static final String VANILLA = "minecraft:";
    /** Items that got yet another name after the one that Minecraft's own conversion of old worlds gives. */
    private static final Map<String, String> RENAMED = Map.ofEntries(
            Map.entry("minecraft:sign", "minecraft:oak_sign"),
            Map.entry("minecraft:grass", "minecraft:short_grass"),
            Map.entry("minecraft:cooked_fished", "minecraft:cooked_cod"),
            Map.entry("minecraft:clownfish", "minecraft:tropical_fish"),
            Map.entry("minecraft:speckled_melon", "minecraft:glistering_melon_slice"),
            Map.entry("minecraft:melon_block", "minecraft:melon"),
            Map.entry("minecraft:melon", "minecraft:melon_slice"),
            Map.entry("minecraft:cactus_green", "minecraft:green_dye"),
            Map.entry("minecraft:rose_red", "minecraft:red_dye"),
            Map.entry("minecraft:dandelion_yellow", "minecraft:yellow_dye"),
            Map.entry("minecraft:stone_slab", "minecraft:smooth_stone_slab"),
            Map.entry("minecraft:stone_stairs", "minecraft:cobblestone_stairs"));

    private static final Map<String, Map<Integer, Item>> OWN = findOwn();

    private OldItems() {}

    /**
     * The items that an old one has become. Colours and kinds of wood, for example, are items of their own now.
     *
     * @param meta damage value in the original, or {@link #ANY_META}
     * @return an empty set if this mod does not have it yet
     */
    public static Set<Item> find(String oldName, int meta) {
        if (oldName.startsWith(VANILLA)) return findVanilla(oldName, meta);
        if (meta == ANY_META && oldName.startsWith(MATERIAL_ITEMS)) return findAnyMaterial(oldName.substring(MATERIAL_ITEMS.length()));
        Map<Integer, Item> variants = OWN.getOrDefault(oldName, Map.of());
        if (meta == ANY_META) return new LinkedHashSet<>(variants.values());
        Item item = variants.get(meta);
        return item == null ? Set.of() : Set.of(item);
    }

    /** Such as fiber of any plant. */
    private static Set<Item> findAnyMaterial(String form) {
        Set<Item> items = new LinkedHashSet<>();
        MaterialCatalog.get().forms().stream().filter(candidate -> candidate.name().equals(form))
                .forEach(found -> GTMaterialItems.ofForm(found).forEach(item -> items.add(item.get())));
        return items;
    }

    private static Set<Item> findVanilla(String oldName, int meta) {
        Set<Item> items = new LinkedHashSet<>();
        int first = meta == ANY_META ? 0 : meta;
        int last = meta == ANY_META ? VARIANTS - 1 : meta;
        for (int variant = first; variant <= last; variant++) {
            // The upper half of the damage values of slabs means the same as the lower half.
            int kind = oldName.endsWith("_slab") ? variant % (VARIANTS / 2) : variant;
            // The game itself never understood its own misspelled name.
            String flattened = ItemStackTheFlatteningFix.updateItem(oldName.replace("cooked_fished", "cooked_fish"), kind);
            String name = flattened == null ? oldName : flattened;
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(RENAMED.getOrDefault(name, name))).ifPresent(items::add);
        }
        // Double slabs have lost their item, but the one of smooth stone was a block of its own even then.
        if (oldName.equals("minecraft:double_stone_slab") && meta == SMOOTH_STONE) items.add(Items.SMOOTH_STONE);
        items.remove(Items.AIR);
        return items;
    }

    private static Map<String, Map<Integer, Item>> findOwn() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        items.put(MACHINES, machines());

        Map<Integer, Item> smallThings = new HashMap<>(GTCrucibles.clayPartsById());
        GTTanks.clayPartsById().forEach((id, item) -> smallThings.put(id, item.get()));
        GTSmallTanks.clayPartsById().forEach((id, item) -> add(smallThings, id, item));
        GTPaper.byId().forEach((id, paper) -> add(smallThings, id, paper));
        GTGadgets.smallThingsWithUsed().forEach((id, item) -> add(smallThings, id, item));
        GTMassStorage.tapesById().forEach((id, tape) -> add(smallThings, id, tape));
        GTStoneGenerators.byId().forEach((id, module) -> add(smallThings, id, module));
        GTReactors.countersById().forEach((id, counter) -> add(smallThings, id, counter));
        GTSensors.instrumentsById().forEach((id, instrument) -> add(smallThings, id, instrument));
        GTBuildingBlocks.cans().forEach((id, can) -> add(smallThings, id, can));
        add(smallThings, GTFood.EMPTY_CAN_ID, GTFood.EMPTY_CAN);
        GTPaint.cans().forEach((id, can) -> add(smallThings, id, can));
        GTWoodenBuckets.byId().forEach((id, bucket) -> add(smallThings, id, bucket));
        for (GTStorage.Key key : GTStorage.Key.values()) add(smallThings, key.originalId(), key.item());
        items.put(SMALL_THINGS, smallThings);

        Map<Integer, Item> technological = new HashMap<>();
        GTExtruderShapes.all().forEach((heat, shapes) ->
                shapes.forEach((shape, item) -> technological.put(shape.originalId(heat), item.get())));
        GTTechnology.entries().forEach(entry -> add(technological, entry.id(), GTTechnology.get(entry.id())));
        GTGadgets.technological().forEach((id, item) -> add(technological, id, item));
        GTLogistics.covers().forEach((entry, item) -> add(technological, entry.number(), item));
        items.put(TECHNOLOGICAL, technological);

        Map<Integer, Item> selectorTags = new HashMap<>();
        for (int number = 0; number < GTSelectorTags.all().size(); number++) selectorTags.put(number, GTSelectorTags.all().get(number).get());
        items.put(GTSelectorTags.ORIGINAL_ID, selectorTags);

        GTRocks.rocks().forEach((rock, shapes) -> {
            Map<Integer, Item> blocks = new HashMap<>();
            for (RockShape shape : RockShape.values()) blocks.put(shape.originalMeta(), shapes.get(shape).asItem());
            items.put(rock.originalId(), blocks);
        });
        items.putAll(GTSlabs.byOriginalId());
        GTClayware.byOriginalId().forEach((id, item) -> {
            int separator = id.lastIndexOf(':');
            add(items.get(id.substring(0, separator)), Integer.parseInt(id.substring(separator + 1)), item);
        });
        for (int kind = 0; kind < GTPipelines.pipelines().size(); kind++) {
            add(items.computeIfAbsent(GTPipelines.ORIGINAL_PIPELINES, name -> new HashMap<>()), kind, GTPipelines.pipelines().get(kind));
        }
        for (int kind = 0; kind < GTPowerItems.longDistanceWires().size(); kind++) {
            add(items.computeIfAbsent(GTPowerItems.ORIGINAL_WIRES, name -> new HashMap<>()), kind, GTPowerItems.longDistanceWires().get(kind).block());
        }
        items.putAll(GTTrees.byOriginalId());
        GTReactors.suitByOriginalName().forEach((name, piece) -> items.put(name, Map.of(0, piece)));
        items.putAll(GTSuits.byOriginalId());
        GTGround.byOriginalId().forEach((name, own) -> items.merge(name, own, GTGround::join));
        items.putAll(GTPlants.byOriginalId());
        GTFood.byOriginalId().forEach((name, own) -> items.merge(name, own, GTGround::join));
        GTBales.byOriginalId().forEach((name, own) -> items.merge(name, own, GTGround::join));
        items.putAll(GTBuildingBlocks.byOriginalId());
        GTBees.byOriginalId().forEach((name, own) -> items.merge(name, own, GTGround::join));
        GTBottles.byId().forEach((id, bottle) -> add(items.computeIfAbsent(GTBottles.ORIGINAL_ID, name -> new HashMap<>()), id, bottle));
        GTBooks.byId().forEach((id, book) -> add(items.computeIfAbsent(GTBooks.ORIGINAL_ID, name -> new HashMap<>()), id, book));
        add(items.get(GTBottles.ORIGINAL_ID), GTBottles.MERCURY, GTTanks.MERCURY_BOTTLE);
        items.putAll(GTMiscBlocks.byOriginalId());
        GTWoods.byOriginalId().forEach((id, woods) -> woods.forEach((meta, item) -> add(items.computeIfAbsent(id, name -> new HashMap<>()), meta, item)));
        add(items.computeIfAbsent(PLANKS, name -> new HashMap<>()), GTStorageBlocks.EMPTY_CRATE_META, GTStorageBlocks.EMPTY_CRATE);
        add(items.computeIfAbsent(PLANKS + ".fireproof", name -> new HashMap<>()), GTStorageBlocks.EMPTY_CRATE_META, GTStorageBlocks.FIREPROOF_EMPTY_CRATE);
        return Map.copyOf(items);
    }

    private static Map<Integer, Item> machines() {
        Map<Integer, Item> machines = new HashMap<>();
        GTMachines.all().forEach(block -> add(machines, block.get().definition().id(), block));
        GTSteamMachines.all().forEach(block -> add(machines, block.get().definition().id(), block));
        GTBurners.all().forEach(block -> add(machines, block.get().definition().id(), block));
        GTCrucibles.all().forEach(block -> add(machines, block.get().definition().id(), block));
        GTTanks.byId().forEach((id, block) -> add(machines, id, block));
        GTCells.byId().forEach((id, block) -> add(machines, id, block));
        GTSmallTanks.byId().forEach((id, block) -> add(machines, id, block));
        GTExplosives.byId().forEach((id, block) -> add(machines, id, block));
        GTMassStorage.byId().forEach((id, block) -> add(machines, id, block));
        GTRotation.all().forEach((definition, block) -> add(machines, definition.id(), block));
        GTItemPipes.pipes().forEach(pipe -> add(machines, pipe.get().type().definition().id(), pipe));
        GTHoppers.hoppers().forEach(hopper -> add(machines, hopper.get().definition().id(), hopper));
        GTPipelines.machines().forEach(block -> add(machines, block.get().definition().id(), block));
        GTWires.wires().forEach(wire -> add(machines, wire.get().type().definition().id(), wire));
        add(machines, GTLaserWire.WIRE.get().definition().id(), GTLaserWire.WIRE);
        GTRedstoneWires.wires().forEach(wire -> add(machines, wire.get().type().definition().id(), wire));
        GTElectric.machines().forEach(block -> add(machines, block.get().definition().id(), block));
        GTElectric.batteries().forEach(battery -> add(machines, battery.get().type().definition().id(), battery));
        GTReactors.byId().forEach((id, block) -> add(machines, id, block));
        GTSensors.byId().forEach((id, block) -> add(machines, id, block));
        GTComputers.switches().forEach(block -> add(machines, block.get().definition().id(), block));
        GTFluxMachines.machines().forEach(block -> add(machines, block.get().definition().id(), block));
        GTPowerItems.machines().forEach(block -> add(machines, block.get().definition().id(), block));
        GTPowerItems.cells().forEach(cell -> add(machines, cell.get().type().definition().id(), cell));
        GTStorage.byId().forEach((id, block) -> add(machines, id, block));
        GTMultiblocks.parts().forEach((id, part) -> add(machines, id, part));
        GTMultiblocks.mains().forEach((id, main) -> add(machines, id, main));
        GTLogistics.byId().forEach((id, block) -> add(machines, id, block));
        GTExtenders.all().forEach((id, block) -> add(machines, id, block));
        // Clayware adds those that a furnace makes.
        GTHandwork.byId().forEach((id, block) -> { if (!GTClayware.byOriginalId().containsKey(MACHINES + ":" + id)) add(machines, id, block); });
        add(machines, GTTrees.SAP_BAG_ID, GTTrees.SAP_BAG);
        add(machines, GTFood.SANDWICH_ID, GTFood.SANDWICH_BLOCK);
        GTBushes.byMachineId().forEach((id, item) -> add(machines, id, item));
        GTWoods.panels().forEach((id, panel) -> add(machines, id, panel.item()));
        GTBuildingBlocks.byMachineId().forEach((id, item) -> add(machines, id, item));
        GTBees.byMachineId().forEach((id, item) -> add(machines, id, item));
        GTMiscBlocks.byMachineId().forEach((id, item) -> add(machines, id, item));
        for (MortarType type : MortarType.values()) add(machines, type.definition().id(), GTMortars.get(type));
        for (AnvilType type : AnvilType.ALL) add(machines, type.originalId(), GTAnvils.byType().get(type));
        return machines;
    }

    private static void add(Map<Integer, Item> items, int id, ItemLike item) {
        if (items.put(id, item.asItem()) != null) throw new IllegalStateException("Two items with the number " + id);
    }
}
