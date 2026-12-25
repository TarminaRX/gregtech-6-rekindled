package gregtech.block.litter;

import gregtech.registry.GTPlacedRocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Knows what a rock is. Clients are not told, so that nobody can see it from afar. */
public final class RockBlockEntity extends BlockEntity {
    private ItemStack rock = ItemStack.EMPTY;

    public RockBlockEntity(BlockPos pos, BlockState state) {
        super(GTPlacedRocks.ROCK_ENTITY.get(), pos, state);
    }

    /** Empty for the ordinary rock of the dimension. */
    public ItemStack rock() {
        return rock;
    }

    public void setRock(ItemStack rock) {
        this.rock = rock.copy();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!rock.isEmpty()) tag.put("rock", rock.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        rock = ItemStack.parseOptional(registries, tag.getCompound("rock"));
    }
}
