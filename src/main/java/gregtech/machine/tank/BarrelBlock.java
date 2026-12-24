package gregtech.machine.tank;

import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTanks;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * A drum, wooden barrel or canister. It has no screen and buckets do nothing: a funnel and a tap on its sides fill and
 * empty it, or anything that uses the fluid capability.
 */
public final class BarrelBlock extends Block implements EntityBlock, ToolTarget {
    /** What the barrel is built like. */
    public enum Kind {
        DRUM("MultiTileEntityBarrelMetal", "drum"),
        WOODEN("MultiTileEntityBarrelWood", "barrel"),
        CANISTER("MultiTileEntityBarrelPlastic", "plastic_canister");

        private final String originalClass;
        private final String texture;

        Kind(String originalClass, String texture) {
            this.originalClass = originalClass;
            this.texture = texture;
        }

        public String originalClass() {
            return originalClass;
        }

        /** Folder with its pictures. */
        public String texture() {
            return texture;
        }

        /** Whether an axe takes it down instead of a pickaxe. */
        public boolean isMinedWithAxe() {
            return this != DRUM;
        }
    }

    /** What a fluid does to the barrel it is in. */
    enum Reaction {
        NONE,
        /** It is so hot that the barrel melts or burns. */
        MELTDOWN,
        /** The barrel is gone and the fluid with it. */
        DISSOLVE,
        /** Only the fluid is gone. */
        ESCAPE
    }

    /** Barrels stand a little more heat than it takes to melt their material, like crucibles. */
    private static final double HEAT_RESISTANCE = 1.25;

    private final Kind kind;
    private final MachineDefinition definition;
    private final Material material;
    private final int color;
    private final int flammability;
    private final long capacity;
    private final long meltingPoint;
    private final FluidLimits limits;

    public BarrelBlock(Kind kind, MachineDefinition definition) {
        super(Properties.of()
                .mapColor(kind == Kind.WOODEN ? MapColor.WOOD : MapColor.METAL)
                .sound(kind.isMinedWithAxe() ? SoundType.WOOD : SoundType.METAL)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance"))
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                // Pistons cannot move anything with a block entity.
                .pushReaction(PushReaction.BLOCK));
        CompoundTag parameters = definition.parameters();
        this.kind = kind;
        this.definition = definition;
        this.material = MaterialCatalog.get().material(parameters.getString("gt.material"));
        this.color = parameters.getInt("gt.color");
        this.flammability = parameters.getInt("gt.flammability");
        this.capacity = parameters.getLong("gt.tankcap");
        this.meltingPoint = parameters.contains("gt.capacity.hu") ? parameters.getLong("gt.capacity.hu")
                : (long) (material.meltingPoint() * HEAT_RESISTANCE);
        this.limits = FluidLimits.read(parameters);
    }

    public Kind kind() {
        return kind;
    }

    public MachineDefinition definition() {
        return definition;
    }

    public Material material() {
        return material;
    }

    /** The colour of the material as RGB. */
    public int color() {
        return color;
    }

    public long capacity() {
        return capacity;
    }

    /** The first temperature in Kelvin that is too much. */
    public long meltingPoint() {
        return meltingPoint;
    }

    FluidLimits limits() {
        return limits;
    }

    /** Wood only holds fluids that need no care at all. */
    boolean holdsOnlySimpleFluids() {
        return kind == Kind.WOODEN;
    }

    /** Whether a barrel in the inventory lets a fluid in. One in the world takes everything, and then reacts to it. */
    boolean allows(FluidStack fluid) {
        return isOrdinary(fluid) && limits.allows(fluid);
    }

    private boolean isOrdinary(FluidStack fluid) {
        return !GTFluids.is(fluid.getFluid(), "POWER_CONDUCTING") && FluidLimits.temperatureOf(fluid) < meltingPoint
                && (!holdsOnlySimpleFluids() || GTFluids.is(fluid.getFluid(), "SIMPLE"));
    }

    Reaction reactionTo(FluidStack fluid) {
        if (FluidLimits.temperatureOf(fluid) >= meltingPoint) return Reaction.MELTDOWN;
        if (!limits.allowsMagic(fluid) || !limits.allowsAcid(fluid)) return Reaction.DISSOLVE;
        return allows(fluid) ? Reaction.NONE : Reaction.ESCAPE;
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BarrelBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != GTTanks.BARREL_ENTITY.get()) return null;
        return (tickLevel, pos, tickState, barrel) -> ((BarrelBlockEntity) barrel).tick(tickLevel, pos);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BarrelBlockEntity barrel
                ? barrel.useTool(tool, context) : 0;
    }
}
