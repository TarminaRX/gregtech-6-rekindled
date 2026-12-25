package gregtech.resource;

import gregtech.GregTech;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Adds the in-memory packs to the game. They sit at the bottom, so any other pack can override them. */
public final class GeneratedPacks {
    private static final Component TITLE = Component.literal("GregTech generated resources");

    private GeneratedPacks() {}

    public static void addPacks(AddPackFindersEvent event) {
        PackType type = event.getPackType();
        Map<ResourceLocation, String> files = createFiles(type);
        event.addRepositorySource(packs -> packs.accept(createPack(type, files)));
    }

    static Map<ResourceLocation, String> createFiles(PackType type) {
        Map<ResourceLocation, String> files = switch (type) {
            case CLIENT_RESOURCES -> merge(MaterialAssets.create(), ToolAssets.create(), AnvilAssets.create());
            case SERVER_DATA -> merge(MaterialItemTags.create(), ToolData.create(), AnvilData.create());
        };
        switch (type) {
            case CLIENT_RESOURCES -> {
                OreAssets.addTo(files);
                RockAssets.addTo(files);
                GroundAssets.addTo(files);
                MachineAssets.addTo(files);
                TechnologyAssets.addTo(files);
                MachineItemResources.addAssetsTo(files);
                SteamMachineAssets.addTo(files);
                BurnerAssets.addTo(files);
                MortarAssets.addTo(files);
                HandworkAssets.addTo(files);
                CasingAssets.addTo(files);
                StorageBlockAssets.addTo(files);
                CrucibleAssets.addTo(files);
                TankAssets.addTo(files);
                CellResources.addAssetsTo(files);
                SmallTankAssets.addTo(files);
                DrinkAssets.addTo(files);
                MassStorageAssets.addTo(files);
                FluidAssets.addTo(files);
                PipeAssets.addTo(files);
                TransportAssets.addTo(files);
                WireAssets.addTo(files);
                LaserWireResources.addAssetsTo(files);
                RedstoneWireAssets.addTo(files);
                RotationAssets.addTo(files);
                ElectricAssets.addTo(files);
                ReactorAssets.addTo(files);
                SensorAssets.addTo(files);
                ComputerResources.addAssetsTo(files);
                SuitResources.addAssetsTo(files);
                PowerAssets.addTo(files);
                ContainerAssets.addTo(files);
                LootAssets.addTo(files);
                MultiblockAssets.addTo(files);
                LogisticsAssets.addTo(files);
                TreeAssets.addTo(files);
                PlantAssets.addTo(files);
                BeeAssets.addTo(files);
                LitterAssets.addTo(files);
                WoodAssets.addTo(files);
                BuildingAssets.addTo(files);
                PaintAssets.addTo(files);
                MiscAssets.addTo(files);
                PaperAssets.addTo(files);
                BookAssets.addTo(files);
                FoodAssets.addTo(files);
                GadgetAssets.addTo(files);
                ToolAssets.addNamesTo(files);
                GunAssets.addNamesTo(files);
                FightAssets.addTo(files);
            }
            case SERVER_DATA -> {
                DyeTags.addTo(files);
                OreBlockTags.addTo(files);
                OreLootTables.addTo(files);
                RockData.addTo(files);
                WorldgenResources.addTo(files);
                GroundData.addTo(files);
                MachineData.addTo(files);
                TechnologyData.addTo(files);
                MachineItemResources.addDataTo(files);
                SteamMachineData.addTo(files);
                BurnerData.addTo(files);
                MortarData.addTo(files);
                HandworkData.addTo(files);
                CasingData.addTo(files);
                StorageBlockData.addTo(files);
                CrucibleData.addTo(files);
                TankData.addTo(files);
                CellResources.addDataTo(files);
                MassStorageData.addTo(files);
                FluidAssets.addTagsTo(files);
                PipeData.addTo(files);
                TransportData.addTo(files);
                WireData.addTo(files);
                LaserWireResources.addDataTo(files);
                RedstoneWireData.addTo(files);
                HandToolCrafting.addTo(files);
                MoreToolCrafting.addTo(files);
                GunCrafting.addTo(files);
                MoreToolTags.addTo(files);
                GadgetData.addTo(files);
                LootData.addTo(files);
                ElectricToolData.addTo(files);
                RotationData.addTo(files);
                ElectricData.addTo(files);
                ReactorData.addTo(files);
                SensorData.addTo(files);
                ComputerResources.addDataTo(files);
                SuitResources.addDataTo(files);
                PowerData.addTo(files);
                ContainerData.addTo(files);
                MultiblockData.addTo(files);
                LogisticsData.addTo(files);
                TreeData.addTo(files);
                PlantData.addTo(files);
                BeeData.addTo(files);
                LitterAssets.addTagsTo(files);
                WoodData.addTo(files);
                BuildingData.addTo(files);
                DrinkData.addTo(files);
                MiscData.addTo(files);
                BookData.addTo(files);
                SmeltingRecipes.addTo(files);
                FoodTags.addTo(files);
                FoodCrafting.addTo(files);
                FoodSmelting.addTo(files);
            }
        }
        return files;
    }

    @SafeVarargs
    private static Map<ResourceLocation, String> merge(Map<ResourceLocation, String>... parts) {
        Map<ResourceLocation, String> merged = new HashMap<>();
        for (Map<ResourceLocation, String> part : parts) {
            part.forEach((file, content) -> {
                String other = merged.put(file, content);
                if (other != null && !other.equals(content)) throw new IllegalStateException("Generated twice: " + file);
            });
        }
        return merged;
    }

    private static Pack createPack(PackType type, Map<ResourceLocation, String> files) {
        PackLocationInfo location = new PackLocationInfo(
                GregTech.MOD_ID + "_generated", TITLE, PackSource.BUILT_IN, Optional.empty());
        Pack.Metadata metadata = new Pack.Metadata(
                TITLE, PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of(), true);
        PackSelectionConfig alwaysOnAtBottom = new PackSelectionConfig(true, Pack.Position.BOTTOM, true);
        return new Pack(location, supplierOf(new GeneratedPack(location, type, files)), metadata, alwaysOnAtBottom);
    }

    private static Pack.ResourcesSupplier supplierOf(PackResources resources) {
        return new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo location) {
                return resources;
            }

            @Override
            public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return resources;
            }
        };
    }
}
