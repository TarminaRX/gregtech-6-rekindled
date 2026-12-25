package gregtech.wire.redstone;

import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTRedstoneWires;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Carries a redstone signal to everything it is connected to, and nowhere else. This one is insulated, so it looks the
 * same with and without a signal; {@link BareRedstoneWireBlock} does not.
 */
public class RedstoneWireBlock extends ConnectorBlock {
    private final RedstoneWireType type;

    public RedstoneWireBlock(RedstoneWireType type) {
        this(type, Properties.of());
    }

    protected RedstoneWireBlock(RedstoneWireType type, Properties properties) {
        super(properties.mapColor(MapColor.METAL).sound(SoundType.STONE).requiresCorrectToolForDrops()
                .strength(type.hardness(), type.resistance())
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false), type.diameter(), false);
        this.type = type;
    }

    public final RedstoneWireType type() {
        return type;
    }

    @Override
    protected boolean joins(ConnectorBlock other) {
        return other instanceof RedstoneWireBlock;
    }

    /** Pipes and the like can have covers that give a signal. */
    @Override
    protected boolean connectsToStrangers() {
        return true;
    }

    /** Whatever is there may give or take a signal now or later. */
    @Override
    protected boolean canConnectTo(Level level, BlockPos neighbour, Direction side) {
        return true;
    }

    @Override
    protected MaterialToolItem connectingTool() {
        return GTTools.WIRE_CUTTER.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RedstoneWireBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTRedstoneWires.ENTITY.get(), (tickLevel, pos, tickState, wire) -> wire.tick());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, from, isMoving);
        if (level.getBlockEntity(pos) instanceof RedstoneWireBlockEntity wire) wire.onNeighbourChanged();
    }

    // Signals. The direction leads from whoever asks to this block

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof RedstoneWireBlockEntity wire ? wire.signalTo(direction.getOpposite()) : 0;
    }

    /** As strong as a repeater. */
    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RedstoneWireBlockEntity wire ? wire.comparatorSignal() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(line("redstone_range", type.range()).withStyle(ChatFormatting.AQUA));
        lines.add(line("redstone_bandwidth", 1).withStyle(ChatFormatting.AQUA));
        lines.add(line("wire_cutter").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.wire." + key, values);
    }
}
