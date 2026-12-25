package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTStorage;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;

/** Creates the recipes of chests, safes and their keys, drawers, lockers, crafting tables, garbage bins and loot crates. */
final class ContainerCrafting {
    private static final int KEYS_PER_PLATE = 3;
    private static final int CIRCUIT_TIER = 3;
    private static final String GOLD = "Gold";

    private ContainerCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        GTStorage.chests().forEach(chest -> {
            switch (chest.get().look()) {
                case METALCHEST -> addMetal(files, chest, new ShapedRecipe("sPw", "RSR", "PPP")
                        .with('P', part("plate", chest)).with('R', part("ring", chest)).with('S', part("stick", chest)));
                case WOODCHEST -> addMetal(files, chest, new ShapedRecipe("sSw", "RCR", "SSS")
                        .with('C', chest()).with('R', part("ring", chest)).with('S', part("stick", chest)));
                case LOOTCHEST -> {} // Those are only found.
            }
        });
        GTStorage.safes().forEach(safe -> addMetal(files, safe, new ShapedRecipe("PGP", safe.get().hasLock() ? "OGS" : "GOS", "PGP")
                .with('P', part("plateQuintuple", safe)).with('G', part("gearGtSmall", safe))
                .with('O', part("gearGt", safe)).with('S', part("stick", safe))));
        GTStorage.drawers().forEach(drawer -> addMetal(files, drawer, new ShapedRecipe("CTC", "TdT", "CTC")
                .with('T', part("screw", drawer)).with('C', sibling(drawer, 0))));
        // The numbers of a set are always the same distance apart.
        GTStorage.lockers().forEach(locker -> addMetal(files, locker, locker.getId().getPath().startsWith("charging")
                ? new ShapedRecipe("WCW", "WMW", "WCW").with('M', sibling(locker, 7300)).with('W', part("cableGt01", GOLD))
                        .with('C', ShapedRecipe.tag(CircuitTags.atLeast(CIRCUIT_TIER)))
                : new ShapedRecipe("SdS", "LCL", "TMT").with('T', part("screw", locker)).with('C', sibling(locker, 0))
                        .with('M', part("casingMachine", locker)).with('S', part("stick", locker))
                        .with('L', ShapedRecipe.tag(Tags.Items.LEATHERS.location()))));
        GTStorage.craftingTables().forEach(table -> addMetal(files, table, table.getId().getPath().startsWith("charging")
                ? new ShapedRecipe("WTW", "dMx", "WTW").with('T', part("screw", table)).with('M', sibling(table, 5000))
                        .with('W', part("cableGt04", GOLD))
                : new ShapedRecipe("PdP", "TWT", "PCP").with('T', part("screw", table)).with('P', part("plate", table))
                        .with('W', ShapedRecipe.tag(Tags.Items.PLAYER_WORKSTATIONS_CRAFTING_TABLES.location())).with('C', chest())));

        ResourceLocation bin = GTStorage.GARBAGE_BIN.getId();
        ShapedRecipe.add(files, bin, new ShapedRecipe("OOO", "OXO", "PPP").with('O', part("plate", "Obsidian"))
                .with('P', part("plate", "AnyIronOrSteel")).with('X', materialItem("gem", "EnderEye")).makes(bin, 1));
        ResourceLocation crate = GTStorage.LOOT_CRATE.getId();
        ShapedRecipe.add(files, crate, new ShapedRecipe("wrd", "FGT", "SLC")
                .with('L', ShapedRecipe.tag(GregTech.id("crate_gt_empty"))).with('G', part("gearGtSmall", GOLD)).with('S', part("spring", GOLD))
                .with('T', part("screw", GOLD)).with('C', part("casingSmall", GOLD)).with('F', part("foil", GOLD)).makes(crate, 1));
        for (GTStorage.Key key : GTStorage.Key.values()) {
            ResourceLocation id = key.item().getId();
            ShapedRecipe.add(files, id, new ShapedRecipe("fPx").with('P', part("plate", key.material())).makesExactly(id, KEYS_PER_PLATE));
        }
    }

    private static void addMetal(Map<ResourceLocation, String> files, DeferredBlock<?> block, ShapedRecipe recipe) {
        ShapedRecipe.add(files, block.getId(), recipe.makesExactly(block.getId(), 1));
    }

    /** Vanilla's chest, with and without a trap. */
    private static JsonObject chest() {
        return ShapedRecipe.tag(Tags.Items.CHESTS_WOODEN.location());
    }

    private static MachineDefinition definitionOf(DeferredBlock<?> block) {
        return ((MachineBlock) block.get()).definition();
    }

    /** Another block of the same metal. */
    private static JsonObject sibling(DeferredBlock<?> block, int firstOfItsKind) {
        int metal = definitionOf(block).id() % 100;
        return ShapedRecipe.item(GTStorage.byId().get(firstOfItsKind + metal).getId());
    }

    private static JsonObject part(String form, DeferredBlock<?> block) {
        return part(form, definitionOf(block).parameters().getString("gt.material"));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }

    private static JsonObject materialItem(String form, String material) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return ShapedRecipe.materialItem(catalog.form(form), catalog.material(material)).orElseThrow();
    }
}
