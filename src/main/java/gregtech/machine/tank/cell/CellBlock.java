package gregtech.machine.tank.cell;

import com.mojang.serialization.MapCodec;
import gregtech.fluid.FluidContainers;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.CoverLimits;
import gregtech.machine.tank.LargeTank;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Locale;

/** A capsule cell that somebody has put down. It can be filled and emptied with whatever is in the hand. */
public final class CellBlock extends BaseEntityBlock implements ToolTarget, CoverLimits {
    private static final VoxelShape SHAPE = box(5, 0, 5, 11, 12, 11);

    private final MachineDefinition definition;
    private final Material material;
    private final CompoundTag parameters;

    public CellBlock(MachineDefinition definition) {
        super(Properties.of()
                .sound(definition.harvestTool().equals("axe") ? SoundType.WOOD : SoundType.METAL)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .noOcclusion()
                .pushReaction(PushReaction.BLOCK));
        this.definition = definition;
        this.parameters = definition.parameters();
        this.material = MaterialCatalog.get().material(parameters.getString("gt.material"));
    }

    public MachineDefinition definition() {
        return definition;
    }

    public Material material() {
        return material;
    }

    /** The colour of the material as RGB. */
    public int color() {
        return parameters.getInt("gt.color");
    }

    public int capacity() {
        return parameters.getInt("gt.tankcap");
    }

    /** The highest temperature in Kelvin that it can bear. */
    public long maximumTemperature() {
        return parameters.getLong("gt.temperature");
    }

    /** @param danger {@code gas}, {@code acid}, {@code plasma} or {@code magic} */
    boolean isProofAgainst(String danger) {
        return parameters.getBoolean("gt." + danger + "proof");
    }

    /** It refuses what it cannot hold, so nothing can go wrong with it. */
    public boolean allows(FluidStack fluid) {
        if (fluid.isEmpty() || fluid.getFluidType().getTemperature(fluid) > maximumTemperature()) return false;
        return (isProofAgainst("gas") || !GTFluids.isGas(fluid)) && isHarmless(fluid, "acid") && isHarmless(fluid, "plasma") && isHarmless(fluid, "magic");
    }

    private boolean isHarmless(FluidStack fluid, String danger) {
        return isProofAgainst(danger) || !GTFluids.is(fluid.getFluid(), danger.toUpperCase(Locale.ROOT));
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Cells are only created from the exported data");
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CellBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CellBlockEntity cell) exchange(cell, player, hand);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Pours in all that the held container has, or else fills it. */
    private static void exchange(CellBlockEntity cell, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        FluidStack offered = FluidContainers.contentsOf(held);
        if (!offered.isEmpty() && cell.canTakeAllOf(offered)) {
            FluidContainers.drain(held, offered.getAmount()).ifPresent(rest -> {
                cell.pourIn(offered);
                FluidContainers.replaceHeld(player, hand, rest);
            });
            return;
        }
        FluidContainers.fill(held, cell.fluid()).ifPresent(filled -> {
            cell.pourOut(filled.amount());
            FluidContainers.replaceHeld(player, hand, filled.container());
        });
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CellBlockEntity cell)) return 0;
        ToolTarget.tell(context, LargeTank.describe(cell.fluid(), cell.fluid().getAmount(), capacity()));
        return LOOKING;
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
