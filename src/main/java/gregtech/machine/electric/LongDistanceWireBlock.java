package gregtech.machine.electric;

import gregtech.energy.VoltageTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.List;

/** What connects two {@link LongDistanceTransformerBlock}s over any distance. It takes any number of amperes, but burns if the voltage is too high. */
public final class LongDistanceWireBlock extends Block {
    private static final float HARDNESS_OF_IRON_BLOCK = 5;
    private static final float RESISTANCE = 15;
    private static final int FLAMMABILITY = 150;
    private static final long LOWEST_VOLTAGE = 16;

    private final int tier;

    /** @param tier the number of its voltage, counting from ULV */
    public LongDistanceWireBlock(int tier) {
        super(Properties.of().mapColor(MapColor.METAL).sound(SoundType.WOOL).pushReaction(PushReaction.BLOCK)
                .strength(HARDNESS_OF_IRON_BLOCK, RESISTANCE).requiresCorrectToolForDrops());
        this.tier = tier;
    }

    /** The most it can take, which is twice of what its name says. */
    public long maxVoltage() {
        return LOWEST_VOLTAGE << 2 * tier;
    }

    /** Such as {@code EV}. */
    public String voltageName() {
        return VoltageTier.nameOf(tier);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return FLAMMABILITY;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel serverLevel) LoadedTransformers.onWireChanged(serverLevel, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (level instanceof ServerLevel serverLevel) LoadedTransformers.onWireChanged(serverLevel, pos);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.wire.voltage", ElectricTooltips.number(maxVoltage()), voltageName()).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.long_distance_wire.amperage").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.long_distance_wire.loss").withStyle(ChatFormatting.AQUA));
    }
}
