package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.BasicMachineMenu;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.AutocrafterRecipesTest;
import gregtech.registry.GTElectric;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs boxinators, unboxinators and autocrafters on real cables, tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class BoxingMachinesTest {
    /** Where the USB stick goes: behind nine inputs and twelve outputs. */
    private static final int PLAN_SLOT = 9 + 12;
    private static final int LONGEST_WAIT = 5_000;

    /** One that looks to the east. */
    private static BasicMachineBlockEntity place(ElectricSite site, BlockPos pos, String id) {
        site.site().level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getOptional(GregTech.id(id)).orElseThrow()
                .defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        return (BasicMachineBlockEntity) site.site().level.getBlockEntity(pos);
    }

    /** They push what they have done out to their right, which is north here. */
    private static ChestBlockEntity chestFor(ElectricSite site, BasicMachineBlockEntity machine) {
        site.site().level.setBlockAndUpdate(machine.getBlockPos().north(), Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.site().level.getBlockEntity(machine.getBlockPos().north());
    }

    private static ItemStack bronze(String form, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material("Bronze"), count);
    }

    /** A box that gives current to the top, a cable on it, and the machine on that. */
    private static BatteryBoxBlockEntity boxBelow(ElectricSite site) {
        BatteryBoxBlockEntity box = site.machine(site.center(), "battery_box/lv", Direction.UP, BatteryBoxBlockEntity.class);
        BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/lv")).findFirst().orElseThrow().get();
        for (int slot = 0; slot < 2; slot++) box.inventory().setStackInSlot(slot, battery.withEnergy(battery.capacity()));
        site.wire(site.center().above(), "cable_gt02/tin", Direction.DOWN, Direction.UP);
        return box;
    }

    private static int runUntilDone(ElectricSite site, BatteryBoxBlockEntity box, BasicMachineBlockEntity machine, ChestBlockEntity chest, int pieces) {
        int ticks = 0;
        while (chest.countItem(chest.getItem(0).getItem()) < pieces) {
            site.tick(box, machine);
            assertTrue(++ticks < LONGEST_WAIT, machine.process().state() + " " + machine.inputs() + " " + machine.activity());
        }
        return ticks;
    }

    @Test
    void aBatteryBoxDrivesABoxinator(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BatteryBoxBlockEntity box = boxBelow(site);
            BasicMachineBlockEntity machine = place(site, site.center().above(2), "boxinator/lv");
            ChestBlockEntity chest = chestFor(site, machine);
            machine.inventory().setStackInSlot(0, bronze("nugget", 29));
            machine.inventory().setStackInSlot(1, GTSelectorTags.all().get(9).toStack());
            int ticks = runUntilDone(site, box, machine, chest, 3);
            GregTech.LOGGER.info("Three ingots took {} ticks", ticks);
            assertTrue(chest.getItem(0).is(bronze("ingot", 1).getItem()));
            assertEquals(2, machine.inventory().getStackInSlot(0).getCount());
            assertEquals(1, machine.inventory().getStackInSlot(1).getCount(), "The tag stays");
            // Another tag, another result, but there are too few pieces for it.
            machine.inventory().setStackInSlot(1, GTSelectorTags.all().get(6).toStack());
            for (int i = 0; i < 100; i++) site.tick(box, machine);
            assertEquals(2, machine.inventory().getStackInSlot(0).getCount());
            machine.inventory().setStackInSlot(0, bronze("nugget", 6));
            for (int i = 0; i < 100; i++) site.tick(box, machine);
            assertEquals(1, chest.countItem(bronze("billet", 1).getItem()));
        });
    }

    @Test
    void anUnboxinatorTakesItApartAgain(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BatteryBoxBlockEntity box = boxBelow(site);
            BasicMachineBlockEntity machine = place(site, site.center().above(2), "unboxinator/lv");
            ChestBlockEntity chest = chestFor(site, machine);
            machine.inventory().setStackInSlot(0, bronze("ingot", 3));
            runUntilDone(site, box, machine, chest, 27);
            assertTrue(chest.getItem(0).is(bronze("nugget", 1).getItem()));
        });
    }

    @Test
    void aBatteryBoxDrivesAnAutocrafter(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BatteryBoxBlockEntity box = boxBelow(site);
            BasicMachineBlockEntity machine = place(site, site.center().above(2), "autocrafter/lv");
            ChestBlockEntity chest = chestFor(site, machine);
            machine.inventory().setStackInSlot(0, new ItemStack(Items.HONEY_BOTTLE, 9));
            for (int i = 0; i < 100; i++) site.tick(box, machine);
            assertTrue(chest.isEmpty(), "Nothing to do without a plan");

            Item honey = Items.HONEY_BOTTLE;
            ItemStack plan = AutocrafterRecipesTest.planFor(site.site().level, honey, honey, Items.AIR, honey, honey);
            machine.inventory().setStackInSlot(PLAN_SLOT, plan);
            int ticks = runUntilDone(site, box, machine, chest, 1);
            GregTech.LOGGER.info("A block of honey took {} ticks", ticks);
            assertEquals(1, chest.countItem(Items.HONEY_BLOCK));
            assertEquals(4, chest.countItem(Items.GLASS_BOTTLE), "The bottles come back");
            assertEquals(1, machine.inventory().getStackInSlot(0).getCount() % 4);
            assertTrue(ItemStack.matches(plan, machine.inventory().getStackInSlot(PLAN_SLOT)), "The stick stays");
            // 1024 ticks at 16 EU. Each of the two batteries gives up to 32 EU in a tick.
            assertTrue(ticks >= 1024 * 16 / 64, ticks + " ticks");
        });
    }

    /** The stick has a slot of its own, and pipes only bring what is on it. */
    @Test
    void thePlanDecidesWhatPipesMayInsert(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BasicMachineBlockEntity machine = place(site, site.center(), "autocrafter/lv");
            assertEquals(9, machine.inventory().inputSlots());
            assertEquals(12, machine.inventory().outputSlots());
            assertEquals(PLAN_SLOT, machine.inventory().planSlot());
            // The left side is one for items. The machine looks to the east.
            IItemHandler pipe = machine.automationAccess(Direction.SOUTH);
            ItemStack bottles = new ItemStack(Items.HONEY_BOTTLE, 4);
            assertEquals(4, ItemHandlerHelper.insertItem(pipe, bottles, true).getCount(), "Nothing is of use without a plan");
            Item honey = Items.HONEY_BOTTLE;
            ItemStack plan = AutocrafterRecipesTest.planFor(site.site().level, honey, honey, Items.AIR, honey, honey);
            assertFalse(ItemHandlerHelper.insertItem(pipe, plan, true).isEmpty());
            machine.inventory().setStackInSlot(PLAN_SLOT, plan);
            assertEquals(1, ItemHandlerHelper.insertItem(pipe, new ItemStack(Items.EGG), true).getCount());
            assertTrue(ItemHandlerHelper.insertItem(pipe, bottles, false).isEmpty());
            for (int slot = 0; slot < pipe.getSlots(); slot++) {
                assertTrue(pipe.extractItem(slot, 1, true).isEmpty());
            }
            assertTrue(machine.automationAccess(null).extractItem(PLAN_SLOT, 1, true).isEmpty());
        });
    }

    /** Shift-clicking puts sticks into their slot and everything else into the others. */
    @Test
    void theScreenHasASlotForTheStick(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BasicMachineBlockEntity machine = place(site, site.center(), "autocrafter/lv");
            ItemStack plan = AutocrafterRecipesTest.planFor(site.site().level, Items.HONEY_BOTTLE);
            var player = site.player(ItemStack.EMPTY);
            player.getInventory().setItem(9, plan.copy());
            player.getInventory().setItem(10, new ItemStack(Items.EGG));
            BasicMachineMenu menu = new BasicMachineMenu(1, player.getInventory(), machine);
            assertFalse(menu.getSlot(PLAN_SLOT).mayPlace(new ItemStack(Items.EGG)));
            menu.quickMoveStack(player, PLAN_SLOT + 1);
            menu.quickMoveStack(player, PLAN_SLOT + 2);
            assertTrue(ItemStack.matches(plan, machine.inventory().getStackInSlot(PLAN_SLOT)));
            assertTrue(machine.inventory().getStackInSlot(0).is(Items.EGG));
            menu.quickMoveStack(player, PLAN_SLOT);
            assertTrue(machine.inventory().getStackInSlot(PLAN_SLOT).isEmpty());
        });
    }

    @Test
    void onlySomeSidesTakeElectricity(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            checkSides(site, "boxinator/lv", Set.of(Direction.DOWN));
            checkSides(site, "unboxinator/lv", Set.of(Direction.DOWN));
            checkSides(site, "autocrafter/lv", Set.of(Direction.DOWN, Direction.UP));
        });
    }

    /** A cable that is attached to the machine only finds something on the right sides. */
    private static void checkSides(ElectricSite site, String id, Set<Direction> inputs) {
        BlockPos pos = site.center();
        for (Direction side : Direction.values()) {
            place(site, pos, id);
            assertEquals(inputs.contains(side), site.receiver(pos, side) != null, id + " " + side);
            site.wire(pos.relative(side), "cable_gt01/tin", side, side.getOpposite());
            assertEquals(inputs.contains(side) ? 1 : 0, site.insert(pos.relative(side), side, EnergyType.ELECTRICITY, 32, 1), id + " " + side);
            site.site().level.removeBlock(pos.relative(side), false);
            site.site().level.removeBlock(pos, false);
        }
    }
}
