package gregtech.client;

import gregtech.GregTech;
import gregtech.item.gadget.CompassItem;
import gregtech.item.gadget.CompassNeedle;
import gregtech.registry.GTGadgets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.Random;

/** Turns the needles of compasses. Their models have a picture for each number, see {@code GadgetAssets}. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class CompassNeedles {
    private CompassNeedles() {}

    @SubscribeEvent
    static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (CompassItem.Target target : CompassItem.Target.values()) {
                ItemProperties.register(GTGadgets.compass(target), GTGadgets.NEEDLE,
                        (compass, level, holder, seed) -> (float) pictureFor(target) / CompassNeedle.PICTURES);
            }
        });
    }

    /** As in the original, all compasses that somebody sees point from where they are themselves. */
    private static int pictureFor(CompassItem.Target target) {
        LocalPlayer player = Minecraft.getInstance().player;
        ClientLevel level = Minecraft.getInstance().level;
        if (player == null || level == null) return 0;
        float yaw = player.getYRot();
        return switch (target) {
            case NORTH -> CompassNeedle.north(yaw);
            case FACE -> CompassNeedle.facing(yaw);
            case CENTER -> CompassNeedle.to(-player.getX(), -player.getZ(), yaw);
            case SPAWN -> to(player, level.getSharedSpawnPos(), level.getGameTime());
            case DEATH -> to(player, player.getLastDeathLocation().filter(place -> place.dimension() == level.dimension())
                    .map(GlobalPos::pos).orElse(null), level.getGameTime());
        };
    }

    private static int to(LocalPlayer player, BlockPos target, long time) {
        if (target == null) return CompassNeedle.spinning(time);
        Vec3 way = Vec3.atCenterOf(target).subtract(player.position());
        long x = target.getX() - player.getBlockX();
        long z = target.getZ() - player.getBlockZ();
        return CompassNeedle.nervous(way.x, way.z, x * x + z * z, player.getYRot(), time, step -> new Random(step).nextInt(3));
    }
}
