package gregtech.worldgen.ground;

import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import gregtech.worldgen.WorldgenJson;
import gregtech.registry.OldItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * What the export says about a generator. Which of the numbers mean anything depends on the class.
 *
 * @param divider     one in so many chunks has a pit
 * @param probability one in so many chunks has a spring
 * @param springFluid how many ticks a spring waits on average, and the fluid
 * @param noSpring    whether a setting leaves out the spring, so that the lake does not fill up again
 */
public record OriginalGenerator(String name, @SerializedName("class") String className, boolean enabled, List<String> lists,
                                String block, int meta, int divider, int probability, int indicatorType, String springFluid,
                                int minY, int maxY, int amount, int range, boolean noSpring) {
    private record File(List<OriginalGenerator> generators) {}

    /** All that the original runs in a dimension by default, in its order. */
    static List<OriginalGenerator> of(String list) {
        return WorldgenJson.read(new TypeToken<File>() {}).generators().stream()
                .filter(generator -> generator.enabled && generator.lists.contains(list)).toList();
    }

    BlockState state() {
        return OldItems.find(block, meta).stream().findFirst().map(item -> ((BlockItem) item).getBlock()).map(Block::defaultBlockState)
                .orElseThrow(() -> new IllegalStateException(name + " needs " + block + " with damage value " + meta));
    }
}
