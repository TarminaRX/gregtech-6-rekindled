package gregtech.registry;

import gregtech.GregTech;
import gregtech.worldgen.OreDimension;
import gregtech.worldgen.OreFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What this mod can add to new chunks. {@code WorldgenResources} decides where. */
public final class GTFeatures {
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, GregTech.MOD_ID);

    public static final DeferredHolder<Feature<?>, OreFeature> ORES = FEATURES.register("ores", OreFeature::new);

    private GTFeatures() {}

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, event -> OreDimension.loadGenerators());
    }
}
