package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.autotool.AutoToolBlock;
import gregtech.machine.burningbox.BurningBoxBlock;
import gregtech.machine.fuel.FuelConverterBlockEntity;
import gregtech.machine.fuel.HeatExchangerBlock;
import gregtech.registry.GTBurners;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Creates the models and English names of burning boxes for fluids, heat exchangers, diesel engines and automatic tools.
 * All materials share them and differ only in tint.
 */
final class BurnerAssets {
    private static final String[] SIDES = {"bottom", "top", "left", "front", "right", "back"};
    private static final int DEGREES_FROM_SOUTH_TO_NORTH = 180;

    private static final Map<String, String> TEXTS = Map.ofEntries(
            Map.entry("itemGroup.gregtech.heat_exchangers", "Heat Exchangers"),
            Map.entry("itemGroup.gregtech.automatic_tools", "Automatic Tools"),
            Map.entry("tooltip.gregtech.fuel.recipes", "Recipes: %s"),
            Map.entry("tooltip.gregtech.fuel.efficiency", "Efficiency: %s%%"),
            Map.entry("tooltip.gregtech.fuel.air", "Requires Air in front to work!"),
            Map.entry("tooltip.gregtech.fuel.ashes", "Requires Ashes to be extracted regularly! (Front)"),
            Map.entry("tooltip.gregtech.fuel.ignite", "Requires ignition by Flint and Tinder or similar! (Front)"),
            Map.entry("tooltip.gregtech.fuel.calcite", "Requires to be filled with Molten Calcite!"),
            Map.entry("tooltip.gregtech.fuel.click", "No GUI. Click to insert/extract Items! (Front)"),
            Map.entry("tooltip.gregtech.fuel.fire", "Can put Blocks around it on Fire! (%sm)"),
            Map.entry("tooltip.gregtech.fuel.contact", "Causes Damage when touched while active! (Top)"),
            Map.entry("tooltip.gregtech.fuel.magnifying_glass", "Use Magnifying Glass to see Details"),
            Map.entry("tooltip.gregtech.fuel.facing", "Use Wrench to set Facing"),
            Map.entry("tooltip.gregtech.fuel.hammer", "Performs Hammer Rightclicks and crushes Blocks"),
            Map.entry("tooltip.gregtech.fuel.igniter", "Performs Ignition Rightclicks and incinerates Blocks"),
            Map.entry("tooltip.gregtech.fuel.quality", "This has a Tool Quality of: %s"),
            Map.entry("message.gregtech.fuel.contents", "%s L of %s (%s)"),
            Map.entry("message.gregtech.fuel.empty", "Empty"));

    private BurnerAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        TEXTS.forEach(names::addProperty);
        GTBurners.all().forEach(block -> names.addProperty(block.get().getDescriptionId(), block.get().definition().displayName()));
        GeneratedPack.addEnglishNames(files, names);

        addBoxes(files, "burning_liquid", GTBurners.liquidBoxes());
        addBoxes(files, "burning_gas", GTBurners.gasBoxes());
        addBoxes(files, "burning_fluidized_bed", GTBurners.fluidizedBeds());

        addDirected(files, "heat_exchanger", true, HeatExchangerBlock.FACING.getPossibleValues(), Direction.NORTH, GTBurners.heatExchangers(),
                (side, facing) -> side == Direction.UP ? "top" : side == facing ? "front" : "left");
        List<Direction> all = List.of(Direction.values());
        addDirected(files, "diesel_engine", true, all, Direction.NORTH, GTBurners.dieselEngines(),
                (side, facing) -> side == facing ? "front" : side == facing.getOpposite() ? "back" : "sides");
        addDirected(files, "automatic_hammer", false, all, Direction.DOWN, GTBurners.hammers(),
                (side, facing) -> side == facing ? "front" : side == facing.getOpposite() ? "back" : "side");
        addDirected(files, "automatic_igniter", false, all, Direction.NORTH, GTBurners.igniters(),
                (side, facing) -> side == facing ? "front" : "side");
    }

    /** They only turn around, so a single model for each state is enough. */
    private static void addBoxes(Map<ResourceLocation, String> files, String texture, List<? extends DeferredBlock<?>> boxes) {
        JsonObject variants = new JsonObject();
        for (boolean lit : new boolean[] {false, true}) {
            String overlay = lit ? "overlay_active" : "overlay";
            ResourceLocation model = GregTech.id("block/machine/" + texture + "/" + overlay);
            GeneratedPack.addJson(files, model.withPrefix("models/"), layered(texture, overlay));
            for (Direction facing : MachineBlock.FACING.getPossibleValues()) {
                JsonObject variant = RotationAssets.variant(model);
                variant.addProperty("y", ((int) facing.toYRot() + DEGREES_FROM_SOUTH_TO_NORTH) % 360);
                variant.addProperty("uvlock", true);
                variants.add(MachineBlock.FACING.getName() + "=" + facing.getName() + "," + BurningBoxBlock.LIT.getName() + "=" + lit, variant);
            }
        }
        RotationAssets.addBlocks(files, boxes.stream(), variants, texture + "/overlay");
    }

    private static JsonObject layered(String texture, String overlay) {
        JsonObject textures = new JsonObject();
        for (String side : SIDES) {
            textures.addProperty("colored_" + side, RotationAssets.texture(texture + "/colored/" + side));
            textures.addProperty("overlay_" + side, RotationAssets.texture(texture + "/" + overlay + "/" + side));
        }
        JsonObject model = new JsonObject();
        model.addProperty("parent", GregTech.id("block/machine/layered_cube").toString());
        model.add("textures", textures);
        return model;
    }

    /** One model for every direction, because turning a model would turn its textures as well, which the original does not do. */
    private static void addDirected(Map<ResourceLocation, String> files, String texture, boolean canBeActive, Iterable<Direction> directions,
                                    Direction inHand, List<? extends DeferredBlock<?>> blocks, BiFunction<Direction, Direction, String> picture) {
        JsonObject variants = new JsonObject();
        for (Direction facing : directions) {
            for (boolean active : canBeActive ? new boolean[] {false, true} : new boolean[] {false}) {
                String overlay = active ? "/overlay_active/" : "/overlay/";
                ResourceLocation model = RotationAssets.addModel(files, texture + "/" + facing.getName() + (active ? "_active" : ""),
                        texture + "/colored/" + picture.apply(Direction.EAST, Direction.NORTH), List.of(
                                RotationAssets.WHOLE_BLOCK.element(side -> RotationAssets.texture(texture + "/colored/" + picture.apply(side, facing)), true, false),
                                RotationAssets.WHOLE_BLOCK.element(side -> RotationAssets.texture(texture + overlay + picture.apply(side, facing)), false, false)));
                String key = AutoToolBlock.FACING.getName() + "=" + facing.getName();
                variants.add(canBeActive ? FuelConverterBlockEntity.ACTIVE.getName() + "=" + active + "," + key : key, RotationAssets.variant(model));
            }
        }
        RotationAssets.addBlocks(files, blocks.stream(), variants, texture + "/" + inHand.getName());
    }
}
