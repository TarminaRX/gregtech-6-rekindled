package gregtech.machine.multiblock;

import gregtech.GregTech;
import gregtech.energy.EnergyReceiver;
import gregtech.fluid.FluidDefinition;
import gregtech.machine.RelativeSide;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.basic.Outlet;
import gregtech.machine.extender.Neighbour;
import gregtech.machine.multiblock.structure.Front;
import gregtech.machine.multiblock.structure.Outputs;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMultiblocks;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/** Runs a large machine with recipes. Whatever its parts let through goes to the same side of the main block. */
public final class LargeMachineBlockEntity extends BasicMachineBlockEntity implements MultiblockMain {
    /** Electrolyzer, sluice, crusher, shredder and fusion reactor look different while they work. */
    private static final Set<Integer> CHANGING = Set.of(17103, 17107, 17108, 17109, 17198);
    /** The wheels of crushers and shredders turn as soon as there is energy. */
    private static final Set<Integer> TURNING = Set.of(17108, 17109);

    private static final int CENTRIFUGE = 17100;
    private static final int DISTILLATION_TOWER = 17101;
    private static final int MIXER = 17102;
    private static final int ELECTROLYZER = 17103;
    private static final int SLUICE = 17107;
    /** While it works, each upper part of an electrolyzer gets one of the designs from 2 to 7. */
    private static final int WORKING_DESIGN = 2;
    private static final int WORKING_DESIGNS = 6;
    private static final int CRUSHER = 17108;
    private static final int SHREDDER = 17109;
    private static final int IMPLOSION_COMPRESSOR = 17110;
    private static final int CRYO_DISTILLATION_TOWER = 17111;
    private static final int SQUEEZER = 17114;
    private static final ResourceKey<DamageType> CRUSHED = damageType("crusher");
    private static final ResourceKey<DamageType> SHREDDED = damageType("shredder");
    private static final float WHEEL_DAMAGE = 5;
    /** The wheels fill 3x3 blocks around this place, and their upper layer is the top of the machine. */
    private static final int WHEELS_BACK = 2;
    private static final int WHEELS_UP = 2;
    /** This far below somebody's feet is the block that they stand on. */
    private static final double FEET = 0.2;

    private final int number;
    private final Formation formation = new Formation(this);

    public LargeMachineBlockEntity(BlockPos pos, BlockState state) {
        super(GTMultiblocks.LARGE_MACHINE_ENTITY.get(), pos, state);
        number = ((LargeMachineBlock) state.getBlock()).definition().id();
    }

    @Override
    public Formation formation() {
        return formation;
    }

    @Override
    public int number() {
        return number;
    }

    @Override
    public boolean looksWorking() {
        return TURNING.contains(number) ? activity() != MachineActivity.INACTIVE : activity() == MachineActivity.ACTIVE;
    }

    @Override
    protected void tick() {
        formation.tick();
        super.tick();
        if (TURNING.contains(number) && looksWorking()) grind();
    }

    /** Hurts everybody on the wheels. The original does so each tick, also to those who stand still, which stepping on blocks misses. */
    private void grind() {
        BlockPos middle = formation.at(0, WHEELS_UP, WHEELS_BACK);
        AABB top = new AABB(middle).inflate(1, 0, 1).move(0, FEET, 0);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, top.expandTowards(0, 1, 0))) {
            if (!entity.onGround() || Mth.floor(entity.getY() - FEET) != middle.getY()) continue;
            if (entity.getX() < top.minX || entity.getX() > top.maxX || entity.getZ() < top.minZ || entity.getZ() > top.maxZ) continue;
            entity.hurt(level.damageSources().source(number == CRUSHER ? CRUSHED : SHREDDED), WHEEL_DAMAGE);
        }
    }

    private static ResourceKey<DamageType> damageType(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id(name));
    }

    /** The machine is asked at every check, so the lights of an electrolyzer change each time. */
    @Override
    public Structure structure(Front front) {
        Structure structure = MultiblockMain.super.structure(front);
        if (number != ELECTROLYZER || !looksWorking()) return structure;
        return new Structure(structure.cells().stream().map(this::light).toList());
    }

    private Structure.Cell light(Structure.Cell cell) {
        if (!(cell.content() instanceof Structure.Part part) || part.design() != WORKING_DESIGN) return cell;
        int design = WORKING_DESIGN + level.random.nextInt(WORKING_DESIGNS);
        return new Structure.Cell(cell.right(), cell.up(), cell.back(), new Structure.Part(part.numbers(), design, part.role()));
    }

    @Override
    protected void onJobStarted() {
        if (number == IMPLOSION_COMPRESSOR) playSound(SoundEvents.GENERIC_EXPLODE.value());
    }

    @Override
    protected boolean isReady() {
        return formation.isFormed();
    }

    @Override
    protected boolean checkReady() {
        return formation.check();
    }

    @Override
    protected void onActivityChanged() {
        if (CHANGING.contains(number)) formation.check();
    }

    /** Only the usual places, as in the original. The machines that are not in here leave their sources alone. */
    @Override
    protected Stream<Neighbour> sources() {
        return switch (number) {
            case CENTRIFUGE, MIXER -> Stream.of(source(0, -1, 1, Direction.UP), source(0, 2, 1, Direction.DOWN));
            case ELECTROLYZER -> Stream.of(source(0, -1, 1, Direction.UP));
            case DISTILLATION_TOWER, CRYO_DISTILLATION_TOWER -> IntStream.range(0, 9).mapToObj(place -> source(place % 3 - 1, -2, place / 3, Direction.UP));
            case SLUICE -> sourcesBeside(2, 5);
            case CRUSHER, SHREDDER, SQUEEZER -> sourcesBeside(3, 2);
            default -> Stream.empty();
        };
    }

    /** One on the left and one on the right, both on the level of the wheels. */
    private Stream<Neighbour> sourcesBeside(int distance, int back) {
        return Stream.of(-distance, distance).map(right -> {
            BlockPos pos = formation.at(right, 1, back);
            BlockPos inside = formation.at(right - Integer.signum(right), 1, back);
            return Neighbour.enter(level, pos, Direction.getNearest(Vec3.atLowerCornerOf(inside.subtract(pos))));
        });
    }

    /** @param side the side of the source that touches the machine */
    private Neighbour source(int right, int up, int back, Direction side) {
        return Neighbour.enter(level, formation.at(right, up, back), side);
    }

    // The original never lets large machines fetch anything.
    @Override
    protected @Nullable Outlet inlet(RelativeSide side) {
        return null;
    }

    @Override
    protected @Nullable Outlet itemOutlet(RelativeSide side) {
        List<Outputs.Place> places = Outputs.items(number);
        return places.isEmpty() ? null : outlet(places.getFirst());
    }

    /** The first place with a tank for this fluid. If there is only one place, nobody has to ask. */
    @Override
    protected @Nullable Outlet fluidOutlet(RelativeSide side, FluidStack fluid) {
        String name = GTFluids.definitionOf(fluid.getFluid()).map(FluidDefinition::name).orElse("");
        List<Outputs.Place> places = Outputs.fluids(number, formation.front(), name);
        if (places.size() == 1) return outlet(places.getFirst());
        for (Outputs.Place place : places) if (takes(tankAt(outlet(place)), fluid)) return outlet(place);
        return null;
    }

    private Outlet outlet(Outputs.Place place) {
        return Outlet.into(formation.at(place.right(), place.up(), place.back()), switch (place.side()) {
            case FRONT -> facing();
            case BACK -> facing().getOpposite();
            case TOP -> Direction.UP;
        });
    }

    private static boolean takes(@Nullable IFluidHandler tanks, FluidStack fluid) {
        for (int tank = 0; tanks != null && tank < tanks.getTanks(); tank++) if (tanks.isFluidValid(tank, fluid)) return true;
        return false;
    }

    // Parts

    @Override
    public @Nullable IItemHandler partItems(BlockPos part, @Nullable Direction side) {
        return automationAccess(side);
    }

    @Override
    public @Nullable IFluidHandler partFluids(BlockPos part, @Nullable Direction side) {
        return fluidAccess(side);
    }

    @Override
    public @Nullable EnergyReceiver partEnergy(BlockPos part, @Nullable Direction side) {
        return energyReceiver(side);
    }

    // The block entity itself

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        boolean turned = Formation.isTurned(getBlockState(), state);
        super.setBlockState(state);
        if (turned) formation.onTurned();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        formation.disconnect();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        formation.save(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        formation.load(tag);
    }
}
