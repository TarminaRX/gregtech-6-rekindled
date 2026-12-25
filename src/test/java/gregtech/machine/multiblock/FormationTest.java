package gregtech.machine.multiblock;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineBlock;
import gregtech.registry.GTMultiblocks;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How large machines find their parts, share them out, and lose them again. */
@ExtendWith(EphemeralTestServerProvider.class)
class FormationTest {
    private static final int COKE_OVEN = 17000;
    private static final int TOWER = 17101;
    private static final int COLD_TOWER = 17111;
    private static final int TOWER_PART = 18102;

    /** Those that fit on the site and take one kind of part in each place. New machines are among them by themselves. */
    private static List<Integer> numbers() {
        return GTMultiblocks.largeMachines().stream().map(machine -> machine.get().definition().id())
                .filter(number -> number != 17198 && number != 17199).toList();
    }

    @Test
    void formsInAllDirectionsAndNotWithoutAPart(MinecraftServer server) {
        assertTrue(numbers().containsAll(List.of(COKE_OVEN, TOWER, COLD_TOWER)));
        MultiblockSite.on(server, site -> {
            for (int number : numbers()) {
                for (Direction front : Direction.Plane.HORIZONTAL) {
                    site.clear();
                    var machine = site.build(number, site.center(), front, LargeMachineBlockEntity.class);
                    assertTrue(machine.formation().isFormed(), number + " " + front);
                    MultiblockSite.forEachPart(number, site.center(), front, (pos, part) -> {
                        assertEquals(site.center(), site.part(pos).target());
                        assertEquals(part.role(), site.part(pos).role());
                        assertEquals(part.design(), site.state(pos).getValue(MultiblockPartBlock.DESIGN));
                        // Every single one is needed.
                        site.level().removeBlock(pos, false);
                        assertFalse(machine.formation().isFormed(), number + " without " + pos);
                        site.put(pos, MultiblockSite.anyOf(part));
                        assertTrue(machine.formation().check(), number + " with " + pos);
                    });
                }
            }
        });
    }

    @Test
    void theWrongPartOrSomethingInsideDoesNotDo(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            var oven = site.build(COKE_OVEN, site.center(), Direction.NORTH, LargeMachineBlockEntity.class);
            BlockPos inside = site.center().south();
            site.level().setBlockAndUpdate(inside, Blocks.TORCH.defaultBlockState());
            assertFalse(oven.formation().check());
            site.level().removeBlock(inside, false);
            assertTrue(oven.formation().check());
            site.put(site.center().above(), TOWER_PART);
            assertFalse(oven.formation().check());
            assertNull(site.part(site.center().above()).target());
        });
    }

    @Test
    void neighboursDoNotShareParts(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos first = site.center().west(3);
            var one = site.build(TOWER, first, Direction.NORTH, LargeMachineBlockEntity.class);
            // Both need the column between them.
            var greedy = site.build(COLD_TOWER, first.east(2), Direction.NORTH, LargeMachineBlockEntity.class);
            assertFalse(greedy.formation().isFormed());
            BlockPos shared = first.east().above(2);
            assertEquals(first, site.part(shared).target(), "The first one keeps it");
            assertTrue(one.formation().check());
            assertFalse(greedy.formation().check());
            BlockPos own = shared.east(2);
            assertEquals(greedy.getBlockPos(), site.part(own).target());
            site.level().removeBlock(greedy.getBlockPos(), false);
            assertNull(site.part(own).target(), "It is free again");
            assertTrue(one.formation().check());
            var latecomer = site.main(COLD_TOWER, first.east(3), Direction.NORTH, LargeMachineBlockEntity.class);
            assertFalse(latecomer.formation().check());
            MultiblockSite.forEachPart(COLD_TOWER, first.east(3), Direction.NORTH, (pos, part) -> site.put(pos, MultiblockSite.anyOf(part)));
            assertTrue(latecomer.formation().check(), "Side by side there is one for each");
            assertTrue(one.formation().check());
            assertEquals(first, site.part(shared).target());
            assertEquals(first.east(3), site.part(shared.east()).target());
        });
    }

    @Test
    void aTakenPartStaysWithItsMachine(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            var north = site.build(TOWER, pos, Direction.NORTH, LargeMachineBlockEntity.class);
            // A second main block in the wall behind would use the same parts, only its own place is missing.
            BlockPos back = pos.south(2);
            var south = site.main(COLD_TOWER, back, Direction.SOUTH, LargeMachineBlockEntity.class);
            assertFalse(south.formation().check());
            assertFalse(north.formation().isFormed(), "One of its parts is a main block now");
            assertEquals(pos, site.part(pos.above()).target());
            assertEquals(pos, site.part(pos.south().above(7)).target());
            // Now they are for the other one.
            site.put(pos, TOWER_PART);
            assertTrue(south.formation().check());
            assertEquals(back, site.part(pos.above()).target());
        });
    }

    @Test
    void lettingGoAndTurning(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            var tower = site.build(TOWER, pos, Direction.NORTH, LargeMachineBlockEntity.class);
            BlockPos hole = pos.south(2).above(3);
            assertEquals(1, site.state(hole).getValue(MultiblockPartBlock.DESIGN));
            assertNotNull(site.fluids(hole, Direction.EAST));
            site.level().setBlockAndUpdate(pos, site.state(pos).setValue(MachineBlock.FACING, Direction.SOUTH));
            site.site().tick(1, tower);
            assertFalse(tower.formation().isFormed());
            assertNull(site.part(hole).target());
            assertEquals(0, site.state(hole).getValue(MultiblockPartBlock.DESIGN), "It looks like any other");
            assertNull(site.fluids(hole, Direction.EAST));
            site.level().setBlockAndUpdate(pos, site.state(pos).setValue(MachineBlock.FACING, Direction.NORTH));
            site.site().tick(1, tower);
            assertTrue(tower.formation().isFormed());
            assertNotNull(site.fluids(hole, Direction.EAST));

            site.level().removeBlock(pos, false);
            assertNull(site.part(hole).target());
            assertEquals(0, site.state(hole).getValue(MultiblockPartBlock.DESIGN));
        });
    }

    @Test
    void partsKnowTheirMachineAfterAReload(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            site.build(TOWER, pos, Direction.WEST, LargeMachineBlockEntity.class);
            BlockPos bottom = pos.east().south();
            IFluidHandler old = site.fluids(bottom, Direction.SOUTH);
            MultiblockSite.forEachPart(TOWER, pos, Direction.WEST, (place, part) -> site.reload(place));
            BlockEntity main = site.reload(pos);
            assertSame(main, site.part(bottom).main());
            assertEquals(100, site.fill(bottom, Direction.SOUTH, "oil", 100), "Before anything has ticked");
            assertEquals(0, old.fill(MultiblockSite.fluid("oil", 100), FluidAction.EXECUTE), "The old one leads nowhere");
            site.site().tick(1, main);
            assertEquals(100, site.fill(bottom, Direction.SOUTH, "oil", 100));
            // What somebody still holds stops working as soon as a part is gone.
            IFluidHandler held = site.fluids(bottom, Direction.SOUTH);
            site.level().removeBlock(pos.above(5).east(), false);
            assertEquals(0, held.fill(MultiblockSite.fluid("oil", 100), FluidAction.EXECUTE));
            assertNull(site.fluids(bottom, Direction.SOUTH));
        });
    }

    @Test
    void partsOnlyLetThroughWhatTheyShould(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            var tower = site.build(TOWER, pos, Direction.NORTH, LargeMachineBlockEntity.class);
            BlockPos base = pos.south().below();
            assertNull(site.items(base, Direction.DOWN));
            assertNull(site.fluids(base, Direction.DOWN));
            assertEquals(4, site.energy(base, Direction.DOWN).insert(EnergyType.HEAT, 16, 4, false));
            assertEquals(64, tower.process().state().storedEnergy());
            assertFalse(site.energy(base, Direction.DOWN).takes(EnergyType.COLD));

            BlockPos bottom = pos.south().east();
            assertNull(site.energy(bottom, Direction.EAST));
            assertEquals(50, site.fill(bottom, Direction.EAST, "oil", 50));
            assertEquals(0, site.fill(bottom.south(), Direction.SOUTH, "oil", 50), "The back is for results");
            assertNotNull(site.items(bottom, Direction.EAST));
            BlockPos upper = bottom.above(4);
            assertEquals(0, site.fill(upper, Direction.EAST, "oil", 50), "Only the lowest layer takes something in");
            assertNull(site.items(upper, Direction.EAST));
            assertNotNull(site.fluids(upper, Direction.EAST));
        });
    }

    @Test
    void clicksHelpToBuild(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            var oven = site.main(COKE_OVEN, pos, Direction.NORTH, LargeMachineBlockEntity.class);
            ServerPlayer player = site.player(new ItemStack(GTMultiblocks.part(COKE_OVEN + 1000), 64));
            click(site, player, pos);
            // Everything next to the main block, in its own row and the one behind.
            assertEquals(64 - 8 - 8, player.getMainHandItem().getCount());
            assertFalse(oven.formation().isFormed());
            click(site, player, pos.south().above());
            click(site, player, pos.south().below());
            assertEquals(64 - 25, player.getMainHandItem().getCount());
            assertTrue(oven.formation().isFormed());

            look(site, pos.above());
            assertTrue(site.messages().contains(text("formed")), site.messages().toString());
            site.level().removeBlock(pos.above(), false);
            look(site, pos);
            assertTrue(site.messages().contains(text("not_formed")), site.messages().toString());
            site.put(pos.east(5), 18000);
            look(site, pos.east(5));
            assertEquals(List.of(text("no_main")), site.messages());
        });
    }

    private static String text(String key) {
        return Component.translatable("message.gregtech.multiblock." + key).getString();
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
    }

    private static void click(MultiblockSite site, ServerPlayer player, BlockPos pos) {
        assertTrue(site.state(pos).useItemOn(player.getMainHandItem(), site.level(), player, InteractionHand.MAIN_HAND, hit(pos)).consumesAction());
    }

    private static void look(MultiblockSite site, BlockPos pos) {
        site.messages().clear();
        MaterialToolItem glass = GTTools.MAGNIFYING_GLASS.get();
        ServerPlayer player = site.player(glass.create(ToolMaterials.of("Steel", "Steel")));
        player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(pos)));
    }
}
