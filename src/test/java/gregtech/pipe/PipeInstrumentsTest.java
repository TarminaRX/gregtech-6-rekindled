package gregtech.pipe;

import gregtech.TestPlayers;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static gregtech.pipe.PipeSite.fill;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** A thermometer and a magnifying glass on a fluid pipe, which also lists what the whole network holds. */
@ExtendWith(EphemeralTestServerProvider.class)
class PipeInstrumentsTest {
    private record Click(List<String> messages, long wear) {}

    private static Click click(FluidPipeBlockEntity pipe, ItemStack tool) {
        List<String> messages = new ArrayList<>();
        ServerPlayer player = TestPlayers.holding((ServerLevel) pipe.getLevel(), tool, messages::add);
        BlockPos pos = pipe.getBlockPos();
        player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        return new Click(messages, ToolWear.current(player.getMainHandItem()));
    }

    /** Generated names are not known on a server. */
    private static String steam() {
        return new FluidStack(GTFluids.get("steam"), 1).getHoverName().getString();
    }

    private static ItemStack glass() {
        return GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Glass", "Wood"));
    }

    @Test
    void magnifyingGlassListsTheNetwork(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(3, "medium/bronze");
            assertEquals(List.of("=== This Fluid Pipe Network is empty ==="), click(row[1], glass()).messages());

            fill(row[0], "steam", 500);
            fill(row[2], "steam", 250);
            Click middle = click(row[1], glass());
            assertEquals(List.of("This particular Pipe Segment is currently empty", "=== This Fluid Pipe Network contains: ===",
                    "750 L of " + steam() + " (Gaseous)"), middle.messages());
            // One for its single tank.
            assertEquals(1, middle.wear());
            assertEquals(List.of("500 L of " + steam() + " (Gaseous)", "=== This Fluid Pipe Network contains: ===", "750 L of " + steam() + " (Gaseous)"),
                    click(row[0], glass()).messages());

            // A pipe that is not connected is no part of it.
            FluidPipeBlockEntity apart = site.place(site.center().above(), "medium/bronze");
            assertEquals(List.of("=== This Fluid Pipe Network is empty ==="), click(apart, glass()).messages());
        });
    }

    @Test
    void thermometerReadsThePipe(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity pipe = site.row(1, "medium/bronze")[0];
            ItemStack thermometer = new ItemStack(GTTools.THERMOMETER.get());
            assertEquals(List.of("Temperature: " + pipe.temperature() + "K"), click(pipe, thermometer).messages());
        });
    }
}
