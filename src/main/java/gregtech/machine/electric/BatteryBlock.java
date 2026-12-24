package gregtech.machine.electric;

import com.mojang.serialization.MapCodec;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** A battery that somebody has put down. As in the original it is only a decoration, and no wire can be attached to it. */
public final class BatteryBlock extends BaseEntityBlock implements ToolTarget {
    /** How full it looks. All kinds share this, although most have fewer steps. */
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 9);

    private final BatteryType type;
    private final VoxelShape shape;

    public BatteryBlock(BatteryType type) {
        super(Properties.of().mapColor(MapColor.METAL).sound(SoundType.STONE).noOcclusion()
                .strength(type.hardness(), type.resistance())
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false));
        this.type = type;
        int margin = type.look().margin();
        shape = box(margin, 0, margin, 16 - margin, type.look().height(), 16 - margin);
        registerDefaultState(stateDefinition.any().setValue(CHARGE, 0));
    }

    public BatteryType type() {
        return type;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Batteries are only created from the exported data");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(CHARGE, ((BatteryItem) asItem()).charge(context.getItemInHand()));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BatteryBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Clients only know roughly how full it is, so that is what they pick. */
    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return ((BatteryItem) asItem()).withEnergy(Math.ceilDiv(type.cell().capacity() * state.getValue(CHARGE), type.look().steps()));
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BatteryBlockEntity battery)) return 0;
        ToolTarget.tell(context, "battery.stored", ElectricTooltips.number(battery.stored()),
                ElectricTooltips.number(type.cell().capacity()), type.energyType().unit());
        return LOOKING;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        ElectricTooltips.addBattery(type, ((BatteryItem) asItem()).stored(stack), lines);
    }
}
