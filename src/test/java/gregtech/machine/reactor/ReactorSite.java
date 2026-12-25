package gregtech.machine.reactor;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTReactors;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Builds reactors on a {@link TestSite} and lets time pass for them. */
final class ReactorSite {
    static final int URANIUM_235 = 9221;
    static final int NAQUADRIA = 9261;

    final TestSite site;
    final List<String> messages = new ArrayList<>();
    /** Starts at the beginning of a second. */
    long time;

    private ReactorSite(TestSite site) {
        this.site = site;
    }

    static void on(MinecraftServer server, Consumer<ReactorSite> test) {
        TestSite.on(server, site -> test.accept(new ReactorSite(site)));
    }

    static ReactorSite in(TestSite site) {
        return new ReactorSite(site);
    }

    BlockPos center() {
        return site.center();
    }

    static ItemStack rod(int number) {
        return new ItemStack(GTReactors.rod(number).get());
    }

    ReactorCoreBlockEntity core(BlockPos pos, int slots, int... rods) {
        site.level.removeBlock(pos, false);
        site.level.setBlockAndUpdate(pos, (slots == 1 ? GTReactors.SMALL_CORE : GTReactors.LARGE_CORE).get().defaultBlockState());
        ReactorCoreBlockEntity core = (ReactorCoreBlockEntity) site.level.getBlockEntity(pos);
        // The game does this at the start of its next tick, which the test server does not have.
        core.onLoad();
        for (int slot = 0; slot < rods.length; slot++) if (rods[slot] != 0) core.process().setRod(slot, newRod(rods[slot]));
        return core;
    }

    static Rod newRod(int number) {
        return new Rod(RodTypes.get(number), RodState.of(RodTypes.get(number)));
    }

    /** @param front  where hot coolant leaves
     *  @param second where cold coolant leaves */
    void turn(BlockPos pos, Direction front, Direction second) {
        site.level.setBlockAndUpdate(pos, site.level.getBlockState(pos).setValue(ReactorCoreBlock.FACING, front).setValue(ReactorCoreBlock.SECOND_FACING, second));
    }

    void tick(int times, ReactorCoreBlockEntity... cores) {
        for (int i = 0; i < times; i++) {
            site.tick(1, cores);
            ReactorTicker.tick(site.level, time++);
        }
    }

    static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    IFluidHandler tanks(BlockPos pos, Direction side) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
    }

    IItemHandler items(BlockPos pos, Direction side) {
        return site.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
    }

    ServerPlayer player(ItemStack held) {
        return TestPlayers.holding(site.level, held, messages::add);
    }

    static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : tool == GTTools.MAGNIFYING_GLASS.get() ? "Glass" : "Steel", "Steel"));
    }

    /** A click with everything that belongs to it, with a position from 0 to 1 on the block. */
    InteractionResult click(ServerPlayer player, BlockPos pos, Direction face, double x, double y, double z) {
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(x, y, z), face, pos, false);
        return player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /** What a tool tells. */
    List<String> use(ItemStack tool, BlockPos pos, Direction face, double x, double y, double z) {
        messages.clear();
        click(player(tool), pos, face, x, y, z);
        return List.copyOf(messages);
    }
}
