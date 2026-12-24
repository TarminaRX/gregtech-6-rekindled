package gregtech.machine.basic;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.processing.ProcessSettings;
import gregtech.registry.GTMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** One tier of a single-block machine that uses energy to turn items into other items. */
public final class BasicMachineBlock extends MachineBlock {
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

    public BasicMachineType type() {
        return type;
    }

    public ProcessSettings processSettings() {
        return processSettings;
    }

    public SideSettings sides() {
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
        return level.isClientSide ? null : createTickerHelper(type, GTMachines.BASIC_MACHINE_ENTITY.get(),
                (tickLevel, pos, tickState, machine) -> machine.tick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BasicMachineBlockEntity machine) {
            player.openMenu(machine, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
