package gregtech.client;

import gregtech.block.plant.Berry;
import gregtech.block.plant.BerryBushBlock;
import gregtech.block.plant.BerryBushBlockEntity;
import gregtech.registry.GTBushes;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.jetbrains.annotations.Nullable;

/** Colours bushes like what grows on them, and the plant pot like ceramic. */
final class PlantRendering {
    private static final int OPAQUE = 0xFF000000;
    private static final int NO_TINT = -1;
    private static final int LEAVES = 0;
    private static final int BERRIES = 1;
    private static final int UNKNOWN_BUSH = 0xFF00FF;
    private static final int RIPE = 3;

    private PlantRendering() {}

    static void addBlockTints(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, layer) -> {
            Item berry = level != null && pos != null && level.getBlockEntity(pos) instanceof BerryBushBlockEntity bush ? bush.berry() : null;
            return bush(berry, state.getValue(BerryBushBlock.STAGE), layer);
        }, GTBushes.BUSH.get());
        event.register((state, level, pos, layer) -> layer == 0 ? OPAQUE | GTBushes.PLANT_POT.get().color() : NO_TINT, GTBushes.PLANT_POT.get());
    }

    static void addItemTints(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> bush(stack.get(GTBushes.BERRY), RIPE, layer), GTBushes.BUSH);
        event.register((stack, layer) -> layer == 0 ? OPAQUE | GTBushes.PLANT_POT.get().color() : NO_TINT, GTBushes.PLANT_POT);
    }

    private static int bush(@Nullable Item item, int stage, int layer) {
        if (item == null) return OPAQUE | UNKNOWN_BUSH;
        Berry berry = Berry.of(item);
        return layer == LEAVES ? OPAQUE | berry.bush() : layer == BERRIES ? OPAQUE | berry.berryColor(stage) : NO_TINT;
    }
}
