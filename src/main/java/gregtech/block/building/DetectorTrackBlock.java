package gregtech.block.building;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DetectorRailBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** A fast rail that notices minecarts. It does not fall off. */
public final class DetectorTrackBlock extends DetectorRailBlock implements Track {
    private final float speed;

    public DetectorTrackBlock(float speed, float resistance) {
        super(Track.properties(VANILLA_HARDNESS, resistance));
        this.speed = speed;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    public MapCodec<DetectorRailBlock> codec() {
        throw new UnsupportedOperationException("Rails need a speed");
    }

    @Override
    public float speed() {
        return speed;
    }

    @Override
    public float getRailMaxSpeed(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        return Track.maximumSpeed(speed, state, level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean movedByPiston) {}

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(speedTooltip());
    }
}
