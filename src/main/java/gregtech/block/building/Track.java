package gregtech.block.building;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.material.PushReaction;

/** What all rails of ours have in common. They only show how fast they are between two others on a straight line. */
interface Track {
    float VANILLA_SPEED = 0.4F;
    float VANILLA_HARDNESS = 0.7F;
    /** Any faster would be faster than the world loads. */
    float SPEED_NEAR_UNLOADED = 1;
    int LOADED_DISTANCE = 17;
    int BEST_FACTOR = 10;
    /** Changes a rail without anybody hearing of it. Rails that are not pushed by a piston tell their neighbours. */
    int UPDATE_QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_MOVE_BY_PISTON;

    /** In blocks per tick. */
    float speed();

    static Properties properties(float hardness, float resistance) {
        return Properties.of().noCollission().strength(hardness, resistance).sound(SoundType.METAL).pushReaction(PushReaction.NORMAL);
    }

    static float maximumSpeed(float speed, BlockState state, Level level, BlockPos pos) {
        RailShape shape = shapeOf(state);
        boolean isFast = shape == RailShape.NORTH_SOUTH && isBetween(level, pos, Axis.Z, RailShape.NORTH_SOUTH)
                || (shape == RailShape.NORTH_SOUTH || shape == RailShape.EAST_WEST) && isBetween(level, pos, Axis.X, RailShape.EAST_WEST);
        if (!isFast) return Math.min(speed, VANILLA_SPEED);
        return level.isAreaLoaded(pos, LOADED_DISTANCE) ? speed : Math.min(speed, SPEED_NEAR_UNLOADED);
    }

    private static boolean isBetween(Level level, BlockPos pos, Axis axis, RailShape shape) {
        for (Direction.AxisDirection direction : Direction.AxisDirection.values()) {
            BlockState neighbour = level.getBlockState(pos.relative(Direction.fromAxisAndDirection(axis, direction)));
            if (!(neighbour.getBlock() instanceof Track) || shapeOf(neighbour) != shape) return false;
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    static RailShape shapeOf(BlockState state) {
        return state.getValue(((BaseRailBlock) state.getBlock()).getShapeProperty());
    }

    default Component speedTooltip() {
        return Component.translatable("tooltip.gregtech.rail_speed", Float.toString(Math.min(BEST_FACTOR, speed() / VANILLA_SPEED)))
                .withStyle(ChatFormatting.AQUA);
    }
}
