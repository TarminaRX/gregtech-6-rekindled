package gregtech.tool;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTTools;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What scissors cut. */
@ExtendWith(EphemeralTestServerProvider.class)
class ScissorsTest {
    private static ItemStack scissors() {
        return GTTools.SCISSORS.get().create(ToolMaterials.of("Steel", "Steel"));
    }

    @Test
    void shearsASheepOnceWithEitherButton(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (boolean hits : new boolean[] {true, false}) {
                Sheep sheep = EntityType.SHEEP.create(site.level);
                sheep.setPos(site.center().getCenter());
                ServerPlayer player = TestPlayers.holding(site.level, scissors());
                for (int i = 0; i < 2; i++) {
                    if (hits) player.attack(sheep);
                    else player.getMainHandItem().interactLivingEntity(player, sheep, InteractionHand.MAIN_HAND);
                    if (i == 0) assertEquals(sheep.getMaxHealth(), sheep.getHealth(), "It does not hurt");
                }
                assertTrue(sheep.isSheared());
                int wool = player.getInventory().countItem(Items.WHITE_WOOL);
                assertTrue(wool >= 1 && wool <= 3, "Wool: " + wool);
                assertEquals(hits ? 20 + 200 : 20, ToolWear.current(player.getMainHandItem()), "The second hit is a real one");
            }
        });
    }

    @Test
    void cutsTripwiresAndVines(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.TRIPWIRE.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, scissors());
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false);
            player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            assertEquals(1, player.getInventory().countItem(Items.STRING), "Scissors collect what they cut");
            assertTrue(site.level.getBlockState(site.center()).isAir());
            assertEquals(100, ToolWear.current(player.getMainHandItem()));

            site.level.setBlockAndUpdate(site.center().north(), Blocks.STONE.defaultBlockState());
            site.level.setBlockAndUpdate(site.center(), Blocks.VINE.defaultBlockState().setValue(net.minecraft.world.level.block.VineBlock.NORTH, true));
            player.gameMode.destroyBlock(site.center());
            assertEquals(1, player.getInventory().countItem(Items.VINE)
                    + site.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(site.center()).inflate(2)).size());
            assertFalse(scissors().isCorrectToolForDrops(Blocks.STONE.defaultBlockState()));
        });
    }
}
