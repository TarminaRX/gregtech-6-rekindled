package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.storage.ChestBlock;
import gregtech.machine.storage.ContainerBlock;
import gregtech.machine.storage.DungeonLoot;
import gregtech.machine.storage.SafeBlock;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTStorage;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Creates the models and English names of chests, safes, drawers, lockers, crafting tables, garbage bins and keys.
 *
 * <p>There are 60 metals of nearly everything. They share their models, and the client tints them. Some metals glow,
 * for which there is a second set.
 */
final class ContainerAssets {
    private static final ResourceLocation CRATE = GregTech.id("block/storage/crate");
    private static final int BLOCK = 16;
    private static final Map<ChestBlock.Look, ResourceLocation> CHEST_PARTICLES = Map.of(
            ChestBlock.Look.METALCHEST, GregTech.id("block/machine/safe/colored/side"),
            ChestBlock.Look.WOODCHEST, ResourceLocation.withDefaultNamespace("block/oak_planks"),
            ChestBlock.Look.LOOTCHEST, ResourceLocation.withDefaultNamespace("block/mossy_cobblestone"));

    /**
     * A block with a front.
     *
     * @param folder   where its textures are
     * @param overlaid the pictures of which there is something above the colour. The others are transparent in the original
     * @param hasTop   whether top and bottom have pictures of their own
     * @param topFirst whether they are there even if one of them is the front
     */
    private record Look(String folder, Set<String> overlaid, boolean hasTop, boolean topFirst) {
        String pictureOn(Direction side, Direction facing) {
            boolean isVertical = side.getAxis().isVertical();
            String vertical = side == Direction.UP ? "top" : "bottom";
            if (hasTop && topFirst && isVertical) return vertical;
            if (side == facing) return "front";
            if (side == facing.getOpposite()) return "back";
            return hasTop && isVertical ? vertical : "side";
        }
    }

    private static final Look SAFE = new Look("safe", Set.of("front"), false, false);
    private static final Look LOCKED_SAFE = new Look("locked_safe", Set.of("front"), false, false);
    private static final Look UNLOCKED_SAFE = new Look("locked_safe", Set.of(), false, false);
    private static final Look DRAWER = new Look("drawer", Set.of("front"), true, false);
    private static final Look LOCKER = new Look("locker", Set.of("front"), true, true);
    private static final Look CHARGING_LOCKER = new Look("charging_locker", Set.of("front"), true, true);
    private static final Look TABLE = new Look("advanced_crafting_table", Set.of("front", "back"), true, true);
    private static final Look CHARGING_TABLE = new Look("charging_crafting_table", Set.of("front", "back"), true, true);

    private ContainerAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addNames(files);
        addChests(files);
        for (boolean glows : new boolean[] {false, true}) {
            addSafes(files, glows);
            addFacing(files, GTStorage.drawers().stream(), DRAWER, glows);
            addFacing(files, GTStorage.lockers().filter(block -> !isCharging(block)), LOCKER, glows);
            addFacing(files, GTStorage.lockers().filter(ContainerAssets::isCharging), CHARGING_LOCKER, glows);
            addFacing(files, GTStorage.craftingTables().filter(block -> !isCharging(block)), TABLE, glows);
            addFacing(files, GTStorage.craftingTables().filter(ContainerAssets::isCharging), CHARGING_TABLE, glows);
        }
        addGarbage(files);
        files.put(GTStorage.LOOT_CRATE.getId().withPath(path -> "blockstates/" + path + ".json"), "{\"variants\":{\"\":{\"model\":\"" + CRATE + "\"}}}");
        files.put(GTStorage.LOOT_CRATE.getId().withPath(path -> "models/item/" + path + ".json"), "{\"parent\":\"" + CRATE + "\"}");
        for (GTStorage.Key key : GTStorage.Key.values()) {
            ResourceLocation id = key.item().getId();
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(id.withPrefix("item/")));
        }
    }

    private static boolean isCharging(DeferredBlock<?> block) {
        return block.getId().getPath().startsWith("charging_");
    }

    // Models

    /** The client draws them. Their models only say what flies around when they break, and how big they are in a hand. */
    private static void addChests(Map<ResourceLocation, String> files) {
        CHEST_PARTICLES.forEach((look, texture) -> {
            JsonObject textures = new JsonObject();
            textures.addProperty("particle", texture.toString());
            JsonObject model = new JsonObject();
            model.add("textures", textures);
            GeneratedPack.addJson(files, chestModel(look).withPrefix("models/"), model);
        });
        GTStorage.chests().forEach(chest -> {
            JsonObject variants = new JsonObject();
            variants.add("", RotationAssets.variant(chestModel(chest.get().look())));
            CrucibleAssets.addBlock(files, chest, variants, ResourceLocation.withDefaultNamespace("item/chest"));
        });
    }

    private static ResourceLocation chestModel(ChestBlock.Look look) {
        return GregTech.id("block/machine/" + look.texture());
    }

    private static boolean glows(ContainerBlock block) {
        String material = block.definition().parameters().getString("gt.material");
        return MaterialCatalog.get().materials().stream().filter(candidate -> candidate.name().equals(material))
                .anyMatch(candidate -> candidate.hasTag(MaterialTags.GLOWING));
    }

    private static void addSafes(Map<ResourceLocation, String> files, boolean glows) {
        String closed = "," + SafeBlock.OPEN.getName() + "=false";
        String open = "," + SafeBlock.OPEN.getName() + "=true";
        for (boolean hasLock : new boolean[] {false, true}) {
            JsonObject variants = new JsonObject();
            for (Direction facing : SafeBlock.FACING.getPossibleValues()) {
                variants.add(RotationAssets.key(facing) + closed, RotationAssets.variant(addModel(files, hasLock ? LOCKED_SAFE : SAFE, "", facing, glows)));
                variants.add(RotationAssets.key(facing) + open, RotationAssets.variant(hasLock
                        ? addModel(files, UNLOCKED_SAFE, "_open", facing, glows) : addModel(files, SAFE, "", facing, glows)));
            }
            Look look = hasLock ? LOCKED_SAFE : SAFE;
            RotationAssets.addBlocks(files, GTStorage.safes().filter(safe -> safe.get().hasLock() == hasLock && glows(safe.get()) == glows),
                    variants, modelName(look, "", Direction.NORTH, glows));
        }
    }

    private static void addFacing(Map<ResourceLocation, String> files, Stream<? extends DeferredBlock<? extends ContainerBlock>> blocks, Look look, boolean glows) {
        JsonObject variants = new JsonObject();
        List<? extends DeferredBlock<? extends ContainerBlock>> all = blocks.filter(block -> glows(block.get()) == glows).toList();
        if (all.isEmpty()) return;
        for (Direction facing : all.getFirst().get().facingProperty().getPossibleValues()) {
            variants.add(RotationAssets.key(facing), RotationAssets.variant(addModel(files, look, "", facing, glows)));
        }
        RotationAssets.addBlocks(files, all.stream(), variants, modelName(look, "", Direction.NORTH, glows));
    }

    private static String modelName(Look look, String suffix, Direction facing, boolean glows) {
        return look.folder + "/" + facing.getName() + suffix + (glows ? "_glowing" : "");
    }

    private static ResourceLocation addModel(Map<ResourceLocation, String> files, Look look, String suffix, Direction facing, boolean glows) {
        String colored = look.folder + "/colored" + suffix + "/";
        String overlay = look.folder + "/overlay" + suffix + "/";
        Set<Direction> overlaid = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) if (look.overlaid.contains(look.pictureOn(side, facing))) overlaid.add(side);
        List<JsonObject> elements = new ArrayList<>();
        elements.add(new ModelBox(0, 0, 0, BLOCK, BLOCK, BLOCK, ModelBox.ALL)
                .element(side -> RotationAssets.texture(colored + look.pictureOn(side, facing)), true, glows));
        // The game refuses a model with an element that has no side at all.
        if (!overlaid.isEmpty()) elements.add(new ModelBox(0, 0, 0, BLOCK, BLOCK, BLOCK, overlaid)
                .element(side -> RotationAssets.texture(overlay + look.pictureOn(side, facing)), false, false));
        return RotationAssets.addModel(files, modelName(look, suffix, facing, glows), colored + "side", elements);
    }

    /** A bin is a bucket with a lid, and a dump is a whole block. */
    private static void addGarbage(Map<ResourceLocation, String> files) {
        ModelBox lid = new ModelBox(0, 12, 0, BLOCK, BLOCK, BLOCK, ModelBox.ALL);
        ModelBox bucket = new ModelBox(1, 0, 1, 15, 12, 15, EnumSet.complementOf(EnumSet.of(Direction.UP)));
        addPlain(files, GTStorage.GARBAGE_BIN, Set.of("top", "bottom", "side"), List.of(lid, bucket));
        addPlain(files, GTStorage.GARBAGE_DUMP, Set.of("bottom", "side"), List.of(new ModelBox(0, 0, 0, BLOCK, BLOCK, BLOCK, ModelBox.ALL)));
    }

    private static void addPlain(Map<ResourceLocation, String> files, DeferredBlock<?> block, Set<String> overlaid, List<ModelBox> boxes) {
        String folder = block.getId().getPath();
        List<JsonObject> elements = boxes.stream().flatMap(box -> {
            Set<Direction> pictured = EnumSet.noneOf(Direction.class);
            box.sides().stream().filter(side -> overlaid.contains(sideName(side))).forEach(pictured::add);
            return Stream.of(box.element(side -> RotationAssets.texture(folder + "/colored/" + sideName(side)), true, false),
                    new ModelBox(box.fromX(), box.fromY(), box.fromZ(), box.toX(), box.toY(), box.toZ(), pictured)
                            .element(side -> RotationAssets.texture(folder + "/overlay/" + sideName(side)), false, false));
        }).toList();
        JsonObject variants = new JsonObject();
        ResourceLocation model = RotationAssets.addModel(files, folder, folder + "/colored/side", elements);
        variants.add("", RotationAssets.variant(model));
        CrucibleAssets.addBlock(files, block, variants, model);
    }

    private static String sideName(Direction side) {
        return side == Direction.UP ? "top" : side == Direction.DOWN ? "bottom" : "side";
    }

    // Names

    private static void addNames(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTStorage.byId().forEach((id, block) -> names.addProperty(Util.makeDescriptionId("block", block.getId()), GTStorage.definition(id).displayName()));
        for (GTStorage.Key key : GTStorage.Key.values()) names.addProperty(Util.makeDescriptionId("item", key.item().getId()), key.englishName());
        DungeonLoot.VANILLA.forEach(loot -> names.addProperty(loot.translationKey(), loot.englishName()));

        Map.of("chests", "Chests", "safes", "Safes", "crafting_tables", "Crafting Tables", "drawers_and_lockers", "Drawers and Lockers")
                .forEach((tab, name) -> names.addProperty("itemGroup.gregtech." + tab, name));

        tooltip(names, "loot", "Contains Loot of %s");
        tooltip(names, "owner_controlled", "This Block can only be interacted with by its Owner!");
        tooltip(names, "key_controlled", "This Block can only be opened with a Key!");
        tooltip(names, "pincers", "Use Pincers to extract Items");
        tooltip(names, "facing", "Use Wrench to set Facing");
        tooltip(names, "monkey_wrench", "Use Monkey Wrench to toggle Inputs");
        tooltip(names, "screwdriver", "Use Screwdriver to toggle Modes");
        tooltip(names, "crowbar", "Use Crowbar to open this by harvesting");
        tooltip(names, "key", "Can open certain regular Locks");
        tooltip(names, "key.number", "Key ID: %s");
        tooltip(names, "key.blank", "*BLANK*");
        tooltip(names, "garbage_bin.1", "Trash Bin deleting Items & Fluids, or moving them to the Servers Garbage Dump");
        tooltip(names, "garbage_bin.2", "Items & Fluids entering this will be dumped inside the Garbage Dimension");
        tooltip(names, "garbage_bin.3", "You can stop this from operating using a simple Redstone Signal");
        tooltip(names, "garbage_dump.1", "This is where all the Trash Bin Items & Fluids go to");
        tooltip(names, "garbage_dump.2", "Accesses the Garbage Dimension to retrieve Trash.");
        tooltip(names, "garbage_dump.3", "If used properly, people could for example 'donate' Resources.");
        tooltip(names, "admin_only", "Admins have to spawn this in.");
        tooltip(names, "table.plan", "Insert Blueprint or Selector Tag 2 through 9");
        tooltip(names, "table.tidy_up", "Move Crafting Grid content to Storage Slots");
        tooltip(names, "table.flush", "Allow Automation to extract from the Crafting Grid");
        tooltip(names, "table.parked", "This Slot does ABSOLUTELY NOTHING! park Items here!");
        tooltip(names, "table.outbox", "Automation can extract Items you drop into this Slot");

        message(names, "container.access.sided", "Automation-Access: Sided");
        message(names, "container.access.anywhere", "Automation-Access: Anywhere");
        for (Map.Entry<String, String> part : Map.of("top", "4x4", "drawer", "9x4").entrySet()) {
            for (Map.Entry<String, String> state : Map.of("on", "ON", "off", "OFF").entrySet()) {
                message(names, "table.access." + part.getKey() + "." + state.getKey(), part.getValue() + "-Automation-Access: " + state.getValue());
                message(names, "table.filter." + part.getKey() + "." + state.getKey(), part.getValue() + "-Diversity-Filter: " + state.getValue());
            }
        }
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void tooltip(JsonObject names, String key, String text) {
        names.addProperty("tooltip.gregtech.container." + key, text);
    }

    private static void message(JsonObject names, String key, String text) {
        names.addProperty("message.gregtech." + key, text);
    }
}
