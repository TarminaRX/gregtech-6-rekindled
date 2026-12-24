package gregtech.machine.rotation;

import com.mojang.serialization.MapCodec;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTRotation;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A box that players put gears into, one on each side. It leads rotation around corners and splits it up.
 * {@link GearboxProcess} knows how the gears work together.
 */
public final class GearboxBlock extends BaseEntityBlock implements ToolTarget, RotationPort {
    private final MachineDefinition definition;
    private final Material material;
    private final long maximumSpeed;
    private final int color;
    private final int flammability;

    public GearboxBlock(MachineDefinition definition) {
        super(MachineBlock.propertiesOf(definition));
        var parameters = definition.parameters();
        this.definition = definition;
        this.material = MaterialCatalog.get().material(parameters.getString("gt.material"));
        this.maximumSpeed = parameters.getLong("gt.input");
        this.color = parameters.getInt("gt.color");
        this.flammability = parameters.getInt("gt.flammability");
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** Its gears have to be of this material. */
    public Material material() {
        return material;
    }

    public long maximumSpeed() {
        return maximumSpeed;
    }

    /** The colour of the material as RGB. */
    public int color() {
        return color;
    }

    /** As in the original, axles can be attached everywhere, also where no gear is. */
    @Override
    public boolean hasShaft(BlockState state, Direction side) {
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GearboxBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, GTRotation.GEARBOX_ENTITY.get(), level.isClientSide
                ? (tickLevel, pos, tickState, gearbox) -> {
                    if (gearbox.look().isMoving()) RotatingBlockEntity.rattle(tickLevel, pos, RotatingBlockEntity.PART_VOLUME);
                }
                : (tickLevel, pos, tickState, gearbox) -> gearbox.tick());
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        if (!(context.getLevel().getBlockEntity(pos) instanceof GearboxBlockEntity gearbox)) return 0;
        Direction side = WrenchItem.targetSide(context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
        if (tool == ToolTypes.WRENCH) return gearbox.changeGear(side, context) ? Hammerable.NORMAL_EFFORT : 0;
        if (tool == ToolTypes.MONKEY_WRENCH) {
            gearbox.changeAxle(side);
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool == ToolTypes.SOFT_HAMMER) {
            gearbox.toggle();
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        GearboxProcess process = gearbox.process();
        ToolTarget.tell(context, !process.fits() ? "gearbox.wrong" : process.isJammed() ? "gearbox.jammed" : "gearbox.fits");
        return LOOKING;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        RotationTooltips.addGearbox(maximumSpeed, stack.getOrDefault(GTDataComponents.GEARS, GearSet.EMPTY), lines);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Gearboxes are only created from the exported data");
    }
}
