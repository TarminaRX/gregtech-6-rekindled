package gregtech.block.plant;

import gregtech.machine.MachineDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.TriState;

import java.util.List;
import java.util.function.BiConsumer;

/** Any plant grows on top of it. */
public final class PlantPotBlock extends Block {
    /** The original gives such blocks a whole cube, although they look smaller. */
    private static final VoxelShape SHAPE = Shapes.block();
    private static final int LIGHT_BLOCKED = 3;

    private final int color;

    public PlantPotBlock(MachineDefinition definition) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.BLOCK)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance")));
        color = definition.parameters().getInt("gt.color");
    }

    public int color() {
        return color;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return LIGHT_BLOCKED;
    }

    @Override
    public TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction side, BlockState plant) {
        return side == Direction.UP ? TriState.TRUE : TriState.DEFAULT;
    }

    /** Trees turn their ground into dirt, but not this. */
    @Override
    public boolean onTreeGrow(BlockState state, LevelReader level, BiConsumer<BlockPos, BlockState> placer, RandomSource random, BlockPos pos, TreeConfiguration tree) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.plant_pot").withStyle(ChatFormatting.AQUA));
    }
}
