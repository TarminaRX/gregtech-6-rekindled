package gregtech.machine.rotation;

import gregtech.energy.EnergyType;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTRotation;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class GearboxTest {
    /** A wrench puts in a gear from the inventory, and takes it out again. */
    @Test
    void aWrenchChangesTheGears(MinecraftServer server) {
        RotationSite.on(server, site -> {
            assertEquals(13, GTRotation.gearboxes().size());
            GearboxBlockEntity gearbox = site.gearbox(site.center(), "bronze");
            ServerPlayer player = site.holdingTool(GTTools.WRENCH.get());
            assertEquals(InteractionResult.PASS, RotationSite.use(player, site.center(), Direction.EAST));
            player.getInventory().add(gear("Steel", 1));
            assertEquals(InteractionResult.PASS, RotationSite.use(player, site.center(), Direction.EAST), "It has to be of bronze");
            assertEquals(2, site.messages().size());

            player.getInventory().add(gear("Bronze", 2));
            assertEquals(InteractionResult.SUCCESS, RotationSite.use(player, site.center(), Direction.EAST));
            assertTrue(gearbox.process().hasGear(Direction.EAST.ordinal()));
            assertEquals(1, player.getInventory().countItem(gear("Bronze", 1).getItem()));
            assertEquals(InteractionResult.SUCCESS, RotationSite.use(player, site.center(), Direction.EAST));
            assertEquals(0, gearbox.process().gears());
            assertEquals(2, player.getInventory().countItem(gear("Bronze", 1).getItem()));
        });
    }

    @Test
    void otherToolsMoveTheAxleAndJamIt(MinecraftServer server) {
        RotationSite.on(server, site -> {
            GearboxBlockEntity gearbox = site.gearbox(site.center(), "bronze", Direction.WEST, Direction.EAST);
            assertTrue(site.inspect(site.center()).matches(".*(wrong|improperly!)"));
            assertEquals(InteractionResult.SUCCESS, site.monkeyWrench(site.center(), Direction.EAST));
            assertTrue(gearbox.process().hasAxle(Direction.WEST.ordinal()));
            assertTrue(site.inspect(site.center()).matches(".*(fits|properly\\.)"));

            ServerPlayer player = site.player(GTTools.SOFT_HAMMER.get().create(ToolMaterials.of("Rubber", "Wood")));
            assertEquals(InteractionResult.SUCCESS, RotationSite.use(player, site.center(), Direction.UP));
            assertTrue(gearbox.process().isJammed());
            assertTrue(site.inspect(site.center()).contains("jammed"));
            RotationSite.use(player, site.center(), Direction.UP);
            assertFalse(gearbox.process().isJammed());
        });
    }

    /** One axle drives two others around corners, which share its power. */
    @Test
    void splitsPowerBetweenItsOutputs(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos center = site.center();
            GearboxBlockEntity gearbox = site.gearbox(center, "bronze", Direction.WEST, Direction.UP, Direction.DOWN);
            AxleBlockEntity input = site.row(center.west(), Direction.EAST, 1, "medium/bronze")[0];
            var above = site.machine(center.above(), "engine/rotation/bronze", Direction.EAST, RotationEngineBlockEntity.class);
            var below = site.machine(center.below(), "engine/rotation/bronze", Direction.EAST, RotationEngineBlockEntity.class);
            for (int tick = 0; tick < 5; tick++) {
                input.energyReceiver(Direction.WEST).insert(EnergyType.ROTATION, 32, 2, false);
                site.site().tick(1, input, gearbox);
            }
            assertEquals(32, above.process().energy(), 32);
            assertTrue(above.process().energy() > 0 && below.process().energy() > 0);
            assertTrue(gearbox.look().isMoving());
            assertEquals(gearbox.look().isClockwise(Direction.UP), gearbox.look().isClockwise(Direction.DOWN));
            assertTrue(gearbox.look().isClockwise(Direction.UP) != gearbox.look().isClockwise(Direction.WEST));
            // Clients see the same.
            GearboxBlockEntity onClient = new GearboxBlockEntity(center, gearbox.getBlockState());
            onClient.handleUpdateTag(gearbox.getUpdateTag(server.registryAccess()), server.registryAccess());
            assertEquals(gearbox.look(), onClient.look());
        });
    }

    /** Bronze stands 64 RU. One gear becomes scrap and the others fall out, but the box stays. */
    @Test
    void shattersWhenItTurnsTooFast(MinecraftServer server) {
        RotationSite.on(server, site -> {
            GearboxBlockEntity gearbox = site.gearbox(site.center(), "bronze", Direction.WEST, Direction.UP, Direction.EAST);
            site.site().tick(10, gearbox);
            List<ItemStack> dropped = site.site().itemsDroppedBy(() -> assertEquals(1,
                    gearbox.energyReceiver(Direction.WEST).insert(EnergyType.ROTATION, 65, 1, false)))
                    .stream().map(item -> item.getItem()).toList();
            assertEquals(2, dropped.stream().filter(stack -> stack.is(gear("Bronze", 1).getItem())).mapToInt(ItemStack::getCount).sum());
            ItemStack scrap = MaterialItemLookup.stack("scrapGt", MaterialCatalog.get().material("Bronze"), 1);
            int pieces = dropped.stream().filter(stack -> stack.is(scrap.getItem())).mapToInt(ItemStack::getCount).sum();
            assertTrue(pieces >= 9 && pieces <= 35, pieces + " pieces");
            assertEquals(0, gearbox.process().gears());
            assertFalse(gearbox.isRemoved());
        });
    }

    @Test
    void keepsItsGearsWhenItIsPickedUp(MinecraftServer server) {
        RotationSite.on(server, site -> {
            GearboxBlockEntity gearbox = site.gearbox(site.center(), "steel", Direction.WEST, Direction.UP);
            site.monkeyWrench(site.center(), Direction.NORTH);
            ItemStack stack = Block.getDrops(gearbox.getBlockState(), site.site().level, site.center(), gearbox, null,
                    site.holdingTool(GTTools.WRENCH.get()).getMainHandItem()).getFirst();
            assertEquals(new GearSet(1 << Direction.WEST.ordinal() | 1 << Direction.UP.ordinal(), 1), stack.get(GTDataComponents.GEARS));

            RotationSite.use(site.player(stack), site.center(), Direction.UP);
            GearboxBlockEntity placed = (GearboxBlockEntity) site.site().level.getBlockEntity(site.center().above());
            assertEquals(gearbox.process().gears(), placed.process().gears());
            assertEquals(1, placed.process().axle());

            // One without gears stacks with new ones.
            site.site().level.removeBlock(site.center(), false);
            GearboxBlockEntity empty = site.gearbox(site.center(), "steel");
            ItemStack emptyStack = Block.getDrops(empty.getBlockState(), site.site().level, site.center(), empty).getFirst();
            assertTrue(ItemStack.isSameItemSameComponents(emptyStack, new ItemStack(empty.getBlockState().getBlock())));
        });
    }

    @Test
    void savesItsParts(MinecraftServer server) {
        RotationSite.on(server, site -> {
            GearboxBlockEntity gearbox = site.gearbox(site.center(), "bronze", Direction.WEST, Direction.UP);
            gearbox.changeAxle(Direction.WEST);
            gearbox.toggle();
            GearboxBlockEntity loaded = new GearboxBlockEntity(site.center(), gearbox.getBlockState());
            loaded.loadWithComponents(gearbox.saveWithoutMetadata(server.registryAccess()), server.registryAccess());
            assertEquals(gearbox.process().gears(), loaded.process().gears());
            assertEquals(gearbox.process().axle(), loaded.process().axle());
            assertTrue(loaded.process().isJammed());
        });
    }

    private static ItemStack gear(String material, int count) {
        return MaterialItemLookup.stack("gearGt", MaterialCatalog.get().material(material), count);
    }
}
