package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.handwork.DustFunnelBlock;
import gregtech.machine.handwork.GrindstoneBlock;
import gregtech.machine.handwork.VesselBlock;
import gregtech.registry.GTHandwork;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Creates the models and English names of juicers, bowls, pots, grindstones, sifting tables, dust funnels and the mold for
 * coins. What lies in them is drawn by {@code gregtech.client.HandworkRendering}.
 */
public final class HandworkAssets {
    /** Tells an item model how the block was set up, from 0 to 1. See {@code HandworkRendering}. */
    public static final ResourceLocation SETTING = GregTech.id("handwork_setting");
    /** The highest value of any setting. */
    public static final int SETTINGS = 16;

    private static final Set<Direction> HORIZONTAL = EnumSet.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
    private static final Map<String, String> TEXTS = Map.ofEntries(
            Map.entry("recipes", "Recipes: %s"),
            Map.entry("click_top", "No GUI. Click to interact! (Top)"),
            Map.entry("click_top_and_front", "No GUI. Click to interact! (Any but Sides)"),
            Map.entry("magnifying_glass", "Use Magnifying Glass to see Details"),
            Map.entry("pincers", "Use Pincers to extract Items"),
            Map.entry("monkey_wrench", "Use Monkey Wrench to toggle Outputs"),
            Map.entry("usage.juicer", "Rightclick with the Item you want to get Juice from"),
            Map.entry("usage.mixing_bowl", "Place Input in Center, Fill with Fluid on the Rim, then rightclick it"),
            Map.entry("usage.bathing_pot", "Place Input in Center, Fill with Fluid on the Rim, then rightclick it"),
            Map.entry("usage.grindstone", "Click multiple times with the Object to Sharpen or remove Enchantments"),
            Map.entry("usage.grindstone.stone", "Add Sandstone Block in order to be able to use this"),
            Map.entry("usage.sifting_table", "Place Input on Top and rightclick it"),
            Map.entry("usage.dust_funnel", "Turns all differently sized Dusts into the specified Size"),
            Map.entry("usage.coinage_mold", "Place tiny Metal Plate ontop, hammer it and retrieve Coin"),
            Map.entry("usage.coinage_mold.shape", "Use a Chisel in order to select the Shape of the Mold (Doesn't work right now)"));
    private static final Map<String, String> MESSAGES = Map.of(
            "handwork.input", "Input: %s", "handwork.output", "Output: %s", "handwork.no_fluids", "Contains no Fluids",
            "dust_funnel.size", "Outputs in the Size of %s", "dust_funnel.contents", "Contains a Fraction of %s");

    private final Map<ResourceLocation, String> files;

    private HandworkAssets(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        HandworkAssets assets = new HandworkAssets(files);
        GTHandwork.vessels().forEach(vessel -> assets.addSimple(vessel.getId(), vessel(vessel.get())));
        assets.addSimple(GTHandwork.JUICER.getId(), juicer());
        assets.addSimple(GTHandwork.SIFTING_TABLE.getId(), siftingTable());
        assets.addSimple(GTHandwork.COINAGE_MOLD.getId(), coinageMold());
        assets.addGrindstone();
        assets.addDustFunnel();
        ResourceLocation clay = GTHandwork.CLAY_JUICER.getId();
        GeneratedPack.addJson(files, clay.withPrefix("models/item/"), GeneratedPack.flatItemModel(clay.withPrefix("item/")));
        GeneratedPack.addEnglishNames(files, names());
    }

    private static JsonObject names() {
        JsonObject names = new JsonObject();
        GTHandwork.all().forEach(block -> names.addProperty(block.get().getDescriptionId(), block.get().definition().displayName()));
        names.addProperty("item.gregtech.clay_juicer", "Clay Juicer");
        names.addProperty("item.gregtech.clay_juicer.tooltip", "Put in Furnace to harden");
        TEXTS.forEach((key, text) -> names.addProperty("tooltip.gregtech.handwork." + key, text));
        MESSAGES.forEach((key, text) -> names.addProperty("message.gregtech." + key, text));
        return names;
    }

    // Files

    private static ResourceLocation modelOf(ResourceLocation block, String suffix) {
        return block.withPath(path -> "block/handwork/" + path + suffix);
    }

    private void addModel(ResourceLocation id, Shape shape) {
        GeneratedPack.addJson(files, id.withPrefix("models/"), shape.model());
    }

    private void addSimple(ResourceLocation block, Shape shape) {
        ResourceLocation model = modelOf(block, "");
        addModel(model, shape);
        addStates(block, Map.of("", variant(model, 0)));
        GeneratedPack.addJson(files, block.withPrefix("models/item/"), child(model));
    }

    private void addStates(ResourceLocation block, Map<String, JsonObject> variants) {
        JsonObject all = new JsonObject();
        variants.forEach(all::add);
        JsonObject states = new JsonObject();
        states.add("variants", all);
        GeneratedPack.addJson(files, block.withPrefix("blockstates/"), states);
    }

    private static JsonObject variant(ResourceLocation model, int rotation) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        if (rotation != 0) variant.addProperty("y", rotation);
        return variant;
    }

    private static JsonObject child(ResourceLocation model) {
        JsonObject child = new JsonObject();
        child.addProperty("parent", model.toString());
        return child;
    }

    /** An item model that looks different from a setting on. */
    private static void addOverride(JsonObject item, int setting, ResourceLocation model) {
        if (!item.has("overrides")) item.add("overrides", new JsonArray());
        JsonObject predicate = new JsonObject();
        predicate.addProperty(SETTING.toString(), setting / (float) SETTINGS);
        JsonObject override = new JsonObject();
        override.add("predicate", predicate);
        override.addProperty("model", model.toString());
        item.getAsJsonArray("overrides").add(override);
    }

    private void addGrindstone() {
        ResourceLocation block = GTHandwork.GRINDSTONE.getId();
        ResourceLocation empty = modelOf(block, "_empty");
        ResourceLocation ready = modelOf(block, "");
        addModel(empty, grindstone(false));
        addModel(ready, grindstone(true));
        Map<String, JsonObject> variants = new LinkedHashMap<>();
        for (Direction facing : GrindstoneBlock.FACING.getPossibleValues()) {
            for (int stone : GrindstoneBlock.STONE.getPossibleValues()) {
                variants.put("facing=" + facing.getName() + ",stone=" + stone,
                        variant(stone == 0 ? empty : ready, facing.getAxis() == Direction.Axis.Z ? 0 : 90));
            }
        }
        addStates(block, variants);
        JsonObject item = child(empty);
        addOverride(item, 1, ready);
        GeneratedPack.addJson(files, block.withPrefix("models/item/"), item);
    }

    private void addDustFunnel() {
        ResourceLocation block = GTHandwork.DUST_FUNNEL.getId();
        Map<String, JsonObject> variants = new LinkedHashMap<>();
        JsonObject item = child(modelOf(block, "_0"));
        for (int size : DustFunnelBlock.SIZE.getPossibleValues()) {
            ResourceLocation model = modelOf(block, "_" + size);
            addModel(model, dustFunnel(size));
            variants.put("size=" + size, variant(model, 0));
            if (size > 0) addOverride(item, size, model);
        }
        addStates(block, variants);
        GeneratedPack.addJson(files, block.withPrefix("models/item/"), item);
    }

    // Shapes

    /** A model that is put together box by box. All pictures come from one folder. */
    private static final class Shape {
        private final String folder;
        private final JsonObject textures = new JsonObject();
        private final JsonArray elements = new JsonArray();

        /** @param particle what flies around when it breaks */
        private Shape(String folder, String particle) {
            this.folder = folder;
            textures.addProperty("particle", locationOf(particle));
        }

        private String locationOf(String picture) {
            return GregTech.id("block/machine/handwork/" + folder + "/" + picture).toString();
        }

        /** @param picture for each side, such as {@code colored/top}. Coloured ones take the colour of the material */
        private Shape box(ModelBox box, boolean isTinted, Function<Direction, String> picture) {
            box.sides().forEach(side -> textures.addProperty(picture.apply(side).replace('/', '_'), locationOf(picture.apply(side))));
            elements.add(box.element(side -> "#" + picture.apply(side).replace('/', '_'), isTinted, false));
            return this;
        }

        private Shape colored(ModelBox box, Function<Direction, String> picture) {
            return box(box, true, side -> "colored/" + picture.apply(side));
        }

        private Shape overlay(ModelBox box, Function<Direction, String> picture) {
            return box(box, false, side -> "overlay/" + picture.apply(side));
        }

        private JsonObject model() {
            JsonObject model = new JsonObject();
            model.addProperty("parent", "minecraft:block/block");
            model.addProperty("render_type", "minecraft:cutout");
            model.add("textures", textures);
            model.add("elements", elements);
            return model;
        }
    }

    /** The four walls of something hollow, each with a side that faces inwards, and its floor. */
    private static Shape addHollow(Shape shape, Set<String> overlaid, int rim, int bottom, int floor, int top) {
        int end = 16 - rim;
        int thickness = 2;
        for (Direction outwards : HORIZONTAL) {
            for (Direction side : EnumSet.of(outwards, outwards.getOpposite(), Direction.UP)) {
                ModelBox wall = new ModelBox(outwards == Direction.EAST ? end - thickness : rim, bottom, outwards == Direction.SOUTH ? end - thickness : rim,
                        outwards == Direction.WEST ? rim + thickness : end, top, outwards == Direction.NORTH ? rim + thickness : end, Set.of(side));
                addBoth(shape, overlaid, wall, side == Direction.UP ? "top" : side == outwards ? "sides" : "insides");
            }
        }
        return addBoth(shape, overlaid, new ModelBox(rim, bottom, rim, end, floor, end, Set.of(Direction.UP)), "top");
    }

    /** One picture, with the one above it if there is any. */
    private static Shape addBoth(Shape shape, Set<String> overlaid, ModelBox box, String picture) {
        shape.colored(box, side -> picture);
        return overlaid.contains(picture) ? shape.overlay(box, side -> picture) : shape;
    }

    private static Shape vessel(VesselBlock vessel) {
        Set<String> overlaid = switch (vessel.kind()) {
            case BOWL -> Set.of("bottom", "insides", "sides", "top");
            case POT -> Set.of();
            case WOODEN_POT -> Set.of("sides");
        };
        Shape shape = new Shape(vessel.kind().textures(), "colored/sides");
        int bottom = vessel.isTable() ? 8 : 0;
        addHollow(shape, overlaid, 0, bottom, bottom + 2, bottom + 8);
        if (!vessel.isTable()) return addBoth(shape, overlaid, new ModelBox(0, 0, 0, 16, 2, 16, Set.of(Direction.DOWN)), "bottom");
        Set<Direction> visible = EnumSet.complementOf(EnumSet.of(Direction.UP));
        return shape.overlay(new ModelBox(0, 0, 0, 16, 8, 16, visible), side -> side == Direction.DOWN ? "tablebottom" : "tableside");
    }

    private static Shape juicer() {
        Shape shape = addHollow(new Shape("juicer", "colored/sides"), Set.of(), 2, 0, 1, 4);
        return shape.colored(new ModelBox(2, 0, 2, 14, 1, 14, Set.of(Direction.DOWN)), side -> "bottom")
                .colored(new ModelBox(6, 0, 6, 10, 7, 10, EnumSet.complementOf(EnumSet.of(Direction.DOWN))),
                        side -> side == Direction.UP ? "middletop" : "middleside");
    }

    private static Shape grindstone(boolean hasStone) {
        Shape shape = new Shape("grindstone", "colored/legs")
                .colored(new ModelBox(0, 0, 0, 16, 2, 16, ModelBox.ALL), side -> "bottom")
                .colored(new ModelBox(5, 0, 5, 6, 11, 11, ModelBox.ALL), side -> "legs")
                .colored(new ModelBox(10, 0, 5, 11, 11, 11, ModelBox.ALL), side -> "legs")
                .colored(new ModelBox(3, 8, 7, 13, 10, 9, ModelBox.ALL), side -> "axle");
        return hasStone ? shape.overlay(new ModelBox(6, 3, 2, 10, 15, 14, ModelBox.ALL), side -> "stone") : shape;
    }

    private static Shape siftingTable() {
        Shape shape = new Shape("sifting_table", "colored/legs");
        for (int x : new int[] {0, 14}) {
            for (int z : new int[] {0, 14}) shape.colored(new ModelBox(x, 0, z, x + 2, 13, z + 2, ModelBox.ALL), side -> "legs");
        }
        Set<Direction> vertical = EnumSet.of(Direction.UP, Direction.DOWN);
        ModelBox frame = new ModelBox(0, 10, 0, 16, 12, 16, HORIZONTAL);
        ModelBox sieve = new ModelBox(0, 10, 0, 16, 12, 16, vertical);
        shape.colored(frame, side -> "border").colored(sieve, side -> "grid").overlay(sieve, side -> "grid");
        // The same from inside, because one can look through the holes.
        for (Direction side : HORIZONTAL) {
            int x = side == Direction.WEST ? 16 : 0;
            int z = side == Direction.NORTH ? 16 : 0;
            boolean isAlongX = side.getAxis() == Direction.Axis.Z;
            shape.colored(new ModelBox(isAlongX ? 0 : x, 10, isAlongX ? z : 0, isAlongX ? 16 : x, 12, isAlongX ? z : 16, Set.of(side)), any -> "border");
        }
        for (int height : new int[] {10, 12}) {
            ModelBox inside = new ModelBox(0, height, 0, 16, height, 16, Set.of(height == 10 ? Direction.UP : Direction.DOWN));
            shape.colored(inside, side -> "grid").overlay(inside, side -> "grid");
        }
        return shape.colored(new ModelBox(0, 2, 0, 16, 5, 16, ModelBox.ALL), side -> "plate");
    }

    /** The larger the pieces, the wider the pipe. */
    private static Shape dustFunnel(int size) {
        Function<Direction, String> pictures = side -> side == Direction.DOWN ? "bottom" : "sides";
        Set<Direction> notUp = EnumSet.complementOf(EnumSet.of(Direction.UP));
        ModelBox top = new ModelBox(0, 8, 0, 16, 16, 16, Set.of(Direction.UP));
        Shape shape = new Shape("dust_funnel", "colored/sides")
                .colored(new ModelBox(0, 8, 0, 16, 16, 16, notUp), pictures)
                .colored(top, side -> "top").colored(top, side -> "hole")
                .colored(new ModelBox(2 + size, 0, 2 + size, 14 - size, 8, 14 - size, notUp), pictures);
        for (int x : new int[] {0, 14}) {
            for (int z : new int[] {0, 14}) shape.colored(new ModelBox(x, 0, z, x + 2, 8, z + 2, notUp), pictures);
        }
        return shape;
    }

    private static Shape coinageMold() {
        Shape shape = new Shape("mold_coinage", "colored/side")
                .colored(new ModelBox(0, 0, 0, 16, 12, 16, ModelBox.ALL), side -> side == Direction.UP ? "top" : side == Direction.DOWN ? "bottom" : "side")
                .colored(new ModelBox(4, 12, 4, 12, 14, 12, HORIZONTAL), side -> "side")
                .colored(new ModelBox(4, 12, 4, 12, 14, 12, Set.of(Direction.UP)), side -> "hole");
        // The four inner sides of the ring.
        shape.colored(new ModelBox(11, 12, 5, 11, 14, 11, Set.of(Direction.WEST)), side -> "side");
        shape.colored(new ModelBox(5, 12, 11, 11, 14, 11, Set.of(Direction.NORTH)), side -> "side");
        shape.colored(new ModelBox(5, 12, 5, 5, 14, 11, Set.of(Direction.EAST)), side -> "side");
        return shape.colored(new ModelBox(5, 12, 5, 11, 14, 5, Set.of(Direction.SOUTH)), side -> "side");
    }
}
