package gregtech.tool.electric;

import gregtech.tool.ToolProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;
import java.util.Optional;

/**
 * One kind of electric tool. {@link ElectricToolTypes} has them all.
 *
 * @param path       its identifier
 * @param originalId its damage value in the original
 * @param tier       of its motor and its battery, 1 for LV
 * @param properties its numbers. Everything that is called wear costs power
 * @param usedAs     the tool that blocks take it for
 * @param usableAs   the tools that recipes take it for
 * @param otherMode  what it becomes when somebody sneaks and uses it
 * @param conversion what it does to the drops of a block
 * @param placings   what it takes from the inventory and puts down; the first that works counts
 */
public record ElectricToolType(String path, int originalId, int tier, ToolProperties properties, ToolProperties usedAs,
                               List<String> usableAs, Optional<String> otherMode, DropConversion conversion, List<Placing> placings) {
    private static final long LOWEST_VOLTAGE = 8;

    @FunctionalInterface
    public interface DropConversion {
        DropConversion NONE = (event, tool, properties, drops) -> 0;

        /** @return how much work it was, in units of {@link ToolProperties.Wear#perConversion} */
        int convert(BlockDropsEvent event, ItemStack tool, ToolProperties properties, List<ItemStack> drops);
    }

    @FunctionalInterface
    public interface Placing {
        /** Called on the server only, and only with a player. */
        boolean place(UseOnContext context);
    }

    public long voltage() {
        return LOWEST_VOLTAGE << 2 * tier;
    }

    /** The colour of the housing, as the name of the material that has it. */
    public String housing() {
        return switch (tier) {
            case 1 -> "Orange";
            case 2 -> "Red";
            default -> "Blue";
        };
    }
}
