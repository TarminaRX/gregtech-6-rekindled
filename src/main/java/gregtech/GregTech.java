package gregtech;

import com.mojang.logging.LogUtils;
import gregtech.block.OreExperience;
import gregtech.integration.Integrations;
import gregtech.recipe.HammerRecipes;
import gregtech.recipe.MortarRecipes;
import gregtech.registry.GTAnvils;
import gregtech.registry.GTBees;
import gregtech.registry.GTBales;
import gregtech.registry.GTBottles;
import gregtech.registry.GTBurners;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTBushes;
import gregtech.registry.GTCasings;
import gregtech.registry.GTCells;
import gregtech.registry.GTClayware;
import gregtech.registry.GTCreativeTabs;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTElectric;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTExtenders;
import gregtech.registry.GTExtruderShapes;
import gregtech.registry.GTFeatures;
import gregtech.registry.GTFluids;
import gregtech.registry.GTFluxMachines;
import gregtech.registry.GTGround;
import gregtech.registry.GTHandwork;
import gregtech.registry.GTLaserWire;
import gregtech.registry.GTLogistics;
import gregtech.registry.GTLoot;
import gregtech.registry.GTMachines;
import gregtech.registry.GTMassStorage;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTMortars;
import gregtech.registry.GTMultiblocks;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTPaper;
import gregtech.registry.GTHoppers;
import gregtech.registry.GTItemPipes;
import gregtech.registry.GTPipelines;
import gregtech.registry.GTPipes;
import gregtech.registry.GTReactors;
import gregtech.registry.GTRedstoneWires;
import gregtech.registry.GTPlacedRocks;
import gregtech.registry.GTPlants;
import gregtech.registry.GTPowerItems;
import gregtech.registry.GTRocks;
import gregtech.registry.GTRotation;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTSounds;
import gregtech.registry.GTSteamMachines;
import gregtech.registry.GTStorage;
import gregtech.registry.GTStorageBlocks;
import gregtech.registry.GTTanks;
import gregtech.registry.GTTechnology;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWires;
import gregtech.registry.GTWorldFluids;
import gregtech.registry.GTWoods;
import gregtech.resource.GeneratedPacks;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Entry point of the mod. Connects each part to the mod event bus and does nothing else. */
@Mod(GregTech.MOD_ID)
public final class GregTech {
    public static final String MOD_ID = "gregtech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GregTech(IEventBus modBus) {
        GTMaterialItems.register(modBus);
        GTOreBlocks.register(modBus);
        GTCasings.register(modBus);
        GTStorageBlocks.register(modBus);
        GTRocks.register(modBus);
        GTGround.register(modBus);
        GTLoot.register(modBus);
        GTFeatures.register(modBus);
        GTCreativeTabs.register(modBus);
        GTDataComponents.register(modBus);
        GTTools.register(modBus);
        GTElectricTools.register(modBus);
        GTSounds.register(modBus);
        GTAnvils.register(modBus);
        GTMortars.register(modBus);
        GTClayware.register(modBus);
        GTHandwork.register(modBus);
        GTTechnology.register(modBus);
        GTMachines.register(modBus);
        GTExtruderShapes.register(modBus);
        GTSelectorTags.register(modBus);
        GTCrucibles.register(modBus);
        GTSteamMachines.register(modBus);
        GTBurners.register(modBus);
        GTFluids.register(modBus);
        GTWorldFluids.register(modBus);
        GTPipes.register(modBus);
        GTItemPipes.register(modBus);
        GTHoppers.register(modBus);
        GTPipelines.register(modBus);
        GTWires.register(modBus);
        GTLaserWire.register(modBus);
        GTRedstoneWires.register(modBus);
        GTTanks.register(modBus);
        GTCells.register(modBus);
        GTMassStorage.register(modBus);
        GTRotation.register(modBus);
        GTElectric.register(modBus);
        GTReactors.register(modBus);
        GTFluxMachines.register(modBus);
        GTPowerItems.register(modBus);
        GTStorage.register(modBus);
        GTMultiblocks.register(modBus);
        GTLogistics.register(modBus);
        GTExtenders.register(modBus);
        GTBottles.register(modBus);
        GTTrees.register(modBus);
        GTPlants.register(modBus);
        GTBees.register(modBus);
        GTBales.register(modBus);
        GTBushes.register(modBus);
        GTPlacedRocks.register(modBus);
        GTWoods.register(modBus);
        GTBuildingBlocks.register(modBus);
        GTPaper.register(modBus);
        modBus.addListener(GeneratedPacks::addPacks);
        modBus.addListener(HammerRecipes::loadAtStartup);
        modBus.addListener(MortarRecipes::loadAtStartup);
        Integrations.register(modBus);
        // First in line, so that other mods can still change the result.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, OreExperience::ignoreEnchantments);
    }

    /** Shorthand for an identifier in this mod's namespace. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
