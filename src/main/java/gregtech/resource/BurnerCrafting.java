package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.machine.MachineBlock;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTBottles;
import gregtech.registry.GTBurners;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;

/** The crafting recipes of everything in {@link GTBurners}, with the patterns of the original. */
final class BurnerCrafting {
    private static final JsonObject BRICKS = ShapedRecipe.item(ResourceLocation.withDefaultNamespace("bricks"));
    private static final String COPPER = MaterialGroup.COPPER.originalName();
    private static final String LEAD = "Lead";
    /** Only its heat exchangers are made with ordinary copper. */
    private static final String INVAR = "Invar";
    /** For each voltage of an igniter, starting with ULV. */
    private static final List<String> CABLES = List.of(LEAD, "Tin", COPPER, "Gold", "Aluminium", "Platinum");

    private BurnerCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTBurners.liquidBoxes().forEach(box -> addBox(files, box, new ShapedRecipe("PCP", "IwI", "BBB").with('I', pipeOrPlate(box))));
        GTBurners.gasBoxes().forEach(box -> addBox(files, box, new ShapedRecipe("PCP", "BwB", "BIB").with('I', pipeOrPlate(box))));
        GTBurners.fluidizedBeds().forEach(box -> addBox(files, box, new ShapedRecipe("PCP", "UwU", "BXB")
                .with('U', part("plateCurved", box)).with('X', part("rotor", box))));
        GTBurners.heatExchangers().forEach(exchanger -> {
            boolean dense = isDense(exchanger);
            add(files, exchanger, new ShapedRecipe("PCP", "OwO", "PMP")
                    .with('P', part(dense ? "plateQuadruple" : "plate", LEAD))
                    .with('C', part(dense ? "plateDense" : "plateDouble", materialOf(exchanger).equals(INVAR) ? COPPER : "AnnealedCopper"))
                    .with('O', part(dense ? "pipeLarge" : "pipeSmall", COPPER))
                    .with('M', part(dense ? "casingMachineQuadruple" : "casingMachine", exchanger)));
        });
        GTBurners.dieselEngines().forEach(engine -> add(files, engine, new ShapedRecipe("PLP", "SMS", "GPC")
                .with('P', part("plateCurved", engine)).with('L', ShapedRecipe.tag(GTBottles.LUBRICANTS.location()))
                .with('S', part("stick", engine)).with('M', part("casingMachineDouble", engine))
                .with('G', part("gearGt", engine)).with('C', part("gearGtSmall", engine))));
        GTBurners.hammers().forEach(hammer -> add(files, hammer, new ShapedRecipe("wR", "MS", "hH")
                .with('R', part("stickLong", hammer)).with('M', part("casingMachineDouble", hammer))
                .with('S', part("spring", hammer)).with('H', part("toolHeadHammer", hammer))));
        GTBurners.igniters().forEach(igniter -> add(files, igniter, new ShapedRecipe("BwB", "CMC")
                .with('B', part("bolt", MaterialGroup.STEEL.originalName())).with('M', part("casingMachine", igniter))
                .with('C', part("cableGt01", CABLES.get(igniter.get().quality())))));
    }

    private static void addBox(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> box, ShapedRecipe recipe) {
        add(files, box, recipe.with('B', BRICKS)
                .with('P', part(isDense(box) ? "plateQuintuple" : "plate", box))
                .with('C', part(isDense(box) ? "plateDense" : "plateDouble", COPPER)));
    }

    /** What the fuel comes in through. */
    private static JsonObject pipeOrPlate(DeferredBlock<? extends MachineBlock> box) {
        return part(isDense(box) ? "pipeLarge" : "plateCurved", box);
    }

    private static boolean isDense(DeferredBlock<? extends MachineBlock> block) {
        return GTBurners.isDense(block.get().definition());
    }

    private static String materialOf(DeferredBlock<? extends MachineBlock> block) {
        return block.get().definition().parameters().getString("gt.material");
    }

    private static JsonObject part(String form, DeferredBlock<? extends MachineBlock> block) {
        return part(form, materialOf(block));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static void add(Map<ResourceLocation, String> files, DeferredBlock<?> block, ShapedRecipe recipe) {
        ShapedRecipe.add(files, block.getId(), recipe.makesExactly(block.getId(), 1));
    }
}
