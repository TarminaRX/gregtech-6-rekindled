package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.storage.mass.MassStorageBlock;
import gregtech.machine.storage.shelf.OpenShelfBlock;
import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
import gregtech.registry.GTMassStorage;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Creates the block states, models and names of mass storage, bookshelves and bottle crates. Their contents are added by the
 * {@code client} package.
 */
final class MassStorageAssets {
    private static final int DEGREES_FROM_SOUTH_TO_NORTH = 180;
    private static final Set<Direction> FRONT_AND_BACK = EnumSet.of(Direction.NORTH, Direction.SOUTH);
    private static final Set<Direction> NOT_BESIDE = EnumSet.complementOf(EnumSet.of(Direction.EAST, Direction.WEST));

    /** With the front to the north or south. */
    private static final List<ModelBox> BOOKSHELF = List.of(
            new ModelBox(0, 0, 0, 16, 1, 16, ModelBox.ALL),
            new ModelBox(0, 15, 0, 16, 16, 16, ModelBox.ALL),
            new ModelBox(0, 1, 0, 1, 15, 16, ModelBox.ALL),
            new ModelBox(15, 1, 0, 16, 15, 16, ModelBox.ALL),
            new ModelBox(1, 1, 7, 15, 15, 9, FRONT_AND_BACK),
            new ModelBox(1, 7, 1, 15, 9, 15, NOT_BESIDE));
    private static final List<ModelBox> BOTTLE_CRATE = List.of(
            new ModelBox(1, 0, 1, 15, 1, 15, ModelBox.ALL),
            new ModelBox(1, 1, 5, 15, 5, 6, ModelBox.ALL),
            new ModelBox(1, 1, 10, 15, 5, 11, ModelBox.ALL),
            new ModelBox(5, 1, 1, 6, 4, 15, ModelBox.ALL),
            new ModelBox(10, 1, 1, 11, 4, 15, ModelBox.ALL),
            new ModelBox(0, 0, 0, 1, 8, 16, ModelBox.ALL),
            new ModelBox(15, 0, 0, 16, 8, 16, ModelBox.ALL),
            new ModelBox(1, 5, 0, 15, 7, 1, ModelBox.ALL),
            new ModelBox(1, 5, 15, 15, 7, 16, ModelBox.ALL));
    private static final List<ModelBox> CUBE = List.of(new ModelBox(0, 0, 0, 16, 16, 16, ModelBox.ALL));

    private MassStorageAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        for (MassStorageBlock.Kind kind : MassStorageBlock.Kind.values()) {
            addMassStorageModel(files, kind, false);
            addMassStorageModel(files, kind, true);
        }
        GTMassStorage.massStorages().forEach(block -> {
            JsonObject variants = new JsonObject();
            for (boolean isTaped : new boolean[] {false, true}) {
                addTurned(variants, "," + MassStorageBlock.TAPED.getName() + "=" + isTaped, massStorageModel(block.get().kind(), isTaped));
            }
            CrucibleAssets.addBlock(files, block, variants, massStorageModel(block.get().kind(), false));
            addName(names, block, block.get());
        });
        addInserter(files, names);
        for (boolean isMetal : new boolean[] {false, true}) {
            addFrame(files, "bookshelf", isMetal, BOOKSHELF);
            addFrame(files, "bottle_crate", isMetal, BOTTLE_CRATE);
        }
        GTMassStorage.bookshelves().forEach(block -> addShelf(files, names, block, "bookshelf"));
        GTMassStorage.bottleCrates().forEach(block -> addShelf(files, names, block, "bottle_crate"));
        GTMassStorage.tapesById().values().forEach(tape -> GeneratedPack.addJson(files, tape.getId().withPrefix("models/item/"),
                GeneratedPack.flatItemModel(tape.getId().withPrefix("item/"))));
        addTexts(names);
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addName(JsonObject names, DeferredBlock<?> block, MachineBlock machine) {
        names.addProperty(block.get().getDescriptionId(), machine.definition().displayName());
    }

    static ResourceLocation massStorageModel(MassStorageBlock.Kind kind, boolean isTaped) {
        return GregTech.id("block/mass_storage/" + kind.name().toLowerCase(Locale.ROOT) + (isTaped ? "_taped" : ""));
    }

    private static void addMassStorageModel(Map<ResourceLocation, String> files, MassStorageBlock.Kind kind, boolean isTaped) {
        String folder = "block/machine/mass_storage/" + kind.name().toLowerCase(Locale.ROOT);
        JsonObject textures = new JsonObject();
        for (String layer : List.of("colored", "overlay")) {
            for (String side : List.of("bottom", "top", "front", "back", "side")) {
                textures.addProperty(layer + "_" + side, GregTech.id(folder + "/" + layer + "/" + side).toString());
            }
        }
        Function<Direction, String> pictures = side -> switch (side) {
            case DOWN -> "bottom";
            case UP -> "top";
            case NORTH -> "front";
            case SOUTH -> "back";
            default -> "side";
        };
        List<JsonObject> elements = new ArrayList<>();
        elements.add(CUBE.getFirst().element(side -> "#colored_" + pictures.apply(side), true, false));
        elements.add(CUBE.getFirst().element(side -> "#overlay_" + pictures.apply(side), false, false));
        if (isTaped) {
            textures.addProperty("tape", GregTech.id("block/mass_storage/duct_tape").toString());
            elements.add(CUBE.getFirst().element(side -> "#tape", false, false));
        }
        textures.addProperty("particle", "#colored_side");
        addModel(files, massStorageModel(kind, isTaped), textures, elements);
    }

    private static void addInserter(Map<ResourceLocation, String> files, JsonObject names) {
        JsonObject textures = new JsonObject();
        textures.addProperty("tinted", GregTech.id("block/machine/storage_inserter/colored/sides").toString());
        textures.addProperty("overlay", GregTech.id("block/machine/storage_inserter/overlay/sides").toString());
        JsonObject content = new JsonObject();
        content.addProperty("parent", GregTech.id("block/tinted_cube").toString());
        content.add("textures", textures);
        ResourceLocation model = GregTech.id("block/storage_inserter");
        GeneratedPack.addJson(files, model.withPrefix("models/"), content);
        JsonObject variants = new JsonObject();
        variants.add("", variant(model, Direction.NORTH));
        CrucibleAssets.addBlock(files, GTMassStorage.STORAGE_INSERTER, variants, model);
        names.addProperty(GTMassStorage.STORAGE_INSERTER.get().getDescriptionId(), GTMassStorage.STORAGE_INSERTER.get().definition().displayName());
    }

    /** What all of planks, or all of metal, have in common. */
    private static void addFrame(Map<ResourceLocation, String> files, String name, boolean isMetal, List<ModelBox> boxes) {
        List<JsonObject> elements = new ArrayList<>();
        boxes.forEach(box -> elements.add(box.element(side -> "#base", isMetal, false)));
        if (isMetal) boxes.forEach(box -> elements.add(box.element(side -> "#overlay", false, false)));
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", "#base");
        addModel(files, frame(name, isMetal), textures, elements);
    }

    private static ResourceLocation frame(String name, boolean isMetal) {
        return GregTech.id("block/" + name + "/" + (isMetal ? "metal_frame" : "wooden_frame"));
    }

    private static void addShelf(Map<ResourceLocation, String> files, JsonObject names, DeferredBlock<? extends OpenShelfBlock> block, String name) {
        OpenShelfBlock shelf = block.get();
        JsonObject textures = new JsonObject();
        ResourceLocation model;
        if (shelf.wood() != null) {
            textures.addProperty("base", shelf.wood().texture());
            model = GregTech.id("block/" + name + "/of_" + shelf.wood().name());
        } else {
            String set = ResourceNames.toSnakeCase(MaterialCatalog.get().material(shelf.definition().parameters().getString("gt.material")).blockTextureSet());
            String casing = GregTech.id("block/material/" + set + "/casing_machine").toString();
            textures.addProperty("base", casing);
            textures.addProperty("overlay", casing + "_overlay");
            model = GregTech.id("block/" + name + "/of_metal/" + set);
        }
        JsonObject content = new JsonObject();
        content.addProperty("parent", frame(name, shelf.wood() == null).toString());
        content.add("textures", textures);
        GeneratedPack.addJson(files, model.withPrefix("models/"), content);
        JsonObject variants = new JsonObject();
        addTurned(variants, "", model);
        CrucibleAssets.addBlock(files, block, variants, model);
        addName(names, block, shelf);
    }

    private static void addTurned(JsonObject variants, String otherProperties, ResourceLocation model) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            variants.add(MachineBlock.FACING.getName() + "=" + facing.getName() + otherProperties, variant(model, facing));
        }
    }

    private static JsonObject variant(ResourceLocation model, Direction facing) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        int turned = ((int) facing.toYRot() + DEGREES_FROM_SOUTH_TO_NORTH) % 360;
        if (turned != 0) variant.addProperty("y", turned);
        return variant;
    }

    private static void addModel(Map<ResourceLocation, String> files, ResourceLocation model, JsonObject textures, List<JsonObject> elements) {
        JsonArray all = new JsonArray();
        elements.forEach(all::add);
        JsonObject content = new JsonObject();
        content.addProperty("parent", "minecraft:block/block");
        content.addProperty("render_type", "minecraft:cutout");
        content.add("textures", textures);
        content.add("elements", all);
        GeneratedPack.addJson(files, model.withPrefix("models/"), content);
    }

    private static void addTexts(JsonObject names) {
        names.addProperty("itemGroup.gregtech.mass_storage", "Storage");
        Map.of("tape", "Tape", "duct_tape", "Duct Tape", "brain_tape", "BrainTech Aerospace Advanced Reinforced Duct Tape FAL-84").forEach((path, name) -> {
            names.addProperty("item.gregtech." + path, name);
            names.addProperty("item.gregtech.used_" + path, name);
        });
        Map.ofEntries(
                Map.entry("tape.full", "Full Roll"),
                Map.entry("tape.used", "Used Roll"),
                Map.entry("tape.fixes", "Can fix anything!*"),
                Map.entry("tape.uses", "Remaining Uses: %s"),
                Map.entry("tape.unstackable", "Not usable when stacked!"),
                Map.entry("mass_storage.contents", "%s: %s"),
                Map.entry("mass_storage.capacity", "Can store Items of one Type, Capacity: %s"),
                Map.entry("mass_storage.crafting_tables", "Can be used adjacent to Advanced Crafting Tables"),
                Map.entry("mass_storage.pincers", "Use Pincers to extract Items"),
                Map.entry("mass_storage.cutter", "Use Cutter to toggle Modes"),
                Map.entry("mass_storage.screwdriver", "Use Screwdriver to toggle Modes"),
                Map.entry("mass_storage.monkey_wrench", "Use Monkey Wrench to toggle automatic Outputs"),
                Map.entry("mass_storage.soft_hammer", "Use Soft Hammer to Reset"),
                Map.entry("mass_storage.tape", "Use Duct Tape to do anything Duct Tape can do!"),
                Map.entry("mass_storage.untape", "Use Scissors or a Knife to remove Tape"),
                Map.entry("mass_storage.magnifying_glass", "Use Magnifying Glass to see Details"),
                Map.entry("mass_storage.wrench", "Use Wrench to set Facing"),
                Map.entry("mass_storage.click", "No GUI. Click to interact!")
        ).forEach((key, text) -> names.addProperty("tooltip.gregtech." + key, text));
        Map.ofEntries(
                Map.entry("contains", "Contains: %s %s"),
                Map.entry("empty", "Storage is empty"),
                Map.entry("fills_nothing", "Won't fill Inventories below"),
                Map.entry("fills_below", "Will fill Inventories below"),
                Map.entry("filter_stays", "Filter stays when empty"),
                Map.entry("filter_resets", "Filter resets when empty"),
                Map.entry("keeps_overflow", "Won't emit Overflow"),
                Map.entry("emits_overflow", "Will emit Overflow to Inventories below"),
                Map.entry("taped", "Will keep content when harvested."),
                Map.entry("too_little_tape", "Not enough Tape left to contain the Items!")
        ).forEach((key, text) -> names.addProperty("message.gregtech.mass_storage." + key, text));
    }
}
