package gregtech.loot;

import gregtech.GregTech;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers what treasure needs with the game. */
@EventBusSubscriber(modid = GregTech.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class LootRegistration {
    /** The loot modifier that lets stacks land in chests like in 1.7.10. */
    public static final ResourceLocation OLD_CHEST_SLOTS = GregTech.id("old_chest_slots");

    private LootRegistration() {}

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, helper -> helper.register(OLD_CHEST_SLOTS, OldChestSlots.CODEC));
    }
}
