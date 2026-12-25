package gregtech.client;

import gregtech.GregTech;
import gregtech.integration.Integrations;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** Entry point for everything that only exists on the client, such as rendering. Dedicated servers never load it. */
@Mod(value = GregTech.MOD_ID, dist = Dist.CLIENT)
public final class GregTechClient {
    public GregTechClient(IEventBus modBus) {
        modBus.addListener(MaterialItemRendering::addSharedModels);
        modBus.addListener(MaterialItemRendering::useSharedModels);
        modBus.addListener(MaterialItemRendering::addTints);
        modBus.addListener(OreBlockRendering::useBlockModelsForItems);
        modBus.addListener(OreBlockRendering::addBlockTints);
        modBus.addListener(OreBlockRendering::addItemTints);
        modBus.addListener(StorageBlockRendering::addSharedModels);
        modBus.addListener(StorageBlockRendering::useSharedModels);
        modBus.addListener(StorageBlockRendering::addBlockTints);
        modBus.addListener(StorageBlockRendering::addItemTints);
        modBus.addListener(ToolRendering::addLayerModels);
        modBus.addListener(ToolRendering::useMaterialModels);
        modBus.addListener(ToolRendering::addTints);
        modBus.addListener(AnvilRendering::addRenderer);
        modBus.addListener(AnvilRendering::addBlockTints);
        modBus.addListener(AnvilRendering::addItemTints);
        modBus.addListener(MortarRendering::addBlockTints);
        modBus.addListener(MortarRendering::addItemTints);
        modBus.addListener(MachineRendering::addBlockTints);
        modBus.addListener(MachineRendering::addItemTints);
        modBus.addListener(MachineRendering::addScreens);
        modBus.addListener(SteamMachineRendering::addBlockTints);
        modBus.addListener(SteamMachineRendering::addItemTints);
        modBus.addListener(BurnerRendering::addBlockTints);
        modBus.addListener(BurnerRendering::addItemTints);
        modBus.addListener(CrucibleRendering::addRenderers);
        modBus.addListener(CrucibleRendering::useMoldModels);
        modBus.addListener(CrucibleRendering::addBlockTints);
        modBus.addListener(CrucibleRendering::addItemTints);
        modBus.addListener(PipeModel::addLoader);
        modBus.addListener(PipeModel::addBlockTints);
        modBus.addListener(PipeModel::addItemTints);
        modBus.addListener(TransportRendering::addBlockTints);
        modBus.addListener(TransportRendering::addItemTints);
        modBus.addListener(TransportRendering::addScreens);
        modBus.addListener(AxleModel::addLoader);
        modBus.addListener(GearboxModel::addLoader);
        modBus.addListener(RotationRendering::addBlockTints);
        modBus.addListener(RotationRendering::addItemTints);
        modBus.addListener(ElectricRendering::addBlockTints);
        modBus.addListener(ElectricRendering::addItemTints);
        modBus.addListener(ElectricRendering::addScreens);
        modBus.addListener(ElectricRendering::addItemProperties);
        modBus.addListener(ReactorRendering::addRenderers);
        modBus.addListener(ReactorRendering::addBlockTints);
        modBus.addListener(ReactorRendering::addItemTints);
        modBus.addListener(ContainerRendering::addRenderer);
        modBus.addListener(ContainerRendering::addChestShape);
        modBus.addListener(ContainerRendering::addChestItems);
        modBus.addListener(ContainerRendering::addBlockTints);
        modBus.addListener(ContainerRendering::addItemTints);
        modBus.addListener(ContainerRendering::addScreens);
        modBus.addListener(MultiblockRendering::addBlockTints);
        modBus.addListener(MultiblockRendering::addItemTints);
        modBus.addListener(LogisticsRendering::addBlockTints);
        modBus.addListener(LogisticsRendering::addItemTints);
        modBus.addListener(LogisticsRendering::addScreens);
        modBus.addListener(TankRendering::addRenderer);
        modBus.addListener(TankRendering::addBlockTints);
        modBus.addListener(TankRendering::addItemTints);
        modBus.addListener(CellFilling::fillModels);
        modBus.addListener(CellFilling::addBlockTints);
        modBus.addListener(CellFilling::addItemTints);
        modBus.addListener(MassStorageRendering::addRenderer);
        modBus.addListener(MassStorageRendering::fillModels);
        modBus.addListener(MassStorageRendering::addBlockTints);
        modBus.addListener(MassStorageRendering::addItemTints);
        modBus.addListener(TreeRendering::addBlockTints);
        modBus.addListener(TreeRendering::addItemTints);
        modBus.addListener(LitterModel::addLoader);
        modBus.addListener(FluidRendering::addTextures);
        modBus.addListener(FluidRendering::showInWorld);
        modBus.addListener(FluidDisplayRendering::useFluidTextures);
        modBus.addListener(FluidDisplayRendering::addTint);
        Integrations.registerClient(modBus);
    }
}
