package gregtech.block.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Planks, as hard as those of vanilla unless their wood is dead. */
public final class TreePlanksBlock extends Block {
    static final float HARDNESS = 2;
    static final float RESISTANCE = 3;
    static final int FLAMMABILITY = 20;
    static final int FIRE_SPREAD_SPEED = 5;

    private final boolean isFireproof;

    public TreePlanksBlock(boolean isSoft, boolean isFireproof) {
        super(WoodProperties.of(isSoft ? HARDNESS / 2 : HARDNESS, RESISTANCE, isFireproof));
        this.isFireproof = isFireproof;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return isFireproof ? 0 : FIRE_SPREAD_SPEED;
    }
}
