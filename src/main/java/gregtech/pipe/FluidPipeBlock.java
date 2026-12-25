package gregtech.pipe;

import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolProperties;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;

/** A pipe for liquids and gases. {@link FluidPipeBlockEntity} holds what is inside. */
public final class FluidPipeBlock extends ConnectorBlock {
    private final FluidPipeType type;

    public FluidPipeBlock(FluidPipeType type) {
        super(propertiesOf(type), type.size().diameter(), type.hurtsOnTouch());
        this.type = type;
    }

    public FluidPipeType type() {
        return type;
    }

    private static Properties propertiesOf(FluidPipeType type) {
        Properties properties = Properties.of()
                .strength(type.hardness(), type.resistance())
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false);
        return switch (type.definition().harvestTool()) {
            case "wrench" -> properties.mapColor(MapColor.METAL).sound(SoundType.STONE).requiresCorrectToolForDrops();
            // These come off by hand as well.
            case "axe" -> properties.mapColor(MapColor.WOOD).sound(SoundType.WOOD);
            case "shears" -> properties.mapColor(MapColor.WOOL).sound(SoundType.WOOL);
            default -> throw new IllegalStateException("No pipes are picked up with " + type.definition().harvestTool());
        };
    }

    @Override
    protected boolean joins(ConnectorBlock other) {
        return other instanceof FluidPipeBlock;
    }

    /** A block that has a tank on that side, or a cauldron if the pipe can hold a third of one. */
    @Override
    protected boolean canConnectTo(Level level, BlockPos neighbour, Direction side) {
        if (Cauldrons.isCauldron(level.getBlockState(neighbour))) return type.capacity() >= Cauldrons.ONE_THIRD;
        IFluidHandler tanks = level.getCapability(Capabilities.FluidHandler.BLOCK, neighbour, side);
        return tanks != null && !Cauldrons.isAccess(tanks) && tanks.getTanks() > 0;
    }

    @Override
    protected MaterialToolItem connectingTool() {
        return GTTools.WRENCH.get();
    }

    /** A wrench connects, a thermometer and a magnifying glass look inside. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        long effort = super.useTool(tool, context);
        if (effort > 0 || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof FluidPipeBlockEntity pipe)) return effort;
        return PipeInspection.inspect(tool, context, pipe);
    }

    /** It has no ticker, because {@link FluidPipeTicker} takes care of all pipes together. */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidPipeBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe) {
            pipe.pourIntoNeighbours();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (type.hurtsOnTouch() && !level.isClientSide && !isInDryFoam(level, pos) && level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe) {
            pipe.touch(entity);
        }
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return ConnectorFoam.at(level, pos) == null ? type.flammability() : 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return ConnectorFoam.at(level, pos) == null ? type.flammability() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(line("bandwidth", type.capacity() / 2).withStyle(ChatFormatting.AQUA));
        lines.add(line("capacity", type.capacity()).withStyle(ChatFormatting.AQUA));
        if (type.size().tanks() > 1) lines.add(line("amount", type.size().tanks()).withStyle(ChatFormatting.AQUA));
        lines.add(line("melts_down", type.maxTemperature()).withStyle(ChatFormatting.DARK_RED));
        if (type.gasProof()) lines.add(line("gas_proof").withStyle(ChatFormatting.GOLD));
        if (type.acidProof()) lines.add(line("acid_proof").withStyle(ChatFormatting.GOLD));
        if (type.plasmaProof()) lines.add(line("plasma_proof").withStyle(ChatFormatting.GOLD));
        if (type.magicProof()) lines.add(line("magic_proof").withStyle(ChatFormatting.GOLD));
        if (type.hurtsOnTouch()) lines.add(line("contact").withStyle(ChatFormatting.DARK_RED));
        lines.add(line("wrench").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static MutableComponent line(String key, Object... values) {
        return Component.translatable("tooltip.gregtech.pipe." + key, values);
    }

    private static MutableComponent line(String key, long number) {
        return line(key, (Object) String.format("%,d", number));
    }
}
