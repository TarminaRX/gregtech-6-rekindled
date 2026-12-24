package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.energy.VoltageTier;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Creates the recipes of motors, pumps, pistons and other electric components.
 *
 * <p>The original also writes down recipes with circuits for the three highest tiers, but no circuit is good enough for
 * them, so they never exist.
 */
final class ComponentCrafting {
    private static final String COPPER = MaterialGroup.COPPER.originalName();
    private static final String ANNEALED_COPPER = "AnnealedCopper";
    private static final String RUBBER = MaterialGroup.RUBBER.originalName();
    private static final String GRAPHENE = "Graphene";
    private static final String OSMIUM = "OsmiumElemental";
    private static final String STEEL_MAGNET = "SteelMagnetic";
    private static final String NEODYMIUM_MAGNET = "NeodymiumMagnetic";

    /** Groups that only matter here and only as gems, so there is no {@link MaterialGroup} for them. */
    private static final List<String> QUARTZ = List.of("NetherQuartz", "Glass", "CertusQuartz", "ChargedCertusQuartz", "QuartzBlack",
            "Fluix", "SunnyQuartz", "LavenderQuartz", "RedQuartz", "BlazeQuartz", "SmokeyQuartz", "ManaQuartz", "ElvenQuartz",
            "MilkyQuartz", "VoidQuartz", "Quartzite");
    private static final List<String> EMERALD =
            List.of("Emerald", "Aquamarine", "Morganite", "Emeradic", "Heliodor", "Goshenite", "Bixbite", "Maxixe");
    private static final List<String> ENDER_PEARL = List.of("EnderPearl");
    private static final List<String> ENDER_EYE = List.of("EnderEye");
    private static final List<String> NETHER_STAR = List.of("NetherStar");

    private record Part(String form, String material) {
        JsonObject ingredient() {
            return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
        }
    }

    /**
     * What the components of a voltage are made of.
     *
     * @param metal  the original's {@code MT.DATA.Electric_T}
     * @param wire   what the wires and the cable are made of. Graphene does without rubber around it
     * @param magnet inside of a motor
     * @param coil   around it
     * @param field  wire of a force field emitter
     * @param core   gem of a force field emitter
     * @param lens   gem of signal emitters and sensors
     */
    private record Tier(int number, String metal, String wire, Part magnet, Part coil, Part field, List<String> core, List<String> lens) {
        JsonObject part(String form) {
            return new Part(form, metal).ingredient();
        }

        JsonObject wire(String form) {
            return new Part(form, wire).ingredient();
        }

        JsonObject cable() {
            return wire(wire.equals(GRAPHENE) ? "wireGt01" : "cableGt01");
        }

        JsonObject circuit() {
            return ShapedRecipe.tag(CircuitTags.atLeast(number));
        }

        ResourceLocation id(String kind) {
            return GregTech.id("component/" + kind + "/" + VoltageTier.nameOf(number).toLowerCase(Locale.ROOT));
        }

        JsonObject component(String kind) {
            return ShapedRecipe.item(id(kind));
        }
    }

    private static final List<Tier> TIERS = List.of(
            new Tier(0, "TinAlloy", "Lead", new Part("bolt", "IronMagnetic"), new Part("wireFine", COPPER),
                    new Part("wireFine", OSMIUM), ENDER_PEARL, QUARTZ),
            new Tier(1, "SteelGalvanized", "Tin", new Part("stick", "IronMagnetic"), new Part("wireGt01", COPPER),
                    new Part("wireGt01", OSMIUM), ENDER_PEARL, QUARTZ),
            new Tier(2, "Aluminium", COPPER, new Part("stick", STEEL_MAGNET), new Part("wireGt02", COPPER),
                    new Part("wireGt02", OSMIUM), ENDER_EYE, QUARTZ),
            new Tier(3, "StainlessSteel", "Gold", new Part("stick", STEEL_MAGNET), new Part("wireGt03", COPPER),
                    new Part("wireGt04", OSMIUM), ENDER_EYE, EMERALD),
            new Tier(4, "Chromium", "Aluminium", new Part("stick", NEODYMIUM_MAGNET), new Part("wireGt04", ANNEALED_COPPER),
                    new Part("wireGt06", OSMIUM), NETHER_STAR, ENDER_PEARL),
            new Tier(5, "Titanium", "Platinum", new Part("stick", NEODYMIUM_MAGNET), new Part("wireGt05", ANNEALED_COPPER),
                    new Part("wireGt08", OSMIUM), NETHER_STAR, ENDER_EYE),
            new Tier(6, "Iridium", GRAPHENE, new Part("stickLong", NEODYMIUM_MAGNET), new Part("wireGt06", ANNEALED_COPPER),
                    new Part("wireGt10", OSMIUM), NETHER_STAR, NETHER_STAR),
            new Tier(7, "OsmiumElemental", GRAPHENE, new Part("stickLong", NEODYMIUM_MAGNET), new Part("wireGt07", ANNEALED_COPPER),
                    new Part("wireGt12", OSMIUM), NETHER_STAR, NETHER_STAR),
            new Tier(8, "Trinitanium", GRAPHENE, new Part("stickLong", NEODYMIUM_MAGNET), new Part("wireGt08", ANNEALED_COPPER),
                    new Part("wireGt14", OSMIUM), NETHER_STAR, NETHER_STAR),
            new Tier(9, "Trinaquadalloy", GRAPHENE, new Part("stickLong", NEODYMIUM_MAGNET), new Part("wireGt09", ANNEALED_COPPER),
                    new Part("wireGt16", OSMIUM), NETHER_STAR, NETHER_STAR));

    private ComponentCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (Tier tier : TIERS) {
            ResourceLocation motor = tier.id("motor");
            ShapedRecipe.add(files, motor, motor(tier, tier.magnet));
            // A better magnet will do as well.
            if (tier.magnet.material.equals("IronMagnetic")) {
                ShapedRecipe.add(files, motor.withSuffix("_from_steel_magnet"), motor(tier, new Part(tier.magnet.form, STEEL_MAGNET)));
            }
            add(files, tier, "pump", new ShapedRecipe("TXO", "dPw", "OMT")
                    .with('M', tier.component("motor")).with('O', new Part("ring", RUBBER).ingredient()).with('X', tier.part("rotor"))
                    .with('T', tier.part("screw")).with('P', tier.part("plateCurved")));
            add(files, tier, "conveyor", new ShapedRecipe("RRR", "MCM", "RRR")
                    .with('M', tier.component("motor")).with('C', tier.cable()).with('R', new Part("plate", RUBBER).ingredient()));
            add(files, tier, "piston", new ShapedRecipe("TPP", "dSS", "TMG")
                    .with('M', tier.component("motor")).with('P', tier.part("plate")).with('S', tier.part("stick"))
                    .with('G', tier.part("gearGtSmall")).with('T', tier.part("screw")));
            if (tier.number <= CircuitTags.BEST_TIER) addWithCircuits(files, tier);
        }
    }

    private static void addWithCircuits(Map<ResourceLocation, String> files, Tier tier) {
        add(files, tier, "robot_arm", new ShapedRecipe("CCC", "MSM", "PES")
                .with('M', tier.component("motor")).with('C', tier.cable()).with('E', tier.circuit())
                .with('S', tier.part("stick")).with('P', tier.component("piston")));
        add(files, tier, "field_generator", new ShapedRecipe("WPW", "CGC", "WPW")
                .with('G', gems(tier.core)).with('C', tier.circuit()).with('P', tier.part("plateDouble")).with('W', tier.field.ingredient()));
        add(files, tier, "emitter", new ShapedRecipe("SPC", "WQP", "CWS")
                .with('Q', gems(tier.lens)).with('S', tier.wire("wireGt04")).with('P', tier.part("plateCurved"))
                .with('C', tier.circuit()).with('W', tier.cable()));
        add(files, tier, "sensor", new ShapedRecipe("P Q", "PS ", "CPP")
                .with('Q', gems(tier.lens)).with('S', tier.wire("wireGt01")).with('P', tier.part("plateCurved")).with('C', tier.circuit()));
    }

    private static JsonObject motor(Tier tier, Part magnet) {
        return new ShapedRecipe("CWR", "WIW", "PWC")
                .with('I', magnet.ingredient()).with('P', tier.part("plateCurved")).with('R', tier.part("stick"))
                .with('W', tier.coil.ingredient()).with('C', tier.cable())
                .makes(tier.id("motor"), 1);
    }

    private static void add(Map<ResourceLocation, String> files, Tier tier, String kind, ShapedRecipe recipe) {
        ShapedRecipe.add(files, tier.id(kind), recipe.makes(tier.id(kind), 1));
    }

    private static JsonArray gems(List<String> materials) {
        MaterialCatalog catalog = MaterialCatalog.get();
        JsonArray gems = new JsonArray();
        materials.forEach(name -> gems.add(ShapedRecipe.materialItem(catalog.form("gem"), catalog.material(name)).orElseThrow()));
        return gems;
    }
}
