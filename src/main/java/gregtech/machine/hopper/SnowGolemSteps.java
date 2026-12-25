package gregtech.machine.hopper;

import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;

/** Snow golems fill the hoppers that they walk on with snowballs. */
@EventBusSubscriber(modid = "gregtech")
final class SnowGolemSteps {
    private SnowGolemSteps() {}

    @SubscribeEvent
    static void onStep(VanillaGameEvent event) {
        if (event.getCause() instanceof SnowGolem golem && event.getVanillaEvent().is(GameEvent.STEP.key())
                && !event.getLevel().isClientSide && event.getLevel().getBlockEntity(golem.getOnPos()) instanceof HopperBlockEntity hopper) {
            hopper.addSnowball();
        }
    }
}
