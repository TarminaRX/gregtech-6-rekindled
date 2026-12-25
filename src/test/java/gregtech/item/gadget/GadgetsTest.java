package gregtech.item.gadget;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.machine.burningbox.BurningBoxBlock;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTGadgets;
import gregtech.registry.GTWires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the small things do that lie in a pocket. */
@ExtendWith(EphemeralTestServerProvider.class)
class GadgetsTest {
    @Test
    void lightersRunEmpty(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.NETHERRACK.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, GTGadgets.LIGHTER.toStack());
            for (int use = 1; use < 100; use++) {
                site.level.removeBlock(site.center().above(), false);
                assertEquals(InteractionResult.SUCCESS, use(site, player, Direction.UP));
                assertTrue(site.level.getBlockState(site.center().above()).is(Blocks.FIRE));
                assertTrue(player.getMainHandItem().is(GTGadgets.LIGHTER));
                assertEquals(100 - use, player.getMainHandItem().get(GTGadgets.USES_LEFT));
            }
            // There is nothing to light, so it costs nothing.
            assertEquals(InteractionResult.PASS, use(site, player, Direction.UP));
            assertTrue(player.getMainHandItem().is(GTGadgets.LIGHTER));
            site.level.removeBlock(site.center().above(), false);
            use(site, player, Direction.UP);
            assertTrue(player.getMainHandItem().is(GTGadgets.EMPTY_LIGHTER));
            assertEquals(1, player.getMainHandItem().getCount());

            // A stack of full ones does not work, but a stack of matches does.
            assertEquals(InteractionResult.PASS, use(site, TestPlayers.holding(site.level, new ItemStack(GTGadgets.LIGHTER.get(), 2)), Direction.UP));
            ServerPlayer matches = TestPlayers.holding(site.level, new ItemStack(GTGadgets.MATCH.get(), 64));
            for (int i = 0; i < 64; i++) {
                site.level.removeBlock(site.center().above(), false);
                use(site, matches, Direction.UP);
            }
            assertTrue(matches.getMainHandItem().isEmpty());
        });
    }

    @Test
    void lightersLightMachinesTntAndCreepers(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockEntity box = site.place(site.center(), "burning_box/solid/brick", BlockEntity.class);
            Direction front = box.getBlockState().getValue(BurningBoxBlock.FACING);
            ServerPlayer player = TestPlayers.holding(site.level, GTGadgets.LIGHTER.toStack());
            // Only the front of a machine burns, and there is no fire next to it.
            assertEquals(InteractionResult.PASS, use(site, player, front.getOpposite()));
            assertTrue(site.level.getBlockState(site.center().relative(front.getOpposite())).isAir());
            assertEquals(InteractionResult.SUCCESS, use(site, player, front));
            assertTrue(site.level.getBlockState(site.center()).getValue(BurningBoxBlock.LIT));

            ServerPlayer fireman = TestPlayers.holding(site.level, GTGadgets.smallThings().get(1998).item().toStack());
            assertEquals(InteractionResult.SUCCESS, use(site, fireman, front));
            assertFalse(site.level.getBlockState(site.center()).getValue(BurningBoxBlock.LIT));
            assertEquals(2550, fireman.getMainHandItem().get(GTBuildingBlocks.SPRAY_LEFT));

            site.level.setBlockAndUpdate(site.center(), Blocks.TNT.defaultBlockState());
            assertEquals(InteractionResult.SUCCESS, use(site, player, Direction.UP));
            assertTrue(site.level.getBlockState(site.center()).isAir());

            Creeper creeper = EntityType.CREEPER.create(site.level);
            creeper.setPos(Vec3.atBottomCenterOf(site.center()));
            assertTrue(player.getMainHandItem().getItem().onLeftClickEntity(player.getMainHandItem(), player, creeper));
            assertTrue(creeper.isIgnited());
            assertEquals(97, player.getMainHandItem().get(GTGadgets.USES_LEFT));
        });
    }

    @Test
    void extinguishersPutOutFires(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-1, 0, -1), site.center().offset(1, 0, 1))) {
                site.level.setBlock(pos, Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_CLIENTS);
                site.level.setBlock(pos.above(), Blocks.FIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            ItemStack can = GTGadgets.smallThings().get(1998).item().toStack();
            can.set(GTBuildingBlocks.SPRAY_LEFT, 50);
            ServerPlayer player = TestPlayers.holding(site.level, can);
            // Enough for five of nine.
            assertEquals(InteractionResult.SUCCESS, use(site, player, Direction.UP));
            assertEquals(4, BlockPos.betweenClosedStream(site.center().offset(-1, 1, -1), site.center().offset(1, 1, 1))
                    .filter(pos -> site.level.getBlockState(pos).is(Blocks.FIRE)).count());
            assertTrue(player.getMainHandItem().is(GTBuildingBlocks.EMPTY_CAN));

            site.level.setBlockAndUpdate(site.center(), Blocks.CAMPFIRE.defaultBlockState());
            use(site, TestPlayers.holding(site.level, GTGadgets.smallThings().get(1998).item().toStack()), Direction.UP);
            assertFalse(site.level.getBlockState(site.center()).getValue(CampfireBlock.LIT));
        });
    }

    @Test
    void compassesSwitchInACircle(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(GTGadgets.compass(CompassItem.Target.NORTH), 3));
            player.setShiftKeyDown(true);
            for (CompassItem.Target target : CompassItem.Target.values()) {
                assertTrue(player.getMainHandItem().is(GTGadgets.compass(target)));
                assertEquals(InteractionResult.SUCCESS, use(site, player, Direction.UP));
            }
            assertTrue(player.getMainHandItem().is(GTGadgets.compass(CompassItem.Target.NORTH)));
            assertEquals(3, player.getMainHandItem().getCount());
        });
    }

    @Test
    void bagsHoldLoot(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            for (int id = 13_000; id <= 13_003; id++) {
                int number = id;
                ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(GTGadgets.smallThings().get(id).asItem(), 20));
                List<ItemEntity> drops = site.itemsDroppedBy(() -> {
                    for (int i = 0; i < 20; i++) use(site, player, Direction.UP);
                });
                assertEquals(id == 13_002 ? 60 : 20, drops.size(), () -> "bag " + number);
                assertTrue(drops.stream().noneMatch(drop -> drop.getItem().isEmpty()));
                assertTrue(player.getMainHandItem().isEmpty());
            }
        });
    }

    @Test
    void remotesSetOffWhatTheyKnow(MinecraftServer server) {
        TestSite.on(server, site -> {
            List<BlockPos> fired = new ArrayList<>();
            site.level.setBlockAndUpdate(site.center(), Blocks.CHEST.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, GTGadgets.smallThings().get(9000).item().toStack());
            player.setPos(Vec3.atCenterOf(site.center()));
            player.setShiftKeyDown(true);
            assertEquals(InteractionResult.SUCCESS, use(site, player, Direction.UP));
            assertFalse(player.getMainHandItem().has(GTGadgets.REMOTE_TARGETS));

            class Bomb extends BlockEntity implements RemoteActivatable {
                private boolean isEndless = true;

                Bomb() {
                    super(BlockEntityType.CHEST, site.center(), Blocks.CHEST.defaultBlockState());
                }

                @Override
                public boolean remoteActivate() {
                    fired.add(worldPosition);
                    return isEndless;
                }
            }
            Bomb bomb = new Bomb();
            site.level.setBlockEntity(bomb);
            use(site, player, Direction.UP);
            assertEquals(1, player.getMainHandItem().get(GTGadgets.REMOTE_TARGETS).size());
            player.setShiftKeyDown(false);
            player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(1, fired.size());
            assertEquals(1, player.getMainHandItem().get(GTGadgets.REMOTE_TARGETS).size());
            bomb.isEndless = false;
            player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND);
            assertEquals(2, fired.size());
            assertFalse(player.getMainHandItem().has(GTGadgets.REMOTE_TARGETS));

            // Clicking it twice takes it off the list again.
            player.setShiftKeyDown(true);
            use(site, player, Direction.UP);
            use(site, player, Direction.UP);
            assertFalse(player.getMainHandItem().has(GTGadgets.REMOTE_TARGETS));
        });
    }

    @Test
    void metersReadWires(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), GTWires.wires().findFirst().orElseThrow().get().defaultBlockState());
            List<String> messages = new ArrayList<>();
            ServerPlayer player = TestPlayers.holding(site.level, GTGadgets.smallThings().get(10_003).item().toStack(), messages::add);
            assertEquals(InteractionResult.SUCCESS, use(site, player, Direction.UP));
            assertEquals(List.of("0 EU/t"), messages);
            assertEquals(InteractionResult.PASS, use(site, TestPlayers.holding(site.level, GTGadgets.smallThings().get(10_004).item().toStack()), Direction.UP));
        });
    }

    /** Recipes take everything out of a lighter. */
    @Test
    void recipesLeaveEmptyLighters(MinecraftServer server) {
        assertTrue(GTGadgets.LIGHTER.toStack().getCraftingRemainingItem().is(GTGadgets.EMPTY_LIGHTER));
        assertTrue(GTGadgets.PLASTIC_LIGHTER.toStack().getCraftingRemainingItem().is(GTGadgets.EMPTY_PLASTIC_LIGHTER));
        ItemStack used = GTGadgets.PLASTIC_LIGHTER.toStack();
        used.set(GTGadgets.USES_LEFT, 50);
        assertTrue(used.getCraftingRemainingItem().is(GTGadgets.BROKEN_PLASTIC_LIGHTER));
        assertFalse(GTGadgets.MATCH.toStack().hasCraftingRemainingItem());
        Item pellet = GTGadgets.smallThings().get(5999).asItem();
        assertEquals(200, new ItemStack(pellet).getBurnTime(null));
        assertFalse(new ItemStack(Items.STICK).hasCraftingRemainingItem());
    }

    private static InteractionResult use(TestSite site, ServerPlayer player, Direction side) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) return InteractionResult.PASS;
        UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(site.center()).relative(side, 0.5), side, site.center(), false));
        InteractionResult result = held.onItemUseFirst(context);
        return result != InteractionResult.PASS ? result : held.useOn(context);
    }
}
