package gregtech.machine.storage.shelf;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Bookshelves and bottle crates, of planks or of metal. */
public abstract class OpenShelfBlock extends MachineBlock {
    private final @Nullable ShelfWood wood;
    private final int flammability;

    /** @param wood what it is made of, or null if it is of metal */
    protected OpenShelfBlock(MachineDefinition definition, @Nullable ShelfWood wood) {
        super(definition, Properties::noOcclusion);
        this.wood = wood;
        this.flammability = definition.parameters().getInt("gt.flammability");
    }

    public final @Nullable ShelfWood wood() {
        return wood;
    }

    @Override
    public final int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public final int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }
}
