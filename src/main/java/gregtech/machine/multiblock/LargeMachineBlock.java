package gregtech.machine.multiblock;

import gregtech.machine.MachineDefinition;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.BasicMachineType;
import gregtech.machine.processing.PacketLimits;
import gregtech.machine.processing.ProcessSettings;
import gregtech.energy.EnergyType;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.function.Function;

/** The main block of a large machine with recipes. It is a basic machine that only works while its structure is complete. */
public class LargeMachineBlock extends BasicMachineBlock {
    private static final int FULL_EFFICIENCY = 10_000;

    /**
     * @param structure            asked at every check, see {@link MultiblockMain#structure}
     * @param changesWithActivity  whether the structure looks different while the machine works
     */
    public record Build(Function<LargeMachineBlockEntity, Structure> structure, boolean changesWithActivity, MachineOutlets outlets) {
        /** One that always looks the same. */
        public static Build of(Structure structure, MachineOutlets outlets) {
            return new Build(machine -> structure, false, outlets);
        }
    }

    private final Build build;

    public LargeMachineBlock(MachineDefinition definition, BasicMachineType type, Build build) {
        super(definition, type);
        this.build = build;
    }

    final Build build() {
        return build;
    }

    @Override
    public String texture() {
        return "multiblock/" + super.texture();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeMachineBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        MainBlocks.onRemove(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        long effort = super.useTool(tool, context);
        if (tool == ToolTypes.MAGNIFYING_GLASS) MainBlocks.tellFormation(context);
        return effort;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return MainBlocks.helpToBuild(held, level, pos, player) ? ItemInteractionResult.SUCCESS
                : super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        MultiblockTooltips.addStructure(definition(), lines);
        ProcessSettings settings = processSettings();
        Component recipes = Component.translatable(type().titleKey());
        lines.add(settings.parallelRuns() > 1
                ? MultiblockTooltips.line("recipes.parallel", ChatFormatting.AQUA, recipes, settings.parallelRuns())
                : MultiblockTooltips.line("recipes", ChatFormatting.AQUA, recipes));
        if (settings.cheapOverclocking()) lines.add(MultiblockTooltips.line("overclocking", ChatFormatting.YELLOW));
        if (settings.efficiency() != FULL_EFFICIENCY) {
            lines.add(MultiblockTooltips.line("efficiency", ChatFormatting.YELLOW, String.format("%.2f", settings.efficiency() / 100F)));
        }
        if (settings.energyType() != EnergyType.TIME) {
            PacketLimits limits = settings.limits();
            lines.add(MultiblockTooltips.line(limits.minimum() <= 1 ? "input.up_to" : "input", ChatFormatting.GREEN,
                    limits.recommended(), settings.energyType().unit(), limits.minimum(), limits.maximum()));
        }
        if (needsIgnition()) lines.add(MultiblockTooltips.line("ignition", ChatFormatting.GOLD));
        MultiblockTooltips.addTools(lines);
        lines.add(MultiblockTooltips.line("facing", ChatFormatting.DARK_GRAY));
    }
}
