package gregtech.tool;

import gregtech.block.ToolLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/**
 * Plows and senses, which take everything of their kind around a block along with it. As in the original, that includes
 * torches and everything else that any tool takes off at once.
 */
public final class SweepingItem extends MaterialToolItem {
    private static final int DAMAGE_FACTOR_AGAINST_SNOW = 4;
    /** Blocks that are swept up would otherwise do the same again. All of this happens on the server thread. */
    private boolean isSweeping;

    public SweepingItem(ToolProperties properties) {
        super(properties);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        if (!isMineable(event.getState())) return 0;
        int swept = !isSweeping && event.getBreaker() instanceof ServerPlayer player ? sweep(player, tool, event.getPos()) : 0;
        if (properties() == ToolTypes.SENSE) PlantCutting.cut(event.getState(), event.getLevel().random, ToolEnchantments.fortune(event.getLevel(), tool), drops);
        return swept;
    }

    private int sweep(ServerPlayer player, ItemStack tool, BlockPos center) {
        int swept = 0;
        isSweeping = true;
        try {
            for (BlockPos next : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
                // The tool may break on the way.
                if (player.getMainHandItem() != tool || tool.isEmpty()) break;
                if (!next.equals(center) && takes(tool, player.level().getBlockState(next)) && player.gameMode.destroyBlock(next.immutable())) swept++;
            }
        } finally {
            isSweeping = false;
        }
        return swept;
    }

    private boolean takes(ItemStack tool, BlockState state) {
        return comesOffAtOnce(state) || isMineable(state) && miningLevel(tool) >= ToolLevels.requiredBy(state);
    }

    private static boolean comesOffAtOnce(BlockState state) {
        Block block = state.getBlock();
        return block instanceof BaseTorchBlock || block instanceof RedStoneWireBlock || block instanceof DiodeBlock
                || block instanceof AbstractSkullBlock || state.is(ToolTypes.INFESTED);
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
        return properties() == ToolTypes.PLOW && target instanceof SnowGolem
                ? damage * (DAMAGE_FACTOR_AGAINST_SNOW - 1) : super.getAttackDamageBonus(target, damage, source);
    }
}
