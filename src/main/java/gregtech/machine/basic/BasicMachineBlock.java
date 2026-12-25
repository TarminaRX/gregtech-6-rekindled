package gregtech.machine.basic;

import gregtech.machine.Lighters;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.processing.ProcessSettings;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/** One tier of a single-block machine that uses energy to turn items into other items. */
public class BasicMachineBlock extends MachineBlock implements ToolTarget {
    public static final EnumProperty<MachineActivity> ACTIVITY = EnumProperty.create("activity", MachineActivity.class);

    private final BasicMachineType type;
    private final ProcessSettings processSettings;
    private final SideSettings sides;

    public BasicMachineBlock(MachineDefinition definition, BasicMachineType type) {
        super(definition);
        this.type = type;
        this.processSettings = MachineParameters.processSettings(definition.parameters());
        this.sides = SideSettings.read(definition.parameters());
        registerDefaultState(defaultBlockState().setValue(ACTIVITY, MachineActivity.INACTIVE));
    }

    public final BasicMachineType type() {
        return type;
    }

    /** Folder of its textures below {@code textures/block/machine}. */
    public String texture() {
        return definition().parameters().getString("gt.texture");
    }

    /** Some machines have a screen of their own, although they share their recipes with others. */
    public ResourceLocation screenTexture() {
        String own = definition().parameters().getString("gt.gui");
        return own.isEmpty() ? type.screenTexture() : BasicMachineType.screenTexture(own);
    }

    public final ProcessSettings processSettings() {
        return processSettings;
    }

    /** Whether somebody has to light it before it starts. */
    public final boolean needsIgnition() {
        return definition().parameters().getBoolean("gt.needignite");
    }

    /** Whether it also uses what it has made before, such as water from a drum for buckets. */
    boolean reusesOutputs() {
        return definition().parameters().getBoolean("gt.useouttank");
    }

    public final SideSettings sides() {
        return sides;
    }

    @Override
    public boolean canTurn(BlockState state) {
        return state.getValue(ACTIVITY) != MachineActivity.ACTIVE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVITY);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BasicMachineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (tickLevel, pos, tickState, machine) -> ((BasicMachineBlockEntity) machine).tick();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BasicMachineBlockEntity machine) machine.onNeighbourChanged();
    }

    /** What it switched off goes on without it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BasicMachineBlockEntity machine) {
            machine.switchOn(true);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Nothing can switch these modes yet, so they are what every machine starts out with. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        ToolTarget.tell(context, "machine.output_any");
        ToolTarget.tell(context, "machine.input_any");
        if (sides.autoInput() != null) ToolTarget.tell(context, "machine.auto_item_input");
        if (sides.autoOutput() != null) ToolTarget.tell(context, "machine.auto_item_output");
        if (sides.fluids().autoInput() != null) ToolTarget.tell(context, "machine.auto_fluid_input");
        if (sides.fluids().autoOutput() != null) ToolTarget.tell(context, "machine.auto_fluid_output");
        return LOOKING;
    }

    /** Lighters work through this. The flame is inside, so nothing about the block changes. */
    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        if (!needsIgnition() || ability != ItemAbilities.FIRESTARTER_LIGHT || !Lighters.isLighter(context.getItemInHand())) {
            return super.getToolModifiedState(state, context, ability, simulate);
        }
        if (!simulate && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BasicMachineBlockEntity machine) machine.ignite();
        return state;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!needsIgnition() || !Lighters.isLighter(held)) return super.useItemOn(held, state, level, pos, player, hand, hit);
        return Lighters.failsToSpark(held, level, player, hand)
                ? ItemInteractionResult.SUCCESS : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BasicMachineBlockEntity machine) {
            player.openMenu(machine, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
