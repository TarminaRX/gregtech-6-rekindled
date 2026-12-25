package gregtech.block.building;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/** Scaffolds and ropes, which can be placed where the player is. */
public final class ClimbableItem extends BlockItem {
    private final Predicate<@Nullable Player> ignoresPlayer;

    private ClimbableItem(Block block, Predicate<@Nullable Player> ignoresPlayer) {
        super(block, new Properties());
        this.ignoresPlayer = ignoresPlayer;
    }

    public static ClimbableItem of(ScaffoldBlock scaffold) {
        return new ClimbableItem(scaffold, ScaffoldBlock::ignoresPlayer);
    }

    public static ClimbableItem of(RopeBlock rope) {
        return new ClimbableItem(rope, player -> true);
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        Player player = context.getPlayer();
        if (!ignoresPlayer.test(player)) return super.canPlace(context, state);
        BlockPos pos = context.getClickedPos();
        return state.canSurvive(context.getLevel(), pos) && context.getLevel().isUnobstructed(player,
                state.getCollisionShape(context.getLevel(), pos, CollisionContext.empty()).move(pos.getX(), pos.getY(), pos.getZ()));
    }
}
