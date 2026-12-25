package gregtech.machine.handwork;

import gregtech.fluid.MaterialFluids;
import gregtech.machine.MachineDefinition;
import gregtech.machine.crucible.MetalReceiver;
import gregtech.machine.tank.LargeTank;
import gregtech.material.Material;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.registry.GTHandwork;
import gregtech.registry.GTTools;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.electric.ElectricToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A mixing bowl or a bathing pot. Items go into the middle and fluids over the rim, and a click on the top does the work.
 * A bowl can also be stirred with an electric mixer, which is not tiring.
 */
public final class VesselBlock extends HandworkBlock implements MetalReceiver {
    private static final VoxelShape OUTLINE = box(0, 0, 0, 16, 8, 16);
    private static final VoxelShape HOLLOW = hollow(0, 2);
    private static final VoxelShape HOLLOW_ON_TABLE = Shapes.or(box(0, 0, 0, 16, 8, 16), hollow(8, 2));
    /** Also the size of the symbol for the recipe viewer. */
    private static final int RIM = 2;
    private static final int ENERGY_PER_EFFORT = 4;

    private final VesselKind kind;
    private final boolean isTable;

    public VesselBlock(MachineDefinition definition, VesselKind kind, boolean isTable) {
        super(definition);
        this.kind = kind;
        this.isTable = isTable;
    }

    /** Things can fall into it. */
    private static VoxelShape hollow(int bottom, int floor) {
        int top = bottom + 8;
        return Shapes.or(box(0, bottom, 0, 16, bottom + floor, 16),
                box(0, bottom, 0, 2, top, 16), box(14, bottom, 0, 16, top, 16),
                box(0, bottom, 0, 16, top, 2), box(0, bottom, 14, 16, top, 16));
    }

    public VesselKind kind() {
        return kind;
    }

    public boolean isTable() {
        return isTable;
    }

    int capacity() {
        return definition().parameters().getInt("gt.tankcap");
    }

    @Override
    public List<Component> description() {
        return List.of(GTHandwork.recipesOf(kind.recipes()), GTHandwork.line("usage." + kind.usage()), GTHandwork.line("click_top"),
                GTHandwork.line("magnifying_glass"));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VesselBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return serverTicker(level, type, GTHandwork.VESSEL_ENTITY.get(), (tickLevel, pos, tickState, vessel) -> vessel.collectRain(tickLevel, pos));
    }

    @Override
    protected VoxelShape shape(BlockState state) {
        return isTable ? Shapes.block() : OUTLINE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isTable ? HOLLOW_ON_TABLE : HOLLOW;
    }

    /** With a mixer in the hand, the mixer does the work or nobody. */
    @Override
    protected boolean reactsTo(BlockState state, ItemStack held, Direction side) {
        return kind != VesselKind.BOWL || side != Direction.UP || !held.is(GTTools.usableAs("mixer"));
    }

    @Override
    protected void click(Level level, BlockPos pos, Hand hand, BlockHitResult hit) {
        if (hitsSymbol(pos, hit, RIM, RIM) || !(level.getBlockEntity(pos) instanceof VesselBlockEntity vessel)) return;
        boolean onTop = hit.getDirection() == Direction.UP;
        if (onTop && !hand.isAlive()) return;
        new VesselClick(vessel, hand).perform(onTop, onTop && isInside(locationIn(pos, hit)));
    }

    private static boolean isInside(Vec3 location) {
        double rim = RIM / 16.0;
        return location.x > rim && location.x < 1 - rim && location.z > rim && location.z < 1 - rim;
    }

    @Override
    protected void playClickSound(Level level, BlockPos pos, BlockState state, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP || hitsSymbol(pos, hit, RIM, RIM)
                || !(level.getBlockEntity(pos) instanceof VesselBlockEntity vessel) || !vessel.surface().isThere()) return;
        level.playLocalSound(pos, vessel.surface().fluid().isEmpty() ? SoundEvents.SAND_BREAK : SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 1, 1, false);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof VesselBlockEntity vessel)) return 0;
        if (tool == ElectricToolTypes.MIXER && kind == VesselKind.BOWL && context.getClickedFace() == Direction.UP) {
            return vessel.work().map(recipe -> Math.max(1, Math.ceilDiv(Math.max(1, Math.abs(recipe.totalEnergy())), ENERGY_PER_EFFORT))).orElse(0L);
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        tell(context, "input", vessel.tanks().inputs(), vessel);
        tell(context, "output", vessel.tanks().outputs(), vessel);
        if (vessel.tanks().visible().isEmpty()) ToolTarget.tell(context, "handwork.no_fluids");
        return LOOKING;
    }

    private static void tell(UseOnContext context, String key, List<FluidStack> tanks, VesselBlockEntity vessel) {
        tanks.stream().filter(fluid -> !fluid.isEmpty()).forEach(fluid ->
                ToolTarget.tell(context, "handwork." + key, LargeTank.describe(fluid, fluid.getAmount(), vessel.tanks().capacity())));
    }

    /** One unit at a time falls in from a faucet, and only if all of it fits. */
    @Override
    public long catchMetal(Level level, BlockPos pos, Material material, long available, long temperature) {
        if (!(level.getBlockEntity(pos) instanceof VesselBlockEntity vessel)) return 0;
        long amount = Math.min(available, MaterialUnits.UNIT);
        FluidStack fluid = MaterialFluids.stack(material, MatterState.LIQUID, amount, Rounding.DOWN);
        if (fluid.isEmpty() || vessel.tanks().fill(fluid, FluidAction.SIMULATE) != fluid.getAmount()) return 0;
        vessel.tanks().fill(fluid, FluidAction.EXECUTE);
        return amount;
    }
}
