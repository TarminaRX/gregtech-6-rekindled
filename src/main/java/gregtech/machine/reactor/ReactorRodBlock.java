package gregtech.machine.reactor;

import com.mojang.serialization.MapCodec;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.CoverLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A reactor rod that somebody has put down. It does nothing outside of a core. */
public final class ReactorRodBlock extends BaseEntityBlock implements CoverLimits {
    private static final VoxelShape SHAPE = box(6, 0, 6, 10, 16, 10);

    private final MachineDefinition definition;
    private final RodType type;

    public ReactorRodBlock(MachineDefinition definition) {
        super(MachineBlock.propertiesOf(definition).noOcclusion());
        this.definition = definition;
        this.type = RodTypes.get(definition.id());
    }

    public MachineDefinition definition() {
        return definition;
    }

    public RodType type() {
        return type;
    }

    /** The colour of what is in it as RGB. */
    public int color() {
        return definition.parameters().getInt("gt.color");
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Reactor rods are only created from the exported data");
    }

    /** Most rods are all the same. Only those that wear have something to remember. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type.kind().hasState() ? new ReactorRodBlockEntity(pos, state) : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof ReactorRodBlockEntity rod) stack.applyComponents(rod.collectComponents());
        return stack;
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
