package gregtech;

import com.mojang.logging.LogUtils;
import gregtech.registry.GTAnvils;
import gregtech.registry.GTCreativeTabs;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTTools;
import gregtech.resource.GeneratedPacks;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Entry point of the mod. Connects each part to the mod event bus and does nothing else. */
@Mod(GregTech.MOD_ID)
public final class GregTech {
    public static final String MOD_ID = "gregtech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GregTech(IEventBus modBus) {
        GTMaterialItems.register(modBus);
        GTCreativeTabs.register(modBus);
        GTDataComponents.register(modBus);
        GTTools.register(modBus);
        GTAnvils.register(modBus);
        modBus.addListener(GeneratedPacks::addPacks);
    }

    /** Shorthand for an identifier in this mod's namespace. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
