package gregtech.machine.multiblock;

import gregtech.TestPlayers;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.GTCapabilities;
import gregtech.machine.MachineBlock;
import gregtech.machine.TestSite;
import gregtech.machine.multiblock.structure.Front;
import gregtech.machine.multiblock.structure.Structures;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMultiblocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Room for large machines on a {@link TestSite}: 15 blocks wide and deep. Builds them from their {@link Structure}. */
public record MultiblockSite(TestSite site, List<String> messages) {
    private static final int RADIUS = 7;
    private static final int HEIGHT = 12;

    public static void on(MinecraftServer server, Consumer<MultiblockSite> test) {
        TestSite.on(server, site -> {
            MultiblockSite large = new MultiblockSite(site, new ArrayList<>());
            large.clear();
            try {
                test.accept(large);
            } finally {
                large.clear();
            }
        });
    }

    public ServerLevel level() {
        return site.level;
    }

    public BlockPos center() {
        return site.center();
    }

    public void clear() {
        BlockPos.betweenClosed(center().offset(-RADIUS, -RADIUS, -RADIUS), center().offset(RADIUS, HEIGHT, RADIUS))
                .forEach(pos -> level().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
    }

    /** Places only the main block, by its number in the original. */
    public <T extends BlockEntity & MultiblockMain> T main(int number, BlockPos pos, Direction front, Class<T> type) {
        MachineBlock block = GTMultiblocks.mains().get(number).get();
        level().setBlockAndUpdate(pos, block.defaultBlockState().setValue(block.facingProperty(), front));
        return type.cast(level().getBlockEntity(pos));
    }

    /** Places everything, and lets the machine look at it. */
    public <T extends BlockEntity & MultiblockMain> T build(int number, BlockPos pos, Direction front, Class<T> type) {
        T main = main(number, pos, front, type);
        forEachPart(number, pos, front, (place, part) -> put(place, anyOf(part)));
        main.formation().check();
        return main;
    }

    public void put(BlockPos pos, int part) {
        level().setBlockAndUpdate(pos, GTMultiblocks.part(part).defaultBlockState());
    }

    /** One of the parts that may be in a place, and always the same. */
    public static int anyOf(Structure.Part part) {
        return part.numbers().stream().min(Integer::compare).orElseThrow();
    }

    public static void forEachPart(int number, BlockPos main, Direction direction, BiConsumer<BlockPos, Structure.Part> action) {
        Front front = Front.values()[direction.ordinal()];
        for (Structure.Cell cell : Structures.of(number, front, false).cells()) {
            if (cell.content() instanceof Structure.Part part) {
                action.accept(main.offset(front.x(cell.right(), cell.back()), cell.up(), front.z(cell.right(), cell.back())), part);
            }
        }
    }

    public MultiblockPartBlockEntity part(BlockPos pos) {
        return (MultiblockPartBlockEntity) level().getBlockEntity(pos);
    }

    public BlockState state(BlockPos pos) {
        return level().getBlockState(pos);
    }

    public IItemHandler items(BlockPos pos, Direction side) {
        return level().getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
    }

    public IFluidHandler fluids(BlockPos pos, Direction side) {
        return level().getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
    }

    public EnergyReceiver energy(BlockPos pos, Direction side) {
        return level().getCapability(GTCapabilities.ENERGY_RECEIVER, pos, side);
    }

    public int fill(BlockPos pos, Direction side, String fluid, int amount) {
        IFluidHandler tanks = fluids(pos, side);
        return tanks == null ? 0 : tanks.fill(fluid(fluid, amount), FluidAction.EXECUTE);
    }

    public static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    public ServerPlayer player(ItemStack held) {
        return TestPlayers.holding(level(), held, messages::add);
    }

    /** Saves a block entity and reads it again, as if its chunk had been away. */
    public BlockEntity reload(BlockPos pos) {
        BlockEntity old = level().getBlockEntity(pos);
        BlockEntity loaded = BlockEntity.loadStatic(pos, level().getBlockState(pos), old.saveWithFullMetadata(level().registryAccess()), level().registryAccess());
        level().removeBlockEntity(pos);
        level().setBlockEntity(loaded);
        return loaded;
    }
}
