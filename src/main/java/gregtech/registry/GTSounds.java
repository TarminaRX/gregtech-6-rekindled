package gregtech.registry;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sounds of the mod. The files are listed in {@code assets/gregtech/sounds.json}. */
public final class GTSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, GregTech.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> WRENCH = register("wrench");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCREWDRIVER = register("screwdriver");

    private GTSounds() {}

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(GregTech.id(name)));
    }
}
