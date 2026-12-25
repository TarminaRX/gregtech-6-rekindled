package gregtech.machine.multiblock.power;

import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.process.LargeGasTurbineProcess;
import gregtech.machine.multiblock.process.LargeSteamTurbineProcess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/** The main block of a large turbine. Once it is complete, a rotor as wide as the whole machine appears on its front. */
public abstract class LargeTurbineBlock extends LargeConverterBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    private static final int FULL_EFFICIENCY = 10_000;
    private static final int STEAM_PER_ROTATION = 2;

    private LargeTurbineBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FORMED);
    }

    public static final class Steam extends LargeTurbineBlock {
        public Steam(MachineDefinition definition) {
            super(definition);
        }

        LargeSteamTurbineProcess createProcess() {
            return new LargeSteamTurbineProcess(input(), output());
        }

        @Override
        public LargeSteamTurbineBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new LargeSteamTurbineBlockEntity(pos, state);
        }

        @Override
        protected void addDetails(ItemStack stack, List<Component> lines) {
            LargeSteamTurbineProcess process = createProcess();
            PowerTooltips.addInput(process.input(), "Steam", lines);
            PowerTooltips.addOutput(process.output(), "RU", lines);
            PowerTooltips.addExhaust(lines);
            PowerTooltips.addEfficiency(FULL_EFFICIENCY * STEAM_PER_ROTATION * output() / input(), lines);
            PowerTooltips.addFacing(lines);
        }
    }

    public static final class Gas extends LargeTurbineBlock {
        public Gas(MachineDefinition definition) {
            super(definition);
        }

        LargeGasTurbineProcess<Fluid> createProcess() {
            return new LargeGasTurbineProcess<>(input(), output(), FluidFuels.GAS);
        }

        @Override
        public LargeGasTurbineBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new LargeGasTurbineBlockEntity(pos, state);
        }

        @Override
        protected void addDetails(ItemStack stack, List<Component> lines) {
            PowerTooltips.addOutput(createProcess().output(), "RU", lines);
            PowerTooltips.addEfficiency(FULL_EFFICIENCY * output() / input(), lines);
            PowerTooltips.addFacing(lines);
        }
    }
}
