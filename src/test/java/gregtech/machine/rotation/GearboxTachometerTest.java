package gregtech.machine.rotation;

import gregtech.TestPlayers;
import gregtech.energy.EnergyType;
import gregtech.registry.GTSensors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A tachometer on a gearbox tells which sides take and which give, and then what went through, as in the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class GearboxTachometerTest {
    @Test
    void tellsTheSidesAndThePower(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos center = site.center();
            GearboxBlockEntity gearbox = site.gearbox(center, "bronze", Direction.WEST, Direction.UP, Direction.DOWN);
            AxleBlockEntity input = site.row(center.west(), Direction.EAST, 1, "medium/bronze")[0];
            site.machine(center.above(), "engine/rotation/bronze", Direction.EAST, RotationEngineBlockEntity.class);
            site.machine(center.below(), "engine/rotation/bronze", Direction.EAST, RotationEngineBlockEntity.class);
            for (int tick = 0; tick < 5; tick++) {
                input.energyReceiver(Direction.WEST).insert(EnergyType.ROTATION, 32, 2, false);
                site.site().tick(1, input, gearbox);
            }
            // The axle has turned it again, but it has not ticked yet.
            input.energyReceiver(Direction.WEST).insert(EnergyType.ROTATION, 32, 2, false);
            site.site().tick(1, input);

            List<String> messages = new ArrayList<>();
            ServerPlayer player = TestPlayers.holding(site.site().level, new ItemStack(GTSensors.TACHOMETER.get()), messages::add);
            player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(center), Direction.NORTH, center, false)));
            assertEquals(List.of("Emits to Bottom", "Emits to Top", "Accepts from West", gearbox.process().energyLastTick() + " RU/t"), messages);
        });
    }
}
