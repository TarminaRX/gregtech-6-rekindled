package gregtech.cover;

import gregtech.GregTech;
import gregtech.block.anvil.AnvilBlock;
import gregtech.block.tree.ResinHoleBlock;
import gregtech.block.tree.SapBagBlock;
import gregtech.machine.hopper.GTHopperBlock;
import gregtech.machine.burningbox.FluidizedBedBlock;
import gregtech.machine.burningbox.SolidBurningBoxBlock;
import gregtech.machine.crucible.CrucibleBlock;
import gregtech.machine.electric.BatteryBlock;
import gregtech.machine.multiblock.MultiblockPartBlock;
import gregtech.machine.rotation.CrankBlock;
import gregtech.machine.storage.CoverLimits;
import gregtech.machine.storage.mass.MassStorageBlock;
import gregtech.machine.storage.shelf.BookshelfBlock;
import gregtech.machine.storage.shelf.BottleCrateBlock;
import gregtech.machine.tank.BarrelBlock;
import gregtech.machine.tank.BarrelBlock.Kind;
import gregtech.machine.tank.MeasuringPotBlock;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTCovers;
import gregtech.registry.GTTools;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/** Which blocks take covers. In the original it is everything with a block entity of its own, but for a few exceptions. */
public final class CoverHosts {
    private CoverHosts() {}

    public static boolean isHost(@Nullable BlockEntity entity) {
        return entity != null && isHost(entity.getBlockState().getBlock());
    }

    public static boolean isHost(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(GregTech.MOD_ID)
                && !(block instanceof CrucibleBlock || block instanceof ResinHoleBlock || block instanceof BottleCrateBlock)
                && !(block instanceof CoverLimits limits && !limits.takesCovers());
    }

    static boolean allows(BlockEntity entity, Direction side, Cover cover) {
        if (!isHost(entity)) return false;
        // Books are in the way in front and at the back.
        if (entity.getBlockState().getBlock() instanceof BookshelfBlock
                && entity.getBlockState().getValue(BookshelfBlock.FACING).getAxis() == side.getAxis()) return false;
        // The rest of a hopper is too narrow.
        if (entity.getBlockState().getBlock() instanceof GTHopperBlock && side != Direction.UP) return false;
        BlockState state = entity.getBlockState();
        if (state.getBlock() instanceof CoverLimits limits && !limits.allowsCover(state, side)) return false;
        boolean onlyDecorative = entity.getBlockState().getBlock() instanceof BarrelBlock barrel && barrel.kind() != Kind.DRUM;
        return !onlyDecorative || cover.isDecorative();
    }

    /** Whether a click with a cover first does what it always does, such as putting fuel in. */
    static boolean reactsBeforeCovers(BlockEntity entity, Direction side) {
        // A mass storage does so only in front, where it takes items.
        if (entity.getBlockState().getBlock() instanceof MassStorageBlock) return entity.getBlockState().getValue(MassStorageBlock.FACING) == side;
        Block block = entity.getBlockState().getBlock();
        return block instanceof SolidBurningBoxBlock || block instanceof FluidizedBedBlock || block instanceof AnvilBlock || block instanceof BatteryBlock
                || block instanceof MeasuringPotBlock || block instanceof SapBagBlock || block instanceof CrankBlock;
    }

    /** Whether the edges of a side stand for the sides next to it, as they do for a wrench. */
    static boolean isConnector(BlockEntity entity) {
        return entity.getBlockState().getBlock() instanceof ConnectorBlock;
    }

    /** Whether somebody has something in the hand that needs all sides of a thin pipe within reach. */
    public static boolean needsWholeBlock(CollisionContext context) {
        if (!(context instanceof EntityCollisionContext user) || !(user.getEntity() instanceof Player player)) return false;
        ItemStack held = player.getMainHandItem();
        return held.is(GTTools.usableAs("crowbar")) || held.is(GTTools.MAGNIFYING_GLASS) || GTCovers.find(held) != null;
    }

    /** Parts of large machines only pass on what they are asked for. In the original they have no ticks, so nothing on them works. */
    static boolean canWork(CoverSide side) {
        return !(side.host().getBlockState().getBlock() instanceof MultiblockPartBlock);
    }

    static boolean hasTank(CoverSide side) {
        if (!canWork(side)) return false;
        // A sealed barrel is still a barrel.
        return side.host().getBlockState().getBlock() instanceof BarrelBlock || has(side, Capabilities.FluidHandler.BLOCK);
    }

    static boolean hasItems(CoverSide side) {
        return canWork(side) && has(side, Capabilities.ItemHandler.BLOCK);
    }

    private static boolean has(CoverSide side, BlockCapability<?, @Nullable Direction> capability) {
        if (side.onHost(capability, null) != null) return true;
        for (Direction direction : Direction.values()) if (side.onHost(capability, direction) != null) return true;
        return false;
    }
}
