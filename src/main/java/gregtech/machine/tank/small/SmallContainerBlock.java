package gregtech.machine.tank.small;

import com.mojang.serialization.MapCodec;
import gregtech.machine.storage.CoverLimits;
import gregtech.drink.Drink;
import gregtech.drink.Drinking;
import gregtech.fluid.FluidContainers;
import gregtech.machine.MachineDefinition;
import gregtech.machine.tank.LargeTank;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSmallTanks;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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

import java.util.ArrayList;
import java.util.List;

/** A small container that somebody has put down. Pipes cannot reach it, only hands, taps and rain. */
public final class SmallContainerBlock extends BaseEntityBlock implements ToolTarget, CoverLimits {
    /** The gauge of a gas cylinder has eight parts, from the bottom to the top. Sneaking makes the steps ten times smaller. */
    private static final int[] GAUGE = {-500, -100, -50, -10, 10, 50, 100, 500};
    private static final int FINER = 10;

    /** What it holds without harm. Read once, because pipes and machines ask all the time. */
    private record Limits(boolean liquid, boolean gas, boolean acid, boolean plasma, boolean magic, long temperature) {}

    private final SmallContainerKind kind;
    private final MachineDefinition definition;
    private final Limits limits;
    private final int color;
    private final int capacity;

    public SmallContainerBlock(SmallContainerKind kind, MachineDefinition definition) {
        super(Properties.of()
                .sound(SoundType.STONE)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .noOcclusion()
                .pushReaction(PushReaction.BLOCK));
        this.kind = kind;
        this.definition = definition;
        this.color = definition.parameters().getInt("gt.color");
        this.capacity = definition.parameters().getInt("gt.tankcap");
        this.limits = new Limits(definition.parameters().getBoolean("gt.liquidproof"), definition.parameters().getBoolean("gt.gasproof"),
                definition.parameters().getBoolean("gt.acidproof"), definition.parameters().getBoolean("gt.plasmaproof"),
                definition.parameters().getBoolean("gt.magicproof"), definition.parameters().getLong("gt.temperature"));
    }

    public SmallContainerKind kind() {
        return kind;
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
        return limits.temperature;
    }

    /** It refuses what it cannot hold, so nothing can go wrong with it. */
    public boolean allows(FluidStack fluid) {
        return !fluid.isEmpty() && (GTFluids.isGas(fluid) ? limits.gas : limits.liquid)
                && (limits.acid || !GTFluids.is(fluid.getFluid(), "ACID")) && (limits.plasma || !GTFluids.is(fluid.getFluid(), "PLASMA"))
                && (limits.magic || !GTFluids.is(fluid.getFluid(), "MAGIC")) && fluid.getFluidType().getTemperature(fluid) <= limits.temperature;
    }

    /** What a tooltip says about it. The words belong to {@code tooltip.gregtech.tank}. */
    List<String> strengths() {
        List<String> strengths = new ArrayList<>();
        if (limits.liquid) strengths.add("liquid_proof");
        if (limits.gas) strengths.add("gas_proof");
        if (limits.acid) strengths.add("acid_proof");
        if (limits.plasma) strengths.add("plasma_proof");
        if (limits.magic) strengths.add("magic_proof");
        return strengths;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Small containers are only created from the exported data");
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return kind.shape();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SmallContainerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !kind.isOpen() ? null : createTickerHelper(type, GTSmallTanks.CONTAINER_ENTITY.get(),
                (tickLevel, pos, tickState, container) -> container.collectRain(tickLevel, pos));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.getBlockEntity(pos) instanceof SmallContainerBlockEntity container && player instanceof ServerPlayer drinker) {
            if (!exchange(container, player, hand)) drink(container, drinker, hit.getDirection());
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Pours in all that the held item has, or else fills it. */
    private static boolean exchange(SmallContainerBlockEntity container, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        FluidStack offered = FluidContainers.contentsOf(held);
        if (!offered.isEmpty() && container.canTakeAllOf(offered)) {
            var rest = FluidContainers.drain(held, offered.getAmount());
            if (rest.isPresent()) {
                container.fill(offered);
                FluidContainers.replaceHeld(player, hand, rest.get());
                return true;
            }
        }
        var filled = FluidContainers.fill(held, container.fluid());
        filled.ifPresent(full -> {
            container.pourOut(full.amount());
            FluidContainers.replaceHeld(player, hand, full.container());
        });
        return filled.isPresent();
    }

    private void drink(SmallContainerBlockEntity container, ServerPlayer player, Direction side) {
        if (kind.canDrinkFrom(side) && Drinking.fromBlock(player, container.fluid())) container.pourOut(Drink.AMOUNT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof SmallContainerBlockEntity container && player instanceof ServerPlayer drinker) {
            if (kind.hasLimit() && hit.getDirection().getAxis().isHorizontal()) {
                double height = GAUGE.length * (hit.getLocation().y - pos.getY());
                int step = GAUGE[Math.clamp((int) Math.ceil(height) - 1, 0, GAUGE.length - 1)];
                container.setLimit(container.limit() + (player.isShiftKeyDown() ? step / FINER : step));
                player.displayClientMessage(Component.translatable("message.gregtech.measuring_pot.limit", container.limit()), false);
            } else {
                drink(container, drinker, hit.getDirection());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof SmallContainerBlockEntity container)) return 0;
        ToolTarget.tell(context, LargeTank.describe(container.fluid(), container.fluid().getAmount(), container.limit()));
        return LOOKING;
    }

    @Override
    public boolean takesCovers() {
        return false;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return false;
    }
}
