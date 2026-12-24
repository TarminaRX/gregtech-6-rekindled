package gregtech.tool;

import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Predicate;

/** Makes a tool faster or slower on some of the blocks it can mine. */
public record SpeedRule(Predicate<BlockState> blocks, float factor) {}
