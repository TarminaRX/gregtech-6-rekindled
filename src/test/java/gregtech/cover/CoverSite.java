package gregtech.cover;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Hangs covers on blocks of a {@link TestSite}, by hand and as a player, and ticks them. */
record CoverSite(TestSite site, List<String> messages) {
    static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    static void on(MinecraftServer server, Consumer<CoverSite> test) {
        TestSite.on(server, site -> test.accept(new CoverSite(site, new ArrayList<>())));
    }

    BlockPos center() {
        return site.center();
    }

    BlockEntity place(BlockPos pos, String block) {
        return site.place(pos, block, BlockEntity.class);
    }

    static ItemStack item(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(GregTech.id(path)).orElseThrow());
    }

    static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : "Steel", "Steel"));
    }

    /** A click of a survival player with everything that belongs to it. */
    InteractionResult click(BlockPos pos, Direction face, Vec3 where, ServerPlayer player) {
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(where), face, pos, false);
        return player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /** The same with a new player, and returns what is left in the hand. */
    ItemStack click(BlockPos pos, Direction face, ItemStack held) {
        ServerPlayer player = player(held);
        click(pos, face, MIDDLE, player);
        return player.getMainHandItem();
    }

    ServerPlayer player(ItemStack held) {
        return TestPlayers.holding(site.level, held, messages::add);
    }

    /** Ticks only the covers, from a time on. */
    void tick(long from, int times) {
        for (long time = from; time < from + times; time++) CoverTicker.tick(site.level, time);
    }

    IFluidHandler tank(BlockPos pos, Direction side) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
    }

    static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    /** What is in the first tank. */
    FluidStack content(BlockPos pos) {
        return tank(pos, null).getFluidInTank(0);
    }
}
