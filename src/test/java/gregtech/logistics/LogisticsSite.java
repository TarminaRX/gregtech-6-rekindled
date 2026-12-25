package gregtech.logistics;

import gregtech.GregTech;
import gregtech.cover.CoverSettings;
import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTCovers;
import gregtech.registry.GTFluids;
import gregtech.registry.GTLogistics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** A finished logistics core with a wire to the east, and room for more. */
final class LogisticsSite {
    static final int VERSATILE = 18200;
    private static final int CORE = 17997;
    private static final int STEEL = 18008;

    final MultiblockSite site;
    LogisticsCoreBlockEntity core;
    private int time;

    private LogisticsSite(MultiblockSite site) {
        this.site = site;
    }

    /** With 27 versatile processors, which can move everything at once. */
    static void on(MinecraftServer server, Consumer<LogisticsSite> test) {
        MultiblockSite.on(server, site -> {
            LogisticsSite logistics = new LogisticsSite(site);
            logistics.core = site.build(CORE, site.center().north(2), Direction.NORTH, LogisticsCoreBlockEntity.class);
            int[] all = new int[27];
            Arrays.fill(all, VERSATILE);
            logistics.processors(all);
            test.accept(logistics);
        });
    }

    /** The rest is filled with steel. */
    void processors(int... numbers) {
        int next = 0;
        for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-1, -1, -1), site.center().offset(1, 1, 1))) {
            site.put(pos.immutable(), next < numbers.length ? numbers[next++] : STEEL);
        }
        core.formation().check();
        assertTrue(core.formation().isFormed());
    }

    /** A place east of the core, where 1 is right next to it. */
    BlockPos east(int steps) {
        return site.center().east(2 + steps);
    }

    /** A wire that connects to some sides, whatever is there. */
    LogisticsWireBlockEntity wire(BlockPos pos, Direction... sides) {
        BlockState state = GTLogistics.WIRE.get().defaultBlockState();
        for (Direction side : sides) state = ConnectorBlock.withConnection(state, side, true);
        site.level().setBlockAndUpdate(pos, state);
        return (LogisticsWireBlockEntity) site.level().getBlockEntity(pos);
    }

    /** A straight wire away from the core. */
    void line(int length) {
        for (int i = 1; i <= length; i++) wire(east(i), Direction.WEST, Direction.EAST);
    }

    BlockEntity place(BlockPos pos, String block) {
        site.level().setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getOptional(GregTech.id(block)).orElseThrow().defaultBlockState());
        return site.level().getBlockEntity(pos);
    }

    Container chest(BlockPos pos, ItemStack... contents) {
        site.level().setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        Container chest = (Container) site.level().getBlockEntity(pos);
        for (int slot = 0; slot < contents.length; slot++) chest.setItem(slot, contents[slot]);
        return chest;
    }

    static Item cover(int number) {
        return GTLogistics.covers().entrySet().stream().filter(cover -> cover.getKey().number() == number).findFirst().orElseThrow().getValue().get();
    }

    CoverSide hang(BlockPos pos, Direction side, int number) {
        return hang(pos, side, new ItemStack(cover(number)));
    }

    CoverSide hang(BlockPos pos, Direction side, int number, Item filter) {
        ItemStack stack = new ItemStack(cover(number));
        stack.set(GTCovers.FILTERED_ITEM, filter);
        return hang(pos, side, stack);
    }

    CoverSide hang(BlockPos pos, Direction side, int number, FluidStack filter) {
        ItemStack stack = new ItemStack(cover(number));
        stack.set(GTCovers.FILTERED_FLUID, filter.getFluid());
        return hang(pos, side, stack);
    }

    private CoverSide hang(BlockPos pos, Direction side, ItemStack stack) {
        BlockEntity host = site.level().getBlockEntity(pos);
        assertTrue(Covers.install(host, side, stack), "No place for " + stack);
        return Covers.at(host, side);
    }

    static void set(CoverSide side, int priority, int stackSize) {
        CoverSettings.setValue(side, priority | stackSize << 2);
    }

    /** One second with plenty of energy, and returns how much of it was used for moving things. */
    long work() {
        core.process().load(1_000_000);
        time += 20;
        ((ServerLevelData) site.level().getLevelData()).setGameTime(time);
        site.site().tick(1, core);
        return 1_000_000 - core.processors().upkeep() - core.process().energy();
    }

    static int count(Container chest, Item item) {
        return chest.countItem(item);
    }

    static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    InteractionResult click(BlockPos pos, Direction face, ItemStack held) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
        ServerPlayer player = site.player(held);
        return player.gameMode.useItemOn(player, site.level(), held, InteractionHand.MAIN_HAND, hit);
    }

    List<ItemEntity> dropped() {
        return site.level().getEntitiesOfClass(ItemEntity.class, new AABB(site.center()).inflate(8));
    }
}
