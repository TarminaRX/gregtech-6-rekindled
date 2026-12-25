package gregtech.machine.tank;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTFluids;
import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** As in the original, a tap empties a whole tank into an ender garbage bin that a player holds, even gas or acid. */
@ExtendWith(EphemeralTestServerProvider.class)
class TapVoidingTest {
    @Test
    void aGarbageBinInTheHandTakesEverything(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.place(site.center(), "drum/bronze", BarrelBlockEntity.class);
            IFluidHandler tank = site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), null);
            tank.fill(new FluidStack(GTFluids.get("water"), 3000), FluidAction.EXECUTE);
            BlockPos tap = site.center().south();
            Block block = BuiltInRegistries.BLOCK.get(GregTech.id("tap/ceramic"));
            ServerPlayer placer = TestPlayers.holding(site.level, new ItemStack(block));
            site.level.setBlockAndUpdate(tap, block.getStateForPlacement(new BlockPlaceContext(placer, InteractionHand.MAIN_HAND,
                    placer.getMainHandItem(), new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.SOUTH, site.center(), false))));

            ItemStack bin = new ItemStack(GTStorage.GARBAGE_BIN.get());
            ServerPlayer player = TestPlayers.holding(site.level, bin);
            player.gameMode.useItemOn(player, site.level, bin, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(tap), Direction.SOUTH, tap, false));
            assertTrue(tank.getFluidInTank(0).isEmpty());
            assertEquals(1, player.getMainHandItem().getCount(), "The bin stays in the hand");
        });
    }
}
