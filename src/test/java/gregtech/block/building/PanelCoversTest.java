package gregtech.block.building;

import gregtech.TestPlayers;
import gregtech.cover.Cover;
import gregtech.cover.Covers;
import gregtech.machine.TestSite;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTCovers;
import gregtech.registry.GTScaffolds;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Panels of concrete, foam and asphalt on blocks that take covers. */
@ExtendWith(EphemeralTestServerProvider.class)
class PanelCoversTest {
    @Test
    void everyPanelIsACover(MinecraftServer server) {
        GTBuildingBlocks.panels().values().forEach(panel -> {
            Cover cover = GTCovers.find(panel.toStack());
            assertTrue(cover instanceof PanelOfColor && cover.isDecorative(), panel.getId().toString());
        });
    }

    /** Both on a closed scaffold: number 32484 is of black asphalt, 32452 of black concrete. */
    @Test
    void oneWalksFasterOnAsphaltPanels(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (int panel : new int[] {32_484, 32_452}) {
                site.level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
                site.level.setBlockAndUpdate(site.center(), GTScaffolds.scaffolds().getFirst().get().defaultBlockState().setValue(ScaffoldBlock.DESIGN, ScaffoldBlock.CLOSED));
                ServerPlayer player = TestPlayers.holding(site.level, GTBuildingBlocks.panels().get(panel).toStack(2));
                BuildingBlocksTest.click(player, site.center(), Direction.UP);
                BlockEntity scaffold = site.level.getBlockEntity(site.center());
                Covers covers = Covers.of(scaffold);
                assertNotNull(covers, "The panel is on it");
                assertEquals(1, player.getMainHandItem().getCount());

                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setPos(Vec3.atBottomCenterOf(site.center().above()));
                player.setOnGround(true);
                player.setDeltaMovement(0.1, 0, 0);
                Walking.onTick(new EntityTickEvent.Pre(player));
                assertEquals(panel == 32_484 ? 0.13 : 0.1, player.getDeltaMovement().x, 1e-6);
                site.level.removeBlock(site.center(), false);
            }
        });
    }
}
