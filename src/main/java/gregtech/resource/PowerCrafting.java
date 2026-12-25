package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.machine.MachineBlock;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.PowerCellType.Shape;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluxMachines;
import gregtech.registry.GTPowerItems;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The crafting recipes of flux machines and of everything that {@link GTPowerItems} registers, with the patterns of the original.
 * Nobody can make a ZPM.
 */
final class PowerCrafting {
    private static final List<String> PLASTICS = List.of("Teflon", "PVC", "Bakelite", "HardPlastic", "Plastic");
    /** The cables of laser absorbers, from LV to IV. */
    private static final List<String> CABLES = List.of("Tin", MaterialGroup.COPPER.originalName(), "Gold", "Aluminium", "Platinum");
    private static final int FIELD_GENERATORS = 12100;
    private static final int RUBY_PROCESSOR = 30502;
    private static final int EMERALD_PROCESSOR = 30503;
    private static final int SAPPHIRE_PROCESSOR = 30504;
    /** Chargers for stronger crystals would need circuits that do not exist. */
    private static final int LAST_CHARGER = 6;
    private static final int IV = 5;
    private static final int LUV = 6;

    private PowerCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addFluxMachines(files);
        addLaserAbsorbers(files);
        addCrystalChargers(files);
        addDechargers(files);
        addCells(files);
        addLongDistance(files);
    }

    /** Each is an electric machine with a layer of a metal that flux likes. */
    private static void addFluxMachines(Map<ResourceLocation, String> files) {
        for (ConverterKind kind : ConverterKind.FLUX) {
            ConverterKind electric = switch (kind) {
                case FLUX_DYNAMO -> ConverterKind.DYNAMO;
                case FLUX_MOTOR -> ConverterKind.MOTOR;
                case FLUX_HEATER -> ConverterKind.HEATER;
                case FLUX_COOLER -> ConverterKind.COOLER;
                case FLUX_MAGNET -> ConverterKind.MAGNET;
                case FLUX_LASER -> ConverterKind.LASER;
                default -> throw new IllegalStateException(kind + " does not run on flux");
            };
            for (int tier = 0; tier < GTFluxMachines.converters(kind).size(); tier++) {
                var machine = GTFluxMachines.converters(kind).get(tier);
                String metal = materialOf(machine);
                ShapedRecipe recipe = switch (kind) {
                    case FLUX_DYNAMO -> new ShapedRecipe("SMS", "SGS").with('S', part("stickLong", metal)).with('G', part("gearGt", metal));
                    case FLUX_MOTOR -> new ShapedRecipe("GMG").with('G', part("gearGt", metal));
                    case FLUX_COOLER -> new ShapedRecipe("PSP", "PMP", "PSP").with('P', part("plate", metal)).with('S', part("stickLong", metal));
                    case FLUX_LASER -> new ShapedRecipe("PPP", "PMP", "PPP").with('P', part("plate", metal));
                    default -> new ShapedRecipe("SSS", "SMS", "SSS").with('S', part("stickLong", metal));
                };
                add(files, machine, recipe.with('M', ShapedRecipe.item(GTElectric.converters(electric).get(tier).getId())));
            }
        }
        for (int tier = 0; tier < GTFluxMachines.engines().size(); tier++) {
            var engine = GTFluxMachines.engines().get(tier);
            add(files, engine, new ShapedRecipe("G", "M", "G").with('G', part("gearGt", materialOf(engine)))
                    .with('M', ShapedRecipe.item(GTElectric.engines().get(tier).getId())));
        }
    }

    private static void addLaserAbsorbers(Map<ResourceLocation, String> files) {
        Optional<JsonObject> processor = technological(SAPPHIRE_PROCESSOR);
        if (processor.isEmpty()) return;
        for (int tier = 0; tier < CABLES.size(); tier++) {
            var absorber = GTPowerItems.laserAbsorbers().get(tier);
            add(files, absorber, new ShapedRecipe("SCW", "SMP", "SCW").with('S', part("plateGem", "Silicon")).with('C', circuit(tier + 2))
                    .with('W', part("cableGt01", CABLES.get(tier))).with('P', processor.get()).with('M', part("casingMachine", materialOf(absorber))));
        }
    }

    private static void addCrystalChargers(Map<ResourceLocation, String> files) {
        for (int tier = 0; tier <= LAST_CHARGER; tier++) {
            var small = GTPowerItems.crystalChargers().get(tier);
            addCharger(files, small, tier, part("casingMachine", materialOf(small)));
            addCharger(files, GTPowerItems.largeCrystalChargers().get(tier), tier, ShapedRecipe.item(small.getId()));
        }
    }

    private static void addCharger(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> charger, int tier, JsonObject core) {
        Optional<JsonObject> processor = technological(EMERALD_PROCESSOR);
        Optional<JsonObject> field = technological(FIELD_GENERATORS + tier);
        if (processor.isEmpty() || field.isEmpty()) return;
        add(files, charger, new ShapedRecipe("FCF", "FCF", "PMP").with('F', field.get()).with('C', circuit(tier)).with('P', processor.get()).with('M', core));
    }

    private static void addDechargers(Map<ResourceLocation, String> files) {
        List<Integer> processors = List.of(RUBY_PROCESSOR, SAPPHIRE_PROCESSOR);
        for (int kind = 0; kind < processors.size(); kind++) {
            var decharger = GTPowerItems.dechargers().get(kind);
            Optional<JsonObject> processor = technological(processors.get(kind));
            Optional<JsonObject> field = technological(FIELD_GENERATORS + LUV);
            if (processor.isEmpty() || field.isEmpty()) continue;
            add(files, decharger, new ShapedRecipe("PCP", "CMC", "FCF").with('P', processor.get()).with('C', circuit(LUV)).with('F', field.get())
                    .with('M', part("casingMachineDense", materialOf(decharger))));
        }
    }

    private static void addCells(Map<ResourceLocation, String> files) {
        JsonArray plastic = new JsonArray();
        PLASTICS.forEach(kind -> plastic.add(part("foil", kind)));
        add(files, idOf(GTPowerItems.empty(Shape.POWER_CELL)), new ShapedRecipe("ACA", "FPF", "ACA").with('A', part("casingSmall", "Aluminium"))
                .with('C', circuit(4)).with('F', plastic).with('P', part("foil", "Platinum")));
        Optional<JsonObject> processor = technological(RUBY_PROCESSOR);
        Optional<JsonObject> field = technological(FIELD_GENERATORS + IV);
        if (processor.isEmpty() || field.isEmpty()) return;
        add(files, idOf(GTPowerItems.empty(Shape.ANEUTRONIC_FUSION_CELL)), new ShapedRecipe("VPV", "GFG", "VGV").with('V', part("plateGemTiny", "Vibranium"))
                .with('P', processor.get()).with('G', part("foil", "Graphene")).with('F', field.get()));
    }

    private static void addLongDistance(Map<ResourceLocation, String> files) {
        var transformers = GTElectric.converters(ConverterKind.TRANSFORMER);
        int first = transformers.size() - GTPowerItems.longDistanceTransformers().size();
        for (int tier = 0; tier < GTPowerItems.longDistanceTransformers().size(); tier++) {
            add(files, GTPowerItems.longDistanceTransformers().get(tier), new ShapedRecipe("CTC", "TxT", "CTC")
                    .with('C', part("cableGt04", "AnnealedCopper")).with('T', ShapedRecipe.item(transformers.get(first + tier).getId())));
        }
        GTPowerItems.longDistanceWires().forEach(wire -> add(files, wire.block().getId(), new ShapedRecipe("RSR", "PWP", "RSR")
                .with('R', part("plate", MaterialGroup.RUBBER.originalName())).with('S', part("plateCurved", "Aluminium"))
                .with('P', part("plateCurved", MaterialGroup.COPPER.originalName())).with('W', part("wireGt16", wire.material()))));
    }

    private static void add(Map<ResourceLocation, String> files, DeferredBlock<? extends MachineBlock> block, ShapedRecipe recipe) {
        add(files, block.getId(), recipe);
    }

    private static void add(Map<ResourceLocation, String> files, ResourceLocation id, ShapedRecipe recipe) {
        ShapedRecipe.add(files, id, recipe.makesExactly(id, 1));
    }

    private static ResourceLocation idOf(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    private static String materialOf(DeferredBlock<? extends MachineBlock> machine) {
        return machine.get().definition().parameters().getString("gt.material");
    }

    private static JsonObject circuit(int tier) {
        return ShapedRecipe.tag(CircuitTags.atLeast(tier));
    }

    /** An item by its number in the original, or empty if the port does not have it. */
    private static Optional<JsonObject> technological(int number) {
        Set<Item> items = OldItems.find(OldItems.TECHNOLOGICAL, number);
        return items.stream().findFirst().map(item -> ShapedRecipe.item(idOf(item)));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
