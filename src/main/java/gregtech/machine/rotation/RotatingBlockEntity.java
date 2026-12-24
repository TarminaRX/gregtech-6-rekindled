package gregtech.machine.rotation;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A machine that hands energy to the blocks around it. Most of them turn, or are turned. */
public abstract class RotatingBlockEntity extends BlockEntity {
    /** How loud the original lets its machines and its lighter parts rattle. */
    public static final float MACHINE_VOLUME = 0.2F;
    public static final float PART_VOLUME = 0.1F;
    private static final int TICKS_BETWEEN_SOUNDS = 20;

    private final EnergyNeighbours neighbours = new EnergyNeighbours(this);

    protected RotatingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected final EnergyNeighbours neighbours() {
        return neighbours;
    }

    /** Changes nothing but the looks, so no other block has to know. */
    protected final void show(BlockState state) {
        if (state != getBlockState()) level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    protected final void playSound(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1, 1);
    }

    /** Called every tick on a client while something moves. Machines next to each other take turns. */
    public static void rattle(Level level, BlockPos pos, float volume) {
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), TICKS_BETWEEN_SOUNDS) != 0) return;
        level.playLocalSound(pos, SoundEvents.MINECART_RIDING, SoundSource.BLOCKS, volume, 1, false);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        neighbours.forget();
    }
}
