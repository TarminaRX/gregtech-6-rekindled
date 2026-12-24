package gregtech.block.tree;

import gregtech.registry.GTTrees;
import gregtech.registry.MaterialItemLookup;
import gregtech.material.MaterialCatalog;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A log, with bark at its ends as well or not. Axes, saws and knives peel it, which leaves a beam and the bark. */
public final class TreeLogBlock extends RotatedPillarBlock implements ToolTarget {
    static final float HARDNESS = 2;
    static final float RESISTANCE = 2;
    static final int FLAMMABILITY = 5;
    static final int FIRE_SPREAD_SPEED = 5;
    private static final long PEELING_WITH_AXE = 500;
    private static final long PEELING = 1000;

    private final TreeType type;
    private final boolean hasBarkAllAround;

    public TreeLogBlock(TreeType type, boolean hasBarkAllAround) {
        super(WoodProperties.of(HARDNESS, RESISTANCE));
        this.type = type;
        this.hasBarkAllAround = hasBarkAllAround;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        boolean axe = tool == ToolTypes.AXE;
        if (!axe && tool != ToolTypes.SAW && tool != ToolTypes.KNIFE) return 0;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState beam = GTTrees.get(type).beam().get().defaultBlockState()
                .setValue(AXIS, level.getBlockState(pos).getValue(AXIS)).setValue(TreeBeamBlock.SEAMLESS, hasBarkAllAround);
        level.setBlock(pos, beam, Block.UPDATE_ALL);
        ItemStack bark = MaterialItemLookup.stack("dust", MaterialCatalog.get().material("Bark"), 1);
        Player player = context.getPlayer();
        if (player == null || !player.getInventory().add(bark)) Block.popResource(level, pos.relative(context.getClickedFace()), bark);
        return axe ? PEELING_WITH_AXE : PEELING;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        // Seen from the log, the leaves are above it.
        if (!newState.is(this)) LeavesDecay.startAround(level, pos, type.leavesRangeSide(), 0, type.leavesRangeDown());
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FIRE_SPREAD_SPEED;
    }
}
