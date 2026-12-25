package gregtech.wire;

import gregtech.energy.ElectricPort;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.energy.VoltageTier;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.util.List;

/** Carries electricity. It never ticks: {@link WireBlockEntity} only does something when somebody sends current. */
public final class WireBlock extends ConnectorBlock {
    private final WireType type;

    public WireBlock(WireType type) {
        super(Properties.of().mapColor(MapColor.METAL).sound(SoundType.STONE).requiresCorrectToolForDrops()
                .strength(type.hardness(), type.resistance())
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false), type.diameter(), type.hurtsOnTouch());
        this.type = type;
    }

    public WireType type() {
        return type;
    }

    @Override
    protected boolean joins(ConnectorBlock other) {
        return other instanceof WireBlock;
    }

    /** Anything that takes or gives electricity on that side. */
    @Override
    protected boolean canConnectTo(Level level, BlockPos neighbour, Direction side) {
        BlockState state = level.getBlockState(neighbour);
        if (state.getBlock() instanceof ElectricPort port) return port.hasTerminal(state, side);
        EnergyReceiver receiver = level.getCapability(GTCapabilities.ENERGY_RECEIVER, neighbour, side);
        return receiver != null && receiver.takes(EnergyType.ELECTRICITY);
    }

    @Override
    protected MaterialToolItem connectingTool() {
        return GTTools.WIRE_CUTTER.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WireBlockEntity(pos, state);
    }

    /** Scheduled by a wire that was overloaded too often. Nothing of it is left. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof WireBlockEntity wire && wire.load().isBurning()) {
            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (type.hurtsOnTouch() && !level.isClientSide && !isInDryFoam(level, pos) && level.getBlockEntity(pos) instanceof WireBlockEntity wire) {
            ElectricShock.apply(entity, wire.powerLastTick());
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(line("voltage", number(type.voltage()), VoltageTier.nameOf(VoltageTier.atMost(type.voltage()))).withStyle(ChatFormatting.AQUA));
        lines.add(line("amperage", number(type.amperage())).withStyle(ChatFormatting.AQUA));
        lines.add(line("loss", number(type.loss())).withStyle(ChatFormatting.AQUA));
        if (type.hurtsOnTouch()) lines.add(line("contact").withStyle(ChatFormatting.DARK_RED));
        lines.add(line("wire_cutter").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.wire." + key, values);
    }

    private static String number(long number) {
        return String.format("%,d", number);
    }
}
