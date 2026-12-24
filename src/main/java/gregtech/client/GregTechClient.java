package gregtech.client;

import gregtech.GregTech;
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
    }
}
