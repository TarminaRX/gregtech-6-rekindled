package gregtech.block.mortar;

import com.mojang.authlib.GameProfile;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMortars;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class MortarTest {
    private static final Vec3 RIM = new Vec3(0.5, 6 / 16.0, 0.2);

    @Test
    void everyClickGrindsOnePiece(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            hold(player, new ItemStack(Items.COAL, 3));
            assertEquals(InteractionResult.CONSUME, click(site, player, Direction.UP, RIM));
            assertEquals(2, player.getMainHandItem().getCount());
            assertEquals(1, count(player, stack("dust", "Coal", 1).getItem()));

            click(site, player, Direction.NORTH, new Vec3(0.5, 0.2, 2 / 16.0));
            assertEquals(1, player.getMainHandItem().getCount());
            assertEquals(2, count(player, stack("dust", "Coal", 1).getItem()));
        });
    }

    @Test
    void theLastPieceTurnsIntoDustInTheHand(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            hold(player, new ItemStack(Items.COAL));
            click(site, player, Direction.UP, RIM);
            assertTrue(ItemStack.matches(stack("dust", "Coal", 1), player.getMainHandItem()));
        });
    }

    @Test
    void grindingMakesHungryAndFatigueMakesItWorse(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            hold(player, new ItemStack(Items.COAL, 2));
            click(site, player, Direction.UP, RIM);
            assertEquals(16 * 16 / 250F, player.getFoodData().getExhaustionLevel(), 1e-4);

            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100, 1));
            click(site, player, Direction.UP, RIM);
            assertEquals((1 + 3) * 16 * 16 / 250F, player.getFoodData().getExhaustionLevel(), 1e-4);
        });
    }

    @Test
    void creativePlayersUseUpItemsButNeverGetHungry(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            player.setGameMode(GameType.CREATIVE);
            hold(player, new ItemStack(Items.COAL, 2));
            click(site, player, Direction.UP, RIM);
            assertEquals(1, player.getMainHandItem().getCount());
            assertEquals(0, player.getFoodData().getExhaustionLevel());
        });
    }

    @Test
    void wholeStacksFallToTheGroundIfTheyDoNotFit(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            for (int slot = 0; slot < 36; slot++) player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
            Item glass = stack("dust", "Glass", 1).getItem();
            player.getInventory().setItem(20, new ItemStack(glass, 60));
            hold(player, new ItemStack(Items.GLASS, 5)); // Each gives 9 pieces, and only 4 would fit.
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> click(site, player, Direction.UP, RIM));
            assertEquals(60, player.getInventory().getItem(20).getCount());
            assertEquals(1, dropped.size());
            assertTrue(ItemStack.matches(new ItemStack(glass, 9), dropped.getFirst().getItem()));
            assertEquals(player.position(), dropped.getFirst().position());
        });
    }

    @Test
    void someResultsAreAMatterOfLuck(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            site.level.random.setSeed(1);
            hold(player, new ItemStack(Items.POTATO, 64));
            for (int i = 0; i < 64; i++) click(site, player, Direction.UP, RIM);
            assertEquals(0, count(player, Items.POTATO));
            // 256 pieces with a chance of 40% each: 102 on average, with a standard deviation of 7.8.
            int dust = count(player, stack("dustSmall", "Potato", 1).getItem());
            assertTrue(dust > 65 && dust < 140, "Got " + dust);
        });
    }

    @Test
    void uselessItemsAreNeitherGroundNorPlaced(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            for (ItemStack stack : List.of(new ItemStack(Items.DIRT, 2), new ItemStack(Items.IRON_INGOT, 2), ItemStack.EMPTY)) {
                hold(player, stack.copy());
                assertTrue(click(site, player, Direction.UP, RIM).consumesAction());
                assertTrue(ItemStack.matches(stack, player.getMainHandItem()));
                assertTrue(site.level.isEmptyBlock(site.center().above()));
            }
        });
    }

    /** The original opens the recipe viewer there. */
    @Test
    void oneCornerOfTheTopDoesNotGrind(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            hold(player, new ItemStack(Items.COAL, 2));
            click(site, player, Direction.UP, new Vec3(0.2, 6 / 16.0, 0.2));
            assertEquals(2, player.getMainHandItem().getCount());
            click(site, player, Direction.UP, new Vec3(0.2, 6 / 16.0, 0.8));
            assertEquals(1, player.getMainHandItem().getCount());
        });
    }

    @Test
    void automationCannotUseIt(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            ServerPlayer machine = TestPlayers.holding(site.level, new ItemStack(Items.COAL, 2));
            click(site, machine, Direction.UP, RIM);
            assertEquals(2, machine.getMainHandItem().getCount());
            assertNull(site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), Direction.UP));
        });
    }

    @Test
    void theBowlIsHollow(MinecraftServer server) {
        withMortar(server, (site, player) -> {
            AABB inside = new AABB(0.3, 0.07, 0.3, 0.7, 0.3, 0.7).move(site.center());
            assertTrue(site.level.noCollision(inside));
            assertFalse(site.level.noCollision(inside.move(0.1, 0, 0)));
            assertFalse(site.level.noCollision(inside.move(0, -0.05, 0)));
        });
    }

    @Test
    void allFiveHaveTheOriginalsNameStrengthAndDrop(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (MortarType type : MortarType.values()) {
                Block block = GTMortars.get(type).get();
                BlockState state = block.defaultBlockState();
                assertEquals(type.definition().displayName(), new ItemStack(block).getHoverName().getString());
                assertEquals(16, new ItemStack(block).getMaxStackSize());
                assertEquals(1, state.getDestroySpeed(site.level, site.center()));
                assertEquals(5, state.getExplosionResistance(site.level, site.center(), null));
                assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE));
                assertFalse(state.requiresCorrectToolForDrops());
                List<ItemStack> drops = Block.getDrops(state, site.level, site.center(), null);
                assertEquals(1, drops.size());
                assertTrue(drops.getFirst().is(block.asItem()));
            }
        });
    }

    private static void withMortar(MinecraftServer server, BiConsumer<TestSite, ServerPlayer> test) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), GTMortars.get(MortarType.STEEL).get().defaultBlockState());
            ServerPlayer player = TestPlayers.leavingLater(new RealPlayer(site.level));
            player.setGameMode(GameType.SURVIVAL);
            test.accept(site, player);
        });
    }

    /** Mortars ignore fake players, so this one claims to be real. */
    private static final class RealPlayer extends FakePlayer {
        private RealPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "tester"));
        }

        @Override
        public boolean isFakePlayer() {
            return false;
        }
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    private static InteractionResult click(TestSite site, ServerPlayer player, Direction face, Vec3 location) {
        BlockPos pos = site.center();
        BlockHitResult hit = new BlockHitResult(location.add(Vec3.atLowerCornerOf(pos)), face, pos, false);
        return player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().items.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }
}
