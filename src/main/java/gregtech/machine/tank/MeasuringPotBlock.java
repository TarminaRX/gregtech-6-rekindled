package gregtech.machine.tank;

import com.mojang.serialization.MapCodec;
import gregtech.fluid.FluidContainers;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTTanks;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** A little pot that fills up to a level of choice. Clicking its side changes the level. */
public final class MeasuringPotBlock extends BaseEntityBlock implements ToolTarget {
    private static final VoxelShape SHAPE = box(4, 0, 4, 12, 8, 12);

    private final MachineDefinition definition;
    private final int color;
    private final int capacity;
    private final long maximumTemperature;
    private final FluidLimits limits;

    public MeasuringPotBlock(MachineDefinition definition) {
        super(Properties.of()
                .sound(SoundType.STONE)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .noOcclusion()
                .pushReaction(PushReaction.BLOCK));
        this.definition = definition;
        this.color = definition.parameters().getInt("gt.color");
        this.capacity = definition.parameters().getInt("gt.tankcap");
        this.maximumTemperature = definition.parameters().getLong("gt.temperature");
        this.limits = FluidLimits.read(definition.parameters());
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** The colour of the material as RGB. */
    public int color() {
        return color;
    }

    public int capacity() {
        return capacity;
    }

    long maximumTemperature() {
        return maximumTemperature;
    }

    FluidLimits limits() {
        return limits;
    }

    /** It refuses what it cannot hold, so nothing can go wrong with it. */
    boolean allows(FluidStack fluid) {
        return !fluid.isEmpty() && limits.allows(fluid) && FluidLimits.temperatureOf(fluid) <= maximumTemperature;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Measuring pots are only created from the exported data");
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MeasuringPotBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTTanks.MEASURING_POT_ENTITY.get(),
                (tickLevel, pos, tickState, pot) -> pot.collectRain(tickLevel, pos));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MeasuringPotBlockEntity pot) exchange(pot, player, hand);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Pours in all that the held container has, or else fills it. */
    private static void exchange(MeasuringPotBlockEntity pot, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        FluidStack offered = FluidContainers.contentsOf(held);
        if (!offered.isEmpty() && pot.canTakeAllOf(offered)) {
            FluidContainers.drain(held, offered.getAmount()).ifPresent(rest -> {
                pot.pourIn(offered);
                FluidContainers.replaceHeld(player, hand, rest);
            });
            return;
        }
        FluidContainers.fill(held, pot.fluid()).ifPresent(filled -> {
            pot.pourOut(filled.amount());
            FluidContainers.replaceHeld(player, hand, filled.container());
        });
    }

    /** The higher the click, the more it changes. Sneaking makes the steps smaller. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && hit.getDirection().getAxis().isHorizontal()
                && level.getBlockEntity(pos) instanceof MeasuringPotBlockEntity pot) {
            double height = 16 * (hit.getLocation().y - pos.getY());
            int step = height > 6 || height <= 2 ? 5 : 1;
            if (!player.isShiftKeyDown()) step *= 10;
            pot.setLimit(pot.limit() + (height > 4 ? step : -step));
            player.displayClientMessage(Component.translatable("message.gregtech.measuring_pot.limit", pot.limit()), false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof MeasuringPotBlockEntity pot)) return 0;
        ToolTarget.tell(context, LargeTank.describe(pot.fluid(), pot.fluid().getAmount(), pot.limit()));
        return LOOKING;
    }
}
