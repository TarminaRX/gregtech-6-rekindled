package gregtech.machine.storage;

import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.UnaryOperator;

/** Something with a front that keeps items. */
public abstract class ContainerBlock extends MachineBlock implements CoverLimits {
    protected ContainerBlock(MachineDefinition definition) {
        this(definition, UnaryOperator.identity());
    }

    protected ContainerBlock(MachineDefinition definition, UnaryOperator<Properties> changes) {
        super(definition, changes);
    }

    /** Their front has a door, a drawer or a dial on it. */
    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return side != state.getValue(facingProperty());
    }

    /** A cover that is in the way of the front after turning drops off. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide || !oldState.is(this)) return;
        Covers covers = Covers.of(level.getBlockEntity(pos));
        if (covers == null) return;
        for (Direction side : Direction.values()) {
            CoverSide cover = covers.at(side);
            if (cover != null && !allowsCover(state, side)) popResourceFromFace(level, pos, side, covers.remove(side));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ContainerBlockEntity container) container.beforeRemoval();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ContainerBlockEntity container) container.loseToExplosion();
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        SeededContainerLoot loot = stack.get(DataComponents.CONTAINER_LOOT);
        if (loot != null) {
            lines.add(tooltip("loot", Component.translatable(DungeonLoot.nameOf(loot.lootTable())).withStyle(ChatFormatting.WHITE))
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    protected static MutableComponent tooltip(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.container." + key, values);
    }

    /** What the original says in grey, which is what tools do. */
    protected static Component toolTooltip(String key) {
        return tooltip(key).withStyle(ChatFormatting.DARK_GRAY);
    }
}
