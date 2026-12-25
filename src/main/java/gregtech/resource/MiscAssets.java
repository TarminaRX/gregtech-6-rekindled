package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.misc.MagicFieldAbsorberBlock;
import gregtech.block.misc.Supporters;
import gregtech.block.misc.portal.PortalKind;
import gregtech.material.Material;
import gregtech.material.ResourceNames;
import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Creates the models and names of spikes, bars, small portals and the like.
 *
 * <p>Metals share a few models and differ in tint. What lies on the ground is drawn by {@code gregtech.client}. All other
 * texts are in {@code assets/gregtech_misc/lang}.
 */
final class MiscAssets {
    private static final int BLOCK = 16;
    private static final Set<Direction> UPRIGHT = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);

    private final Map<ResourceLocation, String> files;
    private final JsonObject names = new JsonObject();

    private MiscAssets(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        MiscAssets assets = new MiscAssets(files);
        assets.addSpikes();
        assets.addBars();
        assets.addLaidItems();
        assets.addCertificate();
        assets.addLantern();
        assets.addPortals();
        assets.addAbsorber();
        GeneratedPack.addEnglishNames(files, assets.names);
    }

    // Spikes

    /** Needles that get thinner towards their tip: where they are, how thick, and how far they reach from their base. */
    private static final int[][] NEEDLES = {{4, 11, 1, 15}, {3, 10, 3, 11}, {2, 9, 5, 7}};

    private void addSpikes() {
        GTMiscBlocks.spikes().forEach((type, spikes) -> {
            ResourceLocation folder = GregTech.id("block/spikes/" + textureSet(type.material()));
            JsonObject variants = new JsonObject();
            for (Direction base : Direction.values()) {
                ResourceLocation model = folder.withSuffix("/" + base.getName());
                addMetalModel(model, type.material(), wallSpikes(base));
                variants.add("facing=" + base.getName(), RotationAssets.variant(model));
            }
            CrucibleAssets.addBlock(files, spikes.wall(), variants, folder.withSuffix("/down"));
            ResourceLocation block = folder.withSuffix("/block");
            addMetalModel(block, type.material(), spikesAllAround());
            for (var shape : List.of(spikes.block(), spikes.falling())) {
                CrucibleAssets.addBlock(files, shape, single(block), block);
            }
            name(spikes.wall().get().getDescriptionId(), type.displayName() + " Wall Spike");
            name(spikes.block().get().getDescriptionId(), type.displayName() + " Block Spike");
            name(spikes.falling().get().getDescriptionId(), "Falling " + type.displayName() + " Spike Block");
        });
    }

    private static List<ModelBox> wallSpikes(Direction base) {
        Set<Direction> visible = EnumSet.complementOf(EnumSet.of(base));
        Stream<ModelBox> needles = Stream.of(NEEDLES).flatMap(needle -> Stream.of(needle[0], needle[1]).flatMap(first -> Stream.of(needle[0], needle[1])
                .map(second -> standing(base, first, second, needle[2], 1, needle[3], visible))));
        return Stream.concat(Stream.of(standing(base, 0, 0, BLOCK, 0, 2, ModelBox.ALL)), needles).toList();
    }

    /** A square rod that stands on a side of the block. */
    private static ModelBox standing(Direction base, int first, int second, int thickness, int start, int end, Set<Direction> visible) {
        boolean isPositive = base.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        int from = isPositive ? BLOCK - end : start;
        int to = isPositive ? BLOCK - start : end;
        return switch (base.getAxis()) {
            case X -> new ModelBox(from, first, second, to, first + thickness, second + thickness, visible);
            case Y -> new ModelBox(first, from, second, first + thickness, to, second + thickness, visible);
            case Z -> new ModelBox(first, second, from, first + thickness, second + thickness, to, visible);
        };
    }

    private static List<ModelBox> spikesAllAround() {
        Stream<ModelBox> needles = Stream.of(Direction.WEST, Direction.DOWN, Direction.NORTH).flatMap(base -> Stream.of(5, 10).flatMap(first -> Stream.of(5, 10)
                .map(second -> standing(base, first, second, 1, 0, BLOCK, ModelBox.ALL))));
        return Stream.concat(Stream.of(new ModelBox(4, 4, 4, 12, 12, 12, ModelBox.ALL)), needles).toList();
    }

    // Bars

    private void addBars() {
        GTMiscBlocks.bars().forEach((type, bars) -> {
            ResourceLocation folder = GregTech.id("block/bars/" + textureSet(type.material()));
            JsonArray parts = new JsonArray();
            for (Direction side : UPRIGHT) {
                ResourceLocation model = folder.withSuffix("/" + side.getName());
                addMetalModel(model, type.material(), barsOn(side));
                parts.add(part(model, condition(side)));
            }
            for (Direction side : List.of(Direction.NORTH, Direction.SOUTH)) {
                for (Direction other : List.of(Direction.WEST, Direction.EAST)) {
                    ResourceLocation model = folder.withSuffix("/" + side.getName() + "_" + other.getName());
                    int x = other == Direction.WEST ? 0 : BLOCK - 1;
                    int z = side == Direction.NORTH ? 0 : BLOCK - 1;
                    addMetalModel(model, type.material(), List.of(new ModelBox(x, 0, z, x + 1, BLOCK, z + 1, ModelBox.ALL)));
                    JsonArray either = new JsonArray();
                    either.add(condition(side));
                    either.add(condition(other));
                    JsonObject when = new JsonObject();
                    when.add("OR", either);
                    parts.add(part(model, when));
                }
            }
            JsonObject blockState = new JsonObject();
            blockState.add("multipart", parts);
            GeneratedPack.addJson(files, bars.getId().withPrefix("blockstates/"), blockState);
            ResourceLocation item = folder.withSuffix("/item");
            addMetalModel(item, type.material(), List.of(upright(0, 0), upright(15, 0), across(0), across(15), upright(5, 1), upright(10, 1)));
            GeneratedPack.addJson(files, bars.getId().withPrefix("models/item/"), JsonParser.parseString("{\"parent\": \"" + item + "\"}").getAsJsonObject());
            name(bars.get().getDescriptionId(), type.displayName() + " Bars");
        });
    }

    private static ModelBox upright(int x, int gap) {
        return new ModelBox(x, gap, 7, x + 1, BLOCK - gap, 8, ModelBox.ALL);
    }

    private static ModelBox across(int y) {
        return new ModelBox(1, y, 7, BLOCK - 1, y + 1, 8, ModelBox.ALL);
    }

    /** Without the corners, which two sides can share. */
    private static List<ModelBox> barsOn(Direction side) {
        return Stream.of(new int[] {1, 0, 15, 1}, new int[] {1, 15, 15, 16}, new int[] {5, 1, 6, 15}, new int[] {10, 1, 11, 15}).map(box -> {
            int edge = side.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? 0 : BLOCK - 1;
            return side.getAxis() == Direction.Axis.Z ? new ModelBox(box[0], box[1], edge, box[2], box[3], edge + 1, ModelBox.ALL)
                    : new ModelBox(edge, box[1], box[0], edge + 1, box[3], box[2], ModelBox.ALL);
        }).toList();
    }

    private static JsonObject condition(Direction side) {
        JsonObject condition = new JsonObject();
        condition.addProperty(side.getName(), "true");
        return condition;
    }

    private static JsonObject part(ResourceLocation model, JsonObject when) {
        JsonObject part = new JsonObject();
        part.add("when", when);
        part.add("apply", RotationAssets.variant(model));
        return part;
    }

    // Things on the ground

    /** Their models are empty. The client fills them. */
    private void addLaidItems() {
        GTMiscBlocks.laidItems().forEach((kind, block) -> {
            ResourceLocation model = block.getId().withPrefix("block/");
            addEmptyModel(model, kind.texture() + "top");
            GeneratedPack.addJson(files, block.getId().withPrefix("blockstates/"), blockState(single(model)));
            name(block.get().getDescriptionId(), kind.displayName());
        });
        ResourceLocation coin = GTMiscBlocks.COIN.getId().withPrefix("block/");
        addEmptyModel(coin, "block/coin/embossed");
        GeneratedPack.addJson(files, GTMiscBlocks.COIN.getId().withPrefix("blockstates/"), blockState(single(coin)));
        GTMiscBlocks.coinItems().values().forEach(item -> files.put(item.getId().withPath(path -> "models/item/" + path + ".json"), "{\"parent\": \"" + coin + "\"}"));
        name(GTMiscBlocks.COIN.get().getDescriptionId(), "Coin");
    }

    private void addEmptyModel(ResourceLocation model, String particle) {
        GeneratedPack.addJson(files, model.withPrefix("models/"), JsonParser.parseString("""
                {"parent": "minecraft:block/block", "textures": {"particle": "%s"}, "elements": []}""".formatted(GregTech.id(particle))).getAsJsonObject());
    }

    // The rest

    private void addCertificate() {
        JsonObject variants = new JsonObject();
        for (Supporters.Rank rank : Supporters.Rank.values()) {
            for (Direction front : Direction.values()) {
                ResourceLocation model = GregTech.id("block/certificate/" + rank.getSerializedName() + "_" + front.getName());
                Function<Direction, String> texture = side -> side == front.getOpposite() ? "#back" : "#front";
                ModelBox sheet = standing(front.getOpposite(), 1, 1, 14, 0, 1, ModelBox.ALL);
                JsonObject textures = new JsonObject();
                textures.addProperty("back", GregTech.id("block/certificate/none").toString());
                textures.addProperty("front", GregTech.id("block/certificate/" + rank.getSerializedName()).toString());
                textures.addProperty("particle", "#back");
                addModel(model, textures, "cutout", List.of(sheet.element(texture, false, false)));
                variants.add("facing=" + front.getName() + ",rank=" + rank.getSerializedName(), RotationAssets.variant(model));
            }
        }
        CrucibleAssets.addBlock(files, GTMiscBlocks.CERTIFICATE, variants, GregTech.id("block/certificate/none_north"));
        name(GTMiscBlocks.CERTIFICATE.get().getDescriptionId(), "Supporter Certificate");
    }

    private void addLantern() {
        ResourceLocation model = GTMiscBlocks.GREG_O_LANTERN.getId().withPrefix("block/");
        GeneratedPack.addJson(files, model.withPrefix("models/"), JsonParser.parseString("""
                {"parent": "minecraft:block/orientable", "textures": {"front": "%s", "side": "minecraft:block/pumpkin_side", "top": "minecraft:block/pumpkin_top"}}"""
                .formatted(model)).getAsJsonObject());
        JsonObject variants = new JsonObject();
        for (Direction front : UPRIGHT) {
            JsonObject variant = RotationAssets.variant(model);
            int turn = ((int) front.toYRot() + 180) % 360;
            if (turn != 0) variant.addProperty("y", turn);
            variants.add("facing=" + front.getName(), variant);
        }
        CrucibleAssets.addBlock(files, GTMiscBlocks.GREG_O_LANTERN, variants, model);
        name(GTMiscBlocks.GREG_O_LANTERN.get().getDescriptionId(), "Greg o'Lantern");
    }

    /** Twelve beams around what looks like a portal. Only the portal of the end has a tint. */
    private void addPortals() {
        GTMiscBlocks.miniPortals().forEach((kind, block) -> {
            JsonObject variants = new JsonObject();
            for (boolean active : new boolean[] {false, true}) {
                ResourceLocation model = block.getId().withPrefix("block/").withSuffix(active ? "_active" : "");
                JsonObject textures = new JsonObject();
                textures.addProperty("frame", "minecraft:block/" + (kind == PortalKind.NETHER ? "obsidian" : "end_portal_frame_top"));
                textures.addProperty("particle", "#frame");
                Stream<JsonObject> elements = frame().stream().map(beam -> beam.element(side -> "#frame", false, false));
                if (active) {
                    textures.addProperty("portal", "minecraft:block/nether_portal");
                    ModelBox portal = new ModelBox(1, 1, 1, 15, 15, 15, ModelBox.ALL);
                    elements = Stream.concat(elements, Stream.of(portal.element(side -> "#portal", true, true)));
                }
                addModel(model, textures, active ? "translucent" : "solid", elements.toList());
                variants.add("active=" + active, RotationAssets.variant(model));
            }
            CrucibleAssets.addBlock(files, block, variants, block.getId().withPrefix("block/").withSuffix("_active"));
            name(block.get().getDescriptionId(), kind.displayName());
        });
    }

    private static List<ModelBox> frame() {
        Set<Direction> alongX = EnumSet.complementOf(EnumSet.of(Direction.WEST, Direction.EAST));
        Set<Direction> alongZ = EnumSet.complementOf(EnumSet.of(Direction.NORTH, Direction.SOUTH));
        return Stream.of(0, BLOCK - 2).flatMap(first -> Stream.of(0, BLOCK - 2).flatMap(second -> Stream.of(
                new ModelBox(0, first, second, BLOCK, first + 2, second + 2, alongX),
                new ModelBox(first, 2, second, first + 2, BLOCK - 2, second + 2, UPRIGHT),
                new ModelBox(first, second, 2, first + 2, second + 2, BLOCK - 2, alongZ)))).toList();
    }

    private void addAbsorber() {
        String folder = "magic_field_absorber";
        JsonObject variants = new JsonObject();
        for (Direction facing : MagicFieldAbsorberBlock.FACING.getPossibleValues()) {
            Function<Direction, String> picture = side -> side == Direction.UP ? "top" : (side == Direction.DOWN ? "bottom" : "side") + (side == facing ? "_facing" : "");
            for (boolean active : new boolean[] {false, true}) {
                String overlay = active ? "overlay_active" : "overlay";
                variants.add(RotationAssets.key(facing) + "," + RotationAssets.active(active), RotationAssets.variant(ElectricAssets.addMachine(files, folder, facing, overlay,
                        side -> RotationAssets.texture(folder + "/colored/" + picture.apply(side)), ModelBox.ALL,
                        side -> RotationAssets.texture(folder + "/" + overlay + "/" + picture.apply(side)))));
            }
        }
        RotationAssets.addBlocks(files, Stream.of(GTMiscBlocks.MAGIC_FIELD_ABSORBER), variants, folder + "/down_overlay");
        name(GTMiscBlocks.MAGIC_FIELD_ABSORBER.get().getDescriptionId(), GTMiscBlocks.MAGIC_FIELD_ABSORBER.get().definition().displayName());
    }

    // Helpers

    private void name(String key, String name) {
        names.addProperty(key, name);
    }

    private static String textureSet(Material material) {
        return ResourceNames.toSnakeCase(material.blockTextureSet());
    }

    /** Several materials with the same picture ask for the same model. */
    private void addMetalModel(ResourceLocation model, Material material, List<ModelBox> boxes) {
        JsonObject textures = new JsonObject();
        textures.addProperty("metal", GregTech.id("block/material/" + textureSet(material) + "/block_solid").toString());
        textures.addProperty("particle", "#metal");
        addModel(model, textures, "solid", boxes.stream().map(box -> box.element(side -> "#metal", true, false)).toList());
    }

    private void addModel(ResourceLocation id, JsonObject textures, String renderType, List<JsonObject> elements) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:" + renderType);
        model.add("textures", textures);
        JsonArray all = new JsonArray();
        elements.forEach(all::add);
        model.add("elements", all);
        GeneratedPack.addJson(files, id.withPrefix("models/"), model);
    }

    private static JsonObject single(ResourceLocation model) {
        JsonObject variants = new JsonObject();
        variants.add("", RotationAssets.variant(model));
        return variants;
    }

    private static JsonObject blockState(JsonObject variants) {
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        return blockState;
    }
}
