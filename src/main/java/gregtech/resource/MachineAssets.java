package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.burningbox.SolidBurningBoxBlock;
import gregtech.registry.GTMachines;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Locale;
import java.util.Map;

/**
 * Creates the models of all machines.
 *
 * <p>All tiers of a machine share their models and differ only in tint. A model has a layer in the colour of the material
 * and an uncoloured overlay, which depends on what the machine is doing.
 */
final class MachineAssets {
    private static final String[] SIDES = {"bottom", "top", "left", "front", "right", "back"};
    private static final int DEGREES_FROM_SOUTH_TO_NORTH = 180;

    private MachineAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTMachines.all().forEach(block -> addMachine(files, block));
        JsonObject englishNames = new JsonObject();
        GTMachines.basicMachines().forEach(block -> {
            BasicMachineBlock machine = block.get();
            englishNames.addProperty(machine.getDescriptionId(), machine.definition().displayName());
            englishNames.addProperty(machine.type().titleKey(), machine.type().recipes().settings().displayName());
        });
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    private static void addMachine(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> block) {
        JsonObject variants = new JsonObject();
        for (BlockState state : block.get().getStateDefinition().getPossibleStates()) {
            ResourceLocation model = model(texture(block.get()), overlay(state));
            GeneratedPack.addJson(files, model.withPrefix("models/"), layeredModel(texture(block.get()), overlay(state)));
            variants.add(variantName(state), variant(model, state.getValue(MachineBlock.FACING)));
        }
        JsonObject blockState = new JsonObject();
        blockState.add("variants", variants);
        GeneratedPack.addJson(files, block.getId().withPrefix("blockstates/"), blockState);

        JsonObject itemModel = new JsonObject();
        itemModel.addProperty("parent", model(texture(block.get()), itemOverlay(block.get())).toString());
        GeneratedPack.addJson(files, block.getId().withPrefix("models/item/"), itemModel);
    }

    private static String texture(MachineBlock block) {
        if (block instanceof BasicMachineBlock machine) return machine.texture();
        return block.definition().originalClass().endsWith("Brick") ? "burning_brick" : "burning_solid";
    }

    private static String overlay(BlockState state) {
        if (state.hasProperty(SolidBurningBoxBlock.LIT)) {
            return state.getValue(SolidBurningBoxBlock.LIT) ? "overlay_active" : "overlay";
        }
        MachineActivity activity = state.getValue(BasicMachineBlock.ACTIVITY);
        return activity == MachineActivity.INACTIVE ? "overlay" : "overlay_" + activity.getSerializedName();
    }

    /** The original shows ovens at work in the inventory, but burning boxes without fire. */
    private static String itemOverlay(MachineBlock block) {
        return block instanceof BasicMachineBlock ? "overlay_active" : "overlay";
    }

    private static ResourceLocation model(String texture, String overlay) {
        return GregTech.id("block/machine/" + texture + "/" + overlay);
    }

    private static JsonObject layeredModel(String texture, String overlay) {
        JsonObject textures = new JsonObject();
        for (String side : SIDES) {
            textures.addProperty("colored_" + side, GregTech.id("block/machine/" + texture + "/colored/" + side).toString());
            textures.addProperty("overlay_" + side, GregTech.id("block/machine/" + texture + "/" + overlay + "/" + side).toString());
        }
        JsonObject model = new JsonObject();
        model.addProperty("parent", GregTech.id("block/machine/layered_cube").toString());
        model.add("textures", textures);
        return model;
    }

    private static String variantName(BlockState state) {
        StringBuilder name = new StringBuilder();
        state.getValues().forEach((property, value) -> {
            if (!name.isEmpty()) name.append(',');
            name.append(property.getName()).append('=').append(value.toString().toLowerCase(Locale.ROOT));
        });
        return name.toString();
    }

    /** The model's front is in the north. Locking the texture keeps the top the same way round for every facing. */
    private static JsonObject variant(ResourceLocation model, Direction facing) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        variant.addProperty("y", ((int) facing.toYRot() + DEGREES_FROM_SOUTH_TO_NORTH) % 360);
        variant.addProperty("uvlock", true);
        return variant;
    }
}
