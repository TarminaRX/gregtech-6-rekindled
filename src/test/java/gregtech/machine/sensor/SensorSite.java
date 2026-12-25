package gregtech.machine.sensor;

import gregtech.TestPlayers;
import gregtech.cover.Gauge;
import gregtech.machine.TestSite;
import gregtech.registry.GTSensors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Puts sensors next to things. */
public final class SensorSite {
    public final TestSite site;
    public final List<String> messages = new ArrayList<>();

    private SensorSite(TestSite site) {
        this.site = site;
    }

    public static void on(MinecraftServer server, Consumer<SensorSite> test) {
        TestSite.on(server, site -> test.accept(new SensorSite(site)));
    }

    /** A sensor on a side of a block. */
    SensorBlockEntity sensor(SensorType type, BlockPos measured, Direction side) {
        BlockPos pos = measured.relative(side);
        site.level.setBlockAndUpdate(pos, GTSensors.all().get(type).get().defaultBlockState()
                .setValue(SensorBlock.FACING, side).setValue(SensorBlock.MEASURED_SIDE, side.getOpposite()));
        SensorBlockEntity sensor = (SensorBlockEntity) site.level.getBlockEntity(pos);
        sensor.onLoad();
        return sensor;
    }

    Gauge read(SensorType type, BlockPos measured, Direction side) {
        return type.read(SensorTarget.of(sensor(type, measured, side), 1_000));
    }

    public ServerPlayer player(ItemStack held) {
        return TestPlayers.holding(site.level, held, messages::add);
    }

    public InteractionResult use(ServerPlayer player, BlockPos pos, Direction face) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
        return player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }
}
