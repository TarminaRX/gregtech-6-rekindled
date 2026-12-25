package gregtech.machine.multiblock.tank;

import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockMainBlock;
import gregtech.machine.multiblock.process.LargeTankProcess.Limits;
import gregtech.machine.tank.LargeTank;
import gregtech.material.MaterialCatalog;
import gregtech.tool.ToolProperties;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** The valve of a tank of 3x3x3 or 5x5x5 blocks. It is in the middle of any side of it, also the top or the bottom. */
public final class LargeTankBlock extends MultiblockMainBlock {
    private final int capacity;
    private final int flammability;
    private final Limits limits;

    public LargeTankBlock(MachineDefinition definition) {
        super(definition);
        CompoundTag parameters = definition.parameters();
        this.capacity = Math.toIntExact(parameters.getLong("gt.tankcap"));
        this.flammability = parameters.getInt("gt.flammability");
        this.limits = new Limits(parameters.getBoolean("gt.gasproof"), parameters.getBoolean("gt.acidproof"),
                parameters.getBoolean("gt.plasmaproof"), parameters.getBoolean("gt.magicproof"),
                MaterialCatalog.get().material(parameters.getString("gt.material")).meltingPoint(),
                definition.originalClass().endsWith("Wood"));
    }

    public int capacity() {
        return capacity;
    }

    public Limits limits() {
        return limits;
    }

    @Override
    public DirectionProperty facingProperty() {
        return BlockStateProperties.FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(facingProperty(), facingTowardsPlayer(context));
    }

    @Override
    public LargeTankBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeTankBlockEntity(pos, state);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        long effort = context.getLevel().getBlockEntity(context.getClickedPos()) instanceof LargeTankBlockEntity tank
                ? tank.useTool(tool, context) : 0;
        return effort > 0 ? effort : super.useTool(tool, context);
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        lines.add(LargeTank.describe(FluidStack.EMPTY, 0, capacity).copy().withStyle(ChatFormatting.AQUA));
        lines.add(line("funnel_and_tap"));
        lines.add(line("no_power_conductors"));
        if (limits.onlySimple()) lines.add(line("only_simple"));
        if (limits.gasProof()) lines.add(line("gas_proof"));
        if (limits.acidProof()) lines.add(line("acid_proof"));
        if (limits.plasmaProof()) lines.add(line("plasma_proof"));
        if (limits.magicProof()) lines.add(line("magic_proof"));
        lines.add(line("melts_down", limits.meltingPoint()).withStyle(ChatFormatting.DARK_RED));
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.tank." + key, values).withStyle(ChatFormatting.GOLD);
    }
}
