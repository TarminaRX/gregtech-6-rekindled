package gregtech.loot;

import gregtech.machine.electric.PowerCellBlock;
import gregtech.machine.electric.PowerCellItem;
import gregtech.registry.GTPowerItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Where ZPMs come from: nobody can make one, and the original only puts them on the tables of the libraries of its
 * dungeons, at most one in each, where a pot would otherwise stand. Two of three are full and the rest are empty, see
 * {@code DungeonData.zpm}.
 */
public final class ZpmSource {
    /** How many of the ZPMs of dungeons are full, out of {@link #OUT_OF}. */
    public static final int FULL = 2;
    public static final int OUT_OF = 3;

    private ZpmSource() {}

    /** Puts a ZPM there, during world generation as well. */
    public static void place(LevelAccessor level, BlockPos pos, boolean full) {
        PowerCellItem zpm = GTPowerItems.zpm();
        ItemStack stack = zpm.withEnergy(full ? zpm.capacity() : 0);
        level.setBlock(pos, zpm.getBlock().defaultBlockState().setValue(PowerCellBlock.CHARGE, zpm.charge(stack)), Block.UPDATE_CLIENTS);
        BlockEntity placed = level.getBlockEntity(pos);
        if (placed != null) placed.applyComponentsFromItemStack(stack);
    }
}
