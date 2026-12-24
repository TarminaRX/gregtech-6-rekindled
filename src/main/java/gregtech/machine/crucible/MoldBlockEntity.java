package gregtech.machine.crucible;

import gregtech.machine.melting.MoldProcess;
import gregtech.machine.melting.MoldShapes;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTDataComponents;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolTarget;
import gregtech.tool.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import java.util.EnumSet;
import java.util.Set;

/** A mold with its shape. It can take metal from the crucibles around it by itself. */
public final class MoldBlockEntity extends CastingBlockEntity {
    /** Tells the model which squares are carved out. */
    public static final ModelProperty<Integer> SHAPE = new ModelProperty<>();

    private static final String SHAPE_TAG = "shape";
    private static final String INPUTS_TAG = "automatic_inputs";
    private static final String REDSTONE_TAG = "needs_redstone";
    private static final int TICKS_BETWEEN_POURING = 20;
    private static final int POURING_TICK = 5;

    /** The sides that metal flows in from without a click. */
    private final Set<Direction> automaticInputs = EnumSet.noneOf(Direction.class);
    private boolean needsRedstone;
    /** Something next to it has changed, so it is worth a look before the usual time. */
    private boolean neighbourChanged;

    public MoldBlockEntity(BlockPos pos, BlockState state) {
        super(GTCrucibles.MOLD_ENTITY.get(), pos, state, processOf((MoldBlock) state.getBlock()));
    }

    private static MoldProcess processOf(MoldBlock block) {
        return new MoldProcess(block.material(), block.isAcidProof());
    }

    public int shape() {
        return process().shape();
    }

    void setShape(int shape) {
        process().setShape(shape);
        setChanged();
        sendToClients();
    }

    void onNeighbourChanged() {
        neighbourChanged = true;
    }

    @Override
    protected void refill(Level level, BlockPos pos, boolean wasEmptied) {
        boolean isTime = wasEmptied || level.getGameTime() % TICKS_BETWEEN_POURING == POURING_TICK || needsRedstone && neighbourChanged;
        neighbourChanged = false;
        if (!isTime || automaticInputs.isEmpty() || needsRedstone && !level.hasNeighborSignal(pos)) return;
        for (Direction side : CrossingBlock.SIDES) {
            if (automaticInputs.contains(side) && MetalSource.pourFrom(level, pos, side, this)) return;
        }
    }

    /** Clicked near an edge of the top, a monkey wrench opens or closes that side. In the middle it is about redstone. */
    long useMonkeyWrench(UseOnContext context) {
        if (context.getClickedFace() != Direction.UP) return 0;
        Direction side = clickedSide(context);
        if (side.getAxis().isHorizontal()) {
            if (!automaticInputs.remove(side)) automaticInputs.add(side);
            tellInput(context, side);
        } else {
            needsRedstone = !needsRedstone;
            tellRedstone(context);
        }
        setChanged();
        return Hammerable.NORMAL_EFFORT;
    }

    long useSoftHammer(UseOnContext context) {
        automaticInputs.clear();
        needsRedstone = false;
        setChanged();
        ToolTarget.tell(context, "mold.reset");
        return Hammerable.NORMAL_EFFORT;
    }

    long inspect(UseOnContext context) {
        Component shape = MoldShapes.formOf(shape())
                .map(form -> Component.translatable("message.gregtech.mold.shape", form.displayName()))
                .orElseGet(() -> Component.translatable("tooltip.gregtech.crucible.mold_uncarved"));
        ToolTarget.tell(context, shape.copy().withStyle(ChatFormatting.AQUA));
        if (context.getClickedFace() == Direction.UP) {
            Direction side = clickedSide(context);
            if (side.getAxis().isHorizontal()) tellInput(context, side);
        }
        tellRedstone(context);
        return ToolTarget.LOOKING;
    }

    private void tellInput(UseOnContext context, Direction side) {
        ToolTarget.tell(context, automaticInputs.contains(side) ? "mold.input_on" : "mold.input_off");
    }

    private void tellRedstone(UseOnContext context) {
        if (!needsRedstone) ToolTarget.tell(context, "mold.no_redstone");
        else ToolTarget.tell(context, automaticInputs.isEmpty() ? "mold.redstone_without_side" : "mold.redstone");
    }

    private static Direction clickedSide(UseOnContext context) {
        return WrenchItem.targetSide(Direction.UP,
                context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos())));
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(SHAPE, shape());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(SHAPE_TAG, shape());
        tag.putBoolean(REDSTONE_TAG, needsRedstone);
        int inputs = 0;
        for (Direction side : automaticInputs) inputs |= 1 << side.get3DDataValue();
        tag.putInt(INPUTS_TAG, inputs);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        process().setShape(tag.getInt(SHAPE_TAG));
        needsRedstone = tag.getBoolean(REDSTONE_TAG);
        automaticInputs.clear();
        int inputs = tag.getInt(INPUTS_TAG);
        for (Direction side : CrossingBlock.SIDES) if ((inputs & 1 << side.get3DDataValue()) != 0) automaticInputs.add(side);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt(SHAPE_TAG, shape());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        process().setShape(tag.getInt(SHAPE_TAG));
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        // The carved squares are part of the block's model, which has to be built again.
        requestModelDataUpdate();
        sendToClients();
    }

    /** A mold keeps its shape as an item. Without one it carries nothing, so that uncarved molds stack. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (shape() != MoldShapes.UNCARVED) components.set(GTDataComponents.MOLD_SHAPE, shape());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        process().setShape(components.getOrDefault(GTDataComponents.MOLD_SHAPE, MoldShapes.UNCARVED));
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(SHAPE_TAG);
    }
}
