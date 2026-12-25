package gregtech.tool.fight;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers what the enchantments of this mod need beyond their data files. */
@EventBusSubscriber(modid = GregTech.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class FightRegistry {
    private FightRegistry() {}

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, GregTech.id("irradiate"), () -> Irradiating.CODEC);
    }
}
