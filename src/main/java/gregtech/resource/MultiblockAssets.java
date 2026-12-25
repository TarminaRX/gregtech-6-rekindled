package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.multiblock.MultiblockPartBlock;
import gregtech.machine.multiblock.MultiblockTooltips;
import gregtech.registry.GTMultiblocks;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Creates the models and names of large machines and their parts.
 *
 * <p>Main blocks with recipes have a picture for each side. All others have one for the front, and share one between the
 * other sides, unless they face up or down.
 */
final class MultiblockAssets {
    private static final String[] SIDES = {"bottom", "top", "left", "front", "right", "back"};
    private static final int HALF_TURN = 180;
    private static final Map<String, String> TEXTS = Map.ofEntries(
            Map.entry("itemGroup.gregtech.multiblocks", "Multiblock Machines"),
            Map.entry("tooltip.gregtech.multiblock.structure", "Structure:"),
            Map.entry("tooltip.gregtech.multiblock.recipes", "Recipes: %s"),
            Map.entry("tooltip.gregtech.multiblock.recipes.parallel", "Recipes: %s (up to %sx processed per run)"),
            Map.entry("tooltip.gregtech.multiblock.overclocking", "Can be overclocked without additional Energy Loss"),
            Map.entry("tooltip.gregtech.multiblock.efficiency", "Efficiency: %s%%"),
            Map.entry("tooltip.gregtech.multiblock.input", "Energy IN: %s %s/t (%s to %s)"),
            Map.entry("tooltip.gregtech.multiblock.input.up_to", "Energy IN: %1$s %2$s/t (up to %4$s)"),
            Map.entry("tooltip.gregtech.multiblock.output", "Energy OUT: %s %s/p (up to %s Amps)"),
            Map.entry("tooltip.gregtech.multiblock.per_strike", "%s %s per Lightning Strike"),
            Map.entry("tooltip.gregtech.multiblock.ignition", "Requires ignition by Flint and Tinder or similar!"),
            Map.entry("tooltip.gregtech.multiblock.build", "Click with the Parts in Hand to ease building"),
            Map.entry("tooltip.gregtech.multiblock.magnifying_glass", "Use Magnifying Glass to see Details"),
            Map.entry("tooltip.gregtech.multiblock.facing", "Use Wrench to set Facing"),
            Map.entry("message.gregtech.multiblock.no_main", "There is no Multiblock Controller for this Block."),
            Map.entry("message.gregtech.multiblock.formed", "Structure is formed already!"),
            Map.entry("message.gregtech.multiblock.formed_now", "Structure did form just now!"),
            Map.entry("message.gregtech.multiblock.not_formed", "Structure did not form!"),
            Map.entry("message.gregtech.multiblock.no_lubricant", "WARNING: NO LUBRICANT!!!"),
            Map.entry("message.gregtech.multiblock.lubricant", "%s L of %s"),
            Map.entry("message.gregtech.multiblock.square_radius", "Square Radius: %sm of 256m"),
            Map.entry("message.gregtech.logistics_core.power", "Power: %s EU"),
            Map.entry("message.gregtech.logistics_core.consumption", "Consumption: %s EU/t, plus more per moved Item/Fluid"),
            Map.entry("message.gregtech.logistics_core.logic", "%s Logic Processors"),
            Map.entry("message.gregtech.logistics_core.control", "%s Control Processors (Range: %sm, Cubic AoE)"),
            Map.entry("message.gregtech.logistics_core.storage", "%s Storage Processors (Note: For now useless)"),
            Map.entry("message.gregtech.logistics_core.conversion", "%s Conversion Processors"));

    private MultiblockAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        TEXTS.forEach(names::addProperty);
        MultiblockTooltips.english().forEach(names::addProperty);
        GTMultiblocks.parts().values().forEach(part -> {
            addPart(files, part.getId(), part.get());
            names.addProperty(part.get().getDescriptionId(), part.get().definition().displayName());
        });
        GTMultiblocks.mains().values().forEach(main -> {
            if (main.get() instanceof BasicMachineBlock machine) {
                addMachine(files, main.getId(), machine);
                names.addProperty(machine.type().titleKey(), machine.type().recipes().settings().displayName());
            } else {
                addMain(files, main.getId(), main.get());
            }
            names.addProperty(main.get().getDescriptionId(), main.get().definition().displayName());
        });
        LargePowerAssets.addTo(files);
        LargePowerAssets.TEXTS.forEach(names::addProperty);
        GeneratedPack.addEnglishNames(files, names);
    }

    private static void addPart(Map<ResourceLocation, String> files, ResourceLocation id, MultiblockPartBlock part) {
        String texture = "block/machine/multiblock_part/" + part.definition().parameters().getString("gt.texture") + "/";
        int last = part.definition().parameters().getInt("gt.designs");
        JsonObject variants = new JsonObject();
        for (int design = 0; design <= MultiblockPartBlock.LAST_DESIGN; design++) {
            String folder = texture + (design <= last ? design : 0);
            addModel(files, folder, side -> folder + "/colored/" + pictureOf(side), side -> folder + "/overlay/" + pictureOf(side));
            variants.add(MultiblockPartBlock.DESIGN.getName() + "=" + design, variant(folder, null));
        }
        addBlock(files, id, variants, texture + 0);
    }

    private static void addMachine(Map<ResourceLocation, String> files, ResourceLocation id, BasicMachineBlock machine) {
        String texture = "block/machine/" + machine.texture() + "/";
        JsonObject variants = new JsonObject();
        for (MachineActivity activity : MachineActivity.values()) {
            String overlay = texture + (activity == MachineActivity.INACTIVE ? "overlay" : "overlay_" + activity.getSerializedName());
            addModel(files, overlay, side -> texture + "colored/" + side, side -> overlay + "/" + side);
        }
        for (BlockState state : machine.getStateDefinition().getPossibleStates()) {
            MachineActivity activity = state.getValue(BasicMachineBlock.ACTIVITY);
            String overlay = texture + (activity == MachineActivity.INACTIVE ? "overlay" : "overlay_" + activity.getSerializedName());
            variants.add(variantName(state), variant(overlay, state.getValue(MachineBlock.FACING)));
        }
        addBlock(files, id, variants, texture + "overlay_active");
    }

    /** One without recipes. It looks the same in every state but for its front. */
    private static void addMain(Map<ResourceLocation, String> files, ResourceLocation id, MachineBlock main) {
        String texture = "block/machine/multiblock/" + main.definition().parameters().getString("gt.texture") + "/";
        JsonObject variants = new JsonObject();
        for (Direction facing : main.facingProperty().getPossibleValues()) {
            // The sides of the model, whose front is in the north. Up and down have models of their own.
            String front = facing.getAxis().isHorizontal() ? "front" : facing == Direction.UP ? "top" : "bottom";
            String model = texture + front;
            addModel(files, model, side -> texture + "colored" + (side.equals(front) ? "_front/" : "/") + pictureOf(side),
                    side -> texture + "overlay" + (side.equals(front) ? "_front/" : "/") + pictureOf(side));
            variants.add(main.facingProperty().getName() + "=" + facing.getSerializedName(), variant(model, facing.getAxis().isHorizontal() ? facing : null));
        }
        Direction usual = main.defaultBlockState().getValue(main.facingProperty());
        String shown = usual.getAxis().isHorizontal() ? "front" : usual == Direction.UP ? "top" : "bottom";
        addBlock(files, id, variants, texture + shown);
    }

    /** Parts and some main blocks have the same picture on all four sides. */
    private static String pictureOf(String side) {
        return side.equals("top") || side.equals("bottom") ? side : "side";
    }

    private static void addModel(Map<ResourceLocation, String> files, String model, UnaryOperator<String> colored, UnaryOperator<String> overlay) {
        JsonObject textures = new JsonObject();
        for (String side : SIDES) {
            textures.addProperty("colored_" + side, GregTech.id(colored.apply(side)).toString());
            textures.addProperty("overlay_" + side, GregTech.id(overlay.apply(side)).toString());
        }
        JsonObject json = new JsonObject();
        json.addProperty("parent", GregTech.id("block/machine/layered_cube").toString());
        json.add("textures", textures);
        GeneratedPack.addJson(files, GregTech.id("models/" + model), json);
    }

    private static void addBlock(Map<ResourceLocation, String> files, ResourceLocation id, JsonObject variants, String itemModel) {
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        GeneratedPack.addJson(files, id.withPrefix("blockstates/"), blockState);
        JsonObject item = new JsonObject();
        item.addProperty("parent", GregTech.id(itemModel).toString());
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), item);
    }

    /** @param facing null if the model does not turn */
    private static JsonObject variant(String model, Direction facing) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", GregTech.id(model).toString());
        if (facing != null) {
            variant.addProperty("y", ((int) facing.toYRot() + HALF_TURN) % 360);
            variant.addProperty("uvlock", true);
        }
        return variant;
    }

    private static String variantName(BlockState state) {
        return state.getValues().entrySet().stream().map(entry -> nameOf(entry.getKey(), entry.getValue())).collect(Collectors.joining(","));
    }

    private static String nameOf(Property<?> property, Comparable<?> value) {
        return property.getName() + "=" + value.toString().toLowerCase(Locale.ROOT);
    }
}
