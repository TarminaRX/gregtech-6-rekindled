package gregtech.paint;

import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.registry.GTPipes;
import gregtech.registry.OldItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Which blocks take paint: everything of the original's registry of machines, but for a few exceptions. */
public final class Paintables {
    /** What the original calls uncoloured. */
    private static final int WHITE = 0xFFFFFF;
    /** The names of classes in the original start with this. */
    private static final String CLASS = "MultiTileEntity";
    /** Those without the class for paint, and three that refuse it. */
    private static final Set<String> REFUSING = Set.of("Ingot", "Plate", "PlateGem", "Scrap", "Sandwich", "LootCrate", "Coin", "Stick", "StickPlaced",
            "Rock", "RockPlaced", "FluidSpring", "Certificate", "Bush", "SapHoleRainbowood", "SapHoleMaple", "ResinHoleRubber");
    private static final Set<String> REFUSING_FAMILIES = Set.of("MiniPortal", "Panel");

    /** The colour that each of them has without paint. */
    private static final class Holder {
        static final Map<Block, Integer> COLORS = find();

        private static Map<Block, Integer> find() {
            Map<Block, Integer> colors = new IdentityHashMap<>();
            for (MachineDefinition definition : MachineDefinitions.matching(definition -> takesPaint(definition.originalClass()))) {
                for (Item item : OldItems.find(OldItems.MACHINES, definition.id())) {
                    if (item instanceof BlockItem block) colors.put(block.getBlock(), colorOf(definition));
                }
            }
            // Pipes are found by form and material everywhere else.
            GTPipes.fluidPipes().forEach(pipe -> colors.put(pipe.get(), colorOf(pipe.get().type().definition())));
            return Collections.unmodifiableMap(colors);
        }

        private static int colorOf(MachineDefinition definition) {
            var parameters = definition.parameters();
            return parameters.contains("gt.color") ? parameters.getInt("gt.color") & WHITE : WHITE;
        }
    }

    private Paintables() {}

    /** @param originalClass with its package */
    static boolean takesPaint(String originalClass) {
        String name = originalClass.substring(originalClass.lastIndexOf('.') + 1).substring(CLASS.length());
        return !REFUSING.contains(name) && REFUSING_FAMILIES.stream().noneMatch(name::startsWith);
    }

    public static boolean contains(Block block) {
        return Holder.COLORS.containsKey(block);
    }

    static int colorOf(Block block) {
        return Holder.COLORS.getOrDefault(block, WHITE);
    }

    public static Set<Block> all() {
        return Holder.COLORS.keySet();
    }
}
