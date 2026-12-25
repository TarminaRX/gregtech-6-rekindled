package gregtech.cover;

import gregtech.machine.MachineBlockEntity;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Conveyors, robot arms and item filters, between an oven and a chest. */
@ExtendWith(EphemeralTestServerProvider.class)
class ItemCoversTest {
    private static final int INPUT = 0;
    private static final int OUTPUT = 1;

    private static MachineBlockEntity oven(CoverSite site) {
        return (MachineBlockEntity) site.place(site.center(), "oven/steel");
    }

    /** On the side that an oven lets things out of. */
    private static Direction outputSide(CoverSite site) {
        for (Direction side : Direction.values()) {
            IItemHandler slots = items(site, side);
            if (side != Direction.NORTH && slots != null && !slots.extractItem(OUTPUT, 1, true).isEmpty()) return side;
        }
        throw new AssertionError("No side lets anything out");
    }

    private static Direction inputSide(CoverSite site) {
        for (Direction side : Direction.values()) {
            IItemHandler slots = items(site, side);
            if (side != Direction.NORTH && slots != null && slots.insertItem(INPUT, new ItemStack(Items.BEEF), true).isEmpty()) return side;
        }
        throw new AssertionError("No side lets anything in");
    }

    private static IItemHandler items(CoverSite site, Direction side) {
        return site.site().level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), side);
    }

    private static ChestBlockEntity chest(CoverSite site, Direction side) {
        BlockPos pos = site.center().relative(side);
        site.site().level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.site().level.getBlockEntity(pos);
    }

    @Test
    void aConveyorMovesOneStackAtATime(MinecraftServer server) {
        CoverSite.on(server, site -> {
            MachineBlockEntity oven = oven(site);
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.COOKED_BEEF, 40));
            Direction side = outputSide(site);
            ChestBlockEntity chest = chest(site, side);
            assertTrue(Covers.install(oven, side, CoverSite.item("component/conveyor/lv")));
            site.tick(1, 255);
            assertTrue(chest.isEmpty());
            site.tick(256, 1);
            assertEquals(40, chest.getItem(0).getCount());
            assertTrue(oven.inventory().getStackInSlot(OUTPUT).isEmpty());
            assertEquals(1, items(site, side).insertItem(INPUT, new ItemStack(Items.BEEF), true).getCount(), "Nothing comes in against it");
        });
    }

    @Test
    void theFastestOnesWorkEveryTick(MinecraftServer server) {
        CoverSite.on(server, site -> {
            MachineBlockEntity oven = oven(site);
            Direction side = inputSide(site);
            ChestBlockEntity chest = chest(site, side);
            chest.setItem(3, new ItemStack(Items.BEEF, 10));
            chest.setItem(7, new ItemStack(Items.BEEF, 10));
            assertTrue(Covers.install(oven, side, CoverSite.item("component/conveyor/puv1")));
            site.click(site.center(), side, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            site.tick(1, 1);
            assertEquals(10, oven.inventory().getStackInSlot(INPUT).getCount());
            site.tick(2, 1);
            assertEquals(20, oven.inventory().getStackInSlot(INPUT).getCount());
            assertTrue(chest.isEmpty());
        });
    }

    @Test
    void withoutANeighbourItDropsThem(MinecraftServer server) {
        CoverSite.on(server, site -> {
            MachineBlockEntity oven = oven(site);
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.COOKED_BEEF, 40));
            Direction side = outputSide(site);
            Covers.install(oven, side, CoverSite.item("component/conveyor/ulv"));
            List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> site.tick(512, 1));
            assertEquals(1, dropped.size());
            assertEquals(40, dropped.getFirst().getItem().getCount());
        });
    }

    @Test
    void aRobotArmUsesOneSlot(MinecraftServer server) {
        CoverSite.on(server, site -> {
            MachineBlockEntity oven = oven(site);
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.COOKED_BEEF, 40));
            Direction side = outputSide(site);
            ChestBlockEntity chest = chest(site, side);
            assertTrue(Covers.install(oven, side, CoverSite.item("component/robot_arm/puv1")));
            for (int clicks = 0; clicks < 5; clicks++) site.click(site.center(), side, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertEquals(5, site.messages().size());
            site.tick(0, 1);
            assertEquals(40, chest.getItem(5).getCount(), "Puts it into slot 5");

            // Turned around it takes from a slot of the chest, whatever else is in there.
            Covers.at(oven, side).setValue(-1 - 5);
            chest.setItem(5, new ItemStack(Items.BEEF, 3));
            chest.setItem(0, new ItemStack(Items.MUTTON, 9));
            site.click(site.center(), side, CoverSite.tool(GTTools.MONKEY_WRENCH.get()));
            assertEquals(1, Covers.at(oven, side).design());
            assertTrue(Covers.of(oven).remove(side).is(CoverSite.item("component/robot_arm/puv1").getItem()));

            Direction input = inputSide(site);
            ChestBlockEntity source = chest(site, input);
            source.setItem(0, new ItemStack(Items.MUTTON, 9));
            source.setItem(5, new ItemStack(Items.BEEF, 3));
            Covers.install(oven, input, CoverSite.item("component/robot_arm/puv1"));
            Covers.at(oven, input).setDesign(1);
            Covers.at(oven, input).setValue(-1 - 5);
            site.tick(0, 1);
            assertTrue(oven.inventory().getStackInSlot(INPUT).is(Items.BEEF));
            assertEquals(9, source.getItem(0).getCount());
        });
    }

    @Test
    void aFilterLetsOneItemPass(MinecraftServer server) {
        CoverSite.on(server, site -> {
            MachineBlockEntity oven = oven(site);
            Direction side = inputSide(site);
            site.click(site.center(), side, CoverSite.item("cover/item_filter"));
            assertFalse(passes(site, side, Items.BEEF));
            site.click(site.center(), side, new ItemStack(Items.BEEF));
            assertTrue(passes(site, side, Items.BEEF));
            assertFalse(passes(site, side, Items.MUTTON));
            site.click(site.center(), side, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertFalse(passes(site, side, Items.BEEF));
            assertTrue(passes(site, side, Items.MUTTON));
            Covers.of(oven).setStopped(true);
            assertFalse(passes(site, side, Items.MUTTON));
        });
    }

    private static boolean passes(CoverSite site, Direction side, Item item) {
        return items(site, side).insertItem(INPUT, new ItemStack(item), true).isEmpty();
    }
}
