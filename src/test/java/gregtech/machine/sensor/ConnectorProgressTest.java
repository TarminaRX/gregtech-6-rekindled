package gregtech.machine.sensor;

import gregtech.cover.Gauge;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.pipe.item.ItemPipeBlockEntity;
import gregtech.wire.WireBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Wires, pipes, axles and barrels tell how busy they are. */
@ExtendWith(EphemeralTestServerProvider.class)
class ConnectorProgressTest {
    private static final Direction WEST = Direction.WEST;

    @Test
    void howBusyTheyAre(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            ServerLevelData time = (ServerLevelData) site.site.level.getLevelData();
            time.setGameTime(1_000);
            WireBlockEntity wire = site.site.place(pos, "wire_gt04/tin", WireBlockEntity.class);
            wire.load().carry(32, 3, 1_000);
            time.setGameTime(1_001);
            assertEquals(new Gauge(3, 4), site.read(SensorType.PROGRESSMETER, pos, WEST));
            time.setGameTime(1_002);
            assertEquals(new Gauge(0, 4), site.read(SensorType.PROGRESSMETER, pos, WEST));

            ItemPipeBlockEntity pipe = site.site.place(pos, "item_pipe/brass/medium", ItemPipeBlockEntity.class);
            pipe.count();
            assertEquals(new Gauge(64, 64L * pipe.type().slots()), site.read(SensorType.PROGRESSMETER, pos, WEST));

            AxleBlockEntity axle = site.site.place(pos, "axle/small/bronze", AxleBlockEntity.class);
            assertEquals(axle.progress(), site.read(SensorType.PROGRESSMETER, pos, WEST));
            assertEquals(0, axle.progress().value());

            site.site.place(pos, "barrel/wooden", BarrelBlockEntity.class);
            assertEquals(new Gauge(0, 0), site.read(SensorType.PROGRESSMETER, pos, WEST));
        });
    }
}
