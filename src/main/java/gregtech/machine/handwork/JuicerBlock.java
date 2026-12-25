package gregtech.machine.handwork;

import gregtech.machine.MachineDefinition;
import gregtech.machine.tank.LargeTank;
import gregtech.recipe.JuicerRecipes;
import gregtech.registry.GTHandwork;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Clicking it with a fruit squeezes one of them. The juice stays inside, and what is left goes back to the player. */
public final class JuicerBlock extends HandworkBlock {
    private static final VoxelShape OUTLINE = box(2, 0, 2, 14, 4, 14);
    private static final VoxelShape HOLLOW = Shapes.or(box(2, 0, 2, 14, 1, 14),
            box(2, 0, 2, 4, 4, 14), box(12, 0, 2, 14, 4, 14), box(2, 0, 2, 14, 4, 4), box(2, 0, 12, 14, 4, 14));
    private static final int SYMBOL_SIZE = 4;

    public JuicerBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public List<Component> description() {
        return List.of(GTHandwork.recipesOf(JuicerRecipes.JUICER), GTHandwork.line("usage.juicer"), GTHandwork.line("click_top"),
                GTHandwork.line("magnifying_glass"));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new JuicerBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape shape(BlockState state) {
        return OUTLINE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HOLLOW;
    }

    @Override
    protected void click(Level level, BlockPos pos, Hand hand, BlockHitResult hit) {
        if (!hitsSymbol(pos, hit, SYMBOL_SIZE, SYMBOL_SIZE) && hand.isAlive() && !hand.held().isEmpty()
                && level.getBlockEntity(pos) instanceof JuicerBlockEntity juicer) juicer.use(hand);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof JuicerBlockEntity juicer)) return 0;
        juicer.tanks().outputs().forEach(fluid -> ToolTarget.tell(context, LargeTank.describe(fluid, fluid.getAmount(), juicer.tanks().capacity())));
        return LOOKING;
    }
}
