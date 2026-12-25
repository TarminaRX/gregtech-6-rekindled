package gregtech.machine.multiblock;

import gregtech.GregTech;
import gregtech.machine.tank.TapBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A real tap on a part that is only for heat. */
@ExtendWith(EphemeralTestServerProvider.class)
class LargeMachineFittingsTest {
    @Test
    void aTapWorksWherePipesDoNot(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos center = site.center();
            site.build(17113, center, Direction.NORTH, LargeMachineBlockEntity.class);
            assertEquals(1000, site.fill(center.south(2).above(), Direction.UP, "water", 1000));
            BlockPos tap = center.south(2).below().east(3);
            site.level().setBlockAndUpdate(tap, BuiltInRegistries.BLOCK.get(GregTech.id("tap/ceramic")).defaultBlockState()
                    .setValue(TapBlock.FACING, Direction.WEST));
            ServerPlayer player = site.player(new ItemStack(Items.BUCKET));
            site.state(tap).useItemOn(player.getMainHandItem(), site.level(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(tap), Direction.EAST, tap, false));
            assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), player.getMainHandItem().toString());
        });
    }

    @Test
    void deathsHaveMessages(MinecraftServer server) {
        for (String kind : new String[] {"crusher", "shredder"}) {
            String key = "death.attack.gregtech." + kind;
            assertTrue(!Component.translatable(key).getString().equals(key), key);
        }
    }
}
