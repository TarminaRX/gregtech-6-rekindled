package gregtech.registry;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sounds of the mod. The files are listed in {@code assets/gregtech/sounds.json}.
 *
 * <p>The original borrows those of chainsaws and drills from IndustrialCraft. Here they borrow from vanilla.
 */
public final class GTSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, GregTech.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> WRENCH = register("wrench");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCREWDRIVER = register("screwdriver");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAINSAW_WORKING = register("chainsaw_working");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAINSAW_HITTING = register("chainsaw_hitting");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOFT_DRILL = register("soft_drill");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARD_DRILL = register("hard_drill");

    private GTSounds() {}

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(GregTech.id(name)));
    }
}
