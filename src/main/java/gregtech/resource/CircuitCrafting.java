package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.machine.MachineBlock;
import gregtech.machine.electric.ConverterKind;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;
import gregtech.recipe.LaserLens;
import gregtech.registry.GTElectric;
import gregtech.registry.GTMachines;
import gregtech.registry.GTTechnology;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Creates the recipes of everything made of circuits here: machines that take light, lasers, solar panels, what stores data
 * and the socket of crystal processors. Circuits themselves come from a press and a bath.
 *
 * <p>Some of it takes tubes of gas. A recipe with an item that does not exist would be an error in the log, so those are
 * left out for as long as the tube is missing.
 */
final class CircuitCrafting {
    private static final int TUBE_OF_HELIUM = 11001;
    private static final int TUBE_OF_HELIUM_NEON = 11006;
    private static final int TUBE_OF_CO2 = 11008;
    private static final int PLATINUM_CIRCUIT_PLATE = 30006;
    private static final int CRYSTAL_PROCESSOR_SOCKET = 30500;
    /** The numbers of USB 1.0 come right after these. */
    private static final int USB_STICKS = 32000;
    private static final int USB_CABLES = 32010;
    private static final int USB_DRIVES = 32020;

    /** @param cable the last one has no insulation, because graphene needs none */
    private record Usb(String metal, String wire, String cable) {}

    private static final List<Usb> USB = List.of(new Usb("Aluminium", "Gold", "cableGt01"), new Usb("StainlessSteel", "Aluminium", "cableGt01"),
            new Usb("Chromium", "Platinum", "cableGt01"), new Usb("Titanium", "Graphene", "wireGt01"));
    /** USB 1.0 already takes a circuit of tier 3. */
    private static final int TIER_BEFORE_USB = 2;

    /** How many tubes a laser has and what connects them, from LV to IV. */
    private record Laser(String tubes, String cables, JsonObject cable) {}

    private static final List<Laser> LASERS = List.of(
            new Laser(" L ", " W ", part("cableGt01", "Tin")),
            new Laser("L L", "W W", part("cableGt01", MaterialGroup.COPPER.originalName())),
            new Laser("LLL", "WWW", part("cableGt01", "Gold")),
            new Laser("L L", "LWL", part("cableGt04", "Aluminium")),
            new Laser("LLL", "LWL", part("cableGt04", "Platinum")));

    private CircuitCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        CircuitTags.addTo(files);
        for (LaserLens lens : LaserLens.values()) {
            JsonArray items = new JsonArray();
            lens.items().forEach(item -> items.add(BuiltInRegistries.ITEM.getKey(item).toString()));
            TagFiles.add(files, "tags/item/", lens.tag(), items);
        }
        addTiers(files, GTMachines.basicMachines("laser_engraver"), (tier, metal) -> lightMachine("TdT", tier, metal));
        addTiers(files, GTMachines.basicMachines("laser_welder"), (tier, metal) -> lightMachine("TLT", tier, metal)
                .with('L', ShapedRecipe.tag(LaserLens.YELLOW.tag())));
        technological(TUBE_OF_CO2).ifPresent(tube -> addTiers(files, GTElectric.converters(ConverterKind.LASER), (tier, metal) -> {
            Laser laser = LASERS.get(tier - 1);
            return new ShapedRecipe(laser.tubes, laser.cables, "CMC").with('L', tube).with('W', laser.cable)
                    .with('C', circuit(tier)).with('M', part("casingMachine", metal));
        }));
        addSolarPanel(files, "Silicon", MaterialGroup.COPPER.originalName(), 1);
        addSolarPanel(files, "Germanium", "AnnealedCopper", CircuitTags.BEST_TIER);
        for (int version = 1; version <= USB.size(); version++) addUsb(files, version);
        technological(TUBE_OF_HELIUM_NEON).ifPresent(tube -> add(files, CRYSTAL_PROCESSOR_SOCKET, new ShapedRecipe("CLC", "LBL", "CLC")
                .with('C', circuit(CircuitTags.BEST_TIER)).with('L', tube).with('B', technological(PLATINUM_CIRCUIT_PLATE).orElseThrow())));
    }

    private static ShapedRecipe lightMachine(String top, int tier, String metal) {
        JsonArray hardenedClay = new JsonArray();
        hardenedClay.add(ShapedRecipe.tag(ItemTags.TERRACOTTA.location()));
        hardenedClay.add(part("plate", "Ceramic"));
        return new ShapedRecipe(top, "GPG", "CMC").with('T', part("screw", metal)).with('G', part("gearGtSmall", metal))
                .with('P', hardenedClay).with('C', circuit(tier)).with('M', part("casingMachine", metal));
    }

    private static void addSolarPanel(Map<ResourceLocation, String> files, String cell, String cable, int tier) {
        ResourceLocation panel = GTElectric.solarPanels().stream()
                .filter(block -> block.get().definition().displayName().equals("Solar Panel (" + cell + ")")).findFirst().orElseThrow().getId();
        ShapedRecipe.add(files, panel, new ShapedRecipe("PWP", "CMC", "PWP")
                .with('P', part("plateGem", cell)).with('W', part("cableGt01", cable)).with('C', circuit(tier))
                .with('M', part("casingMachine", cell.equals("Silicon") ? "TinAlloy" : "Aluminium")).makes(panel, 1));
    }

    private static void addUsb(Map<ResourceLocation, String> files, int version) {
        Usb usb = USB.get(version - 1);
        JsonObject circuit = circuit(TIER_BEFORE_USB + version);
        add(files, USB_STICKS + version, usbPlug(usb, circuit));
        add(files, USB_CABLES + version, usbPlug(usb, part(usb.cable, usb.wire)));
        technological(TUBE_OF_HELIUM).ifPresent(tube -> add(files, USB_DRIVES + version, new ShapedRecipe("PLT", "dRW", "TCP")
                .with('P', part("plate", usb.metal)).with('T', part("screw", usb.metal)).with('L', tube)
                .with('R', ShapedRecipe.tag(Tags.Items.MUSIC_DISCS.location()))
                .with('W', technological(USB_CABLES + version).orElseThrow()).with('C', circuit)));
    }

    private static ShapedRecipe usbPlug(Usb usb, JsonObject inside) {
        return new ShapedRecipe("xWd", "PCP", "TCT").with('W', part("wireGt01", usb.wire)).with('C', inside)
                .with('P', part("plate", usb.metal)).with('T', part("screw", usb.metal));
    }

    private interface TierRecipe {
        /** @param tier from 1, like circuits */
        ShapedRecipe create(int tier, String metal);
    }

    private static void addTiers(Map<ResourceLocation, String> files, List<? extends DeferredBlock<? extends MachineBlock>> tiers, TierRecipe recipe) {
        for (int tier = 1; tier <= tiers.size(); tier++) {
            DeferredBlock<? extends MachineBlock> block = tiers.get(tier - 1);
            String metal = block.get().definition().parameters().getString("gt.material");
            ShapedRecipe.add(files, block.getId(), recipe.create(tier, metal).makes(block.getId(), 1));
        }
    }

    private static void add(Map<ResourceLocation, String> files, int number, ShapedRecipe recipe) {
        ResourceLocation item = GTTechnology.get(number).getId();
        ShapedRecipe.add(files, item, recipe.makes(item, 1));
    }

    private static JsonObject circuit(int tier) {
        return ShapedRecipe.tag(CircuitTags.atLeast(tier));
    }

    /** An item by its number in the original, or empty if the port does not have it. */
    private static Optional<JsonObject> technological(int number) {
        return GTTechnology.entries().stream().filter(entry -> entry.id() == number).findFirst()
                .map(entry -> ShapedRecipe.item(GTTechnology.get(number).getId()));
    }

    private static JsonObject part(String form, String material) {
        return ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material));
    }
}
