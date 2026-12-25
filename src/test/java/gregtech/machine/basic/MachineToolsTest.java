package gregtech.machine.basic;

import gregtech.TestPlayers;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.TestSite;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Screwdriver, monkey wrench, soft hammer and magnifying glass on a basic machine, with the original's messages. A steel
 * oven facing north pulls from the east and pushes to the west.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class MachineToolsTest {
    private static final int INPUT = 0;
    private static final int OUTPUT = 1;
    private static final String SEPARATOR = "========================================";

    private record Click(InteractionResult result, List<String> messages, long wear) {}

    private static Click click(TestSite site, ItemStack tool, Direction side) {
        List<String> messages = new ArrayList<>();
        ServerPlayer player = TestPlayers.holding(site.level, tool, messages::add);
        BlockPos pos = site.center();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), side, pos, false);
        InteractionResult result = tool.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        return new Click(result, messages, ToolWear.current(player.getMainHandItem()));
    }

    private static ItemStack screwdriver() {
        return GTTools.SCREWDRIVER.get().create(ToolMaterials.of("Steel", "Wood"));
    }

    private static ItemStack monkeyWrench() {
        return GTTools.MONKEY_WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
    }

    private static ItemStack glass() {
        return GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Glass", "Wood"));
    }

    @Test
    void screwdriverGoesThroughTheModes(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            ItemStack screwdriver = screwdriver();
            Click first = click(site, screwdriver, Direction.NORTH);
            assertEquals(InteractionResult.SUCCESS, first.result());
            assertEquals(List.of(SEPARATOR, "Only produce when Output is completely empty", "Accept Input on all Input Slots"), first.messages());
            assertEquals(100, first.wear());
            assertEquals(List.of(SEPARATOR, "Produce whenever there is space", "Only accept Input on empty Input Slots"),
                    click(site, screwdriver, Direction.NORTH).messages());
            assertEquals(List.of(SEPARATOR, "Only produce when Output is completely empty", "Only accept Input on empty Input Slots"),
                    click(site, screwdriver, Direction.NORTH).messages());
            assertEquals(List.of(SEPARATOR, "Produce whenever there is space", "Accept Input on all Input Slots"),
                    click(site, screwdriver, Direction.NORTH).messages());
        });
    }

    @Test
    void monkeyWrenchSwitchesAutomationOnItsSide(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            ItemStack wrench = monkeyWrench();
            Click input = click(site, wrench, Direction.EAST);
            assertEquals(List.of("Auto Item Input Disabled"), input.messages());
            assertEquals(100, input.wear());
            assertEquals(List.of("Auto Item Output Disabled"), click(site, wrench, Direction.WEST).messages());
            Click front = click(site, wrench, Direction.NORTH);
            assertEquals(InteractionResult.PASS, front.result());
            assertEquals(200, front.wear());
            assertEquals(List.of("Auto Item Input Enabled"), click(site, wrench, Direction.EAST).messages());
        });
    }

    @Test
    void magnifyingGlassReadsWhatWasSwitched(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            Click untouched = click(site, glass(), Direction.NORTH);
            assertEquals(List.of("Produce whenever there is space", "Accept Input on all Input Slots",
                    "Auto Item Input Enabled", "Auto Item Output Enabled"), untouched.messages());
            assertEquals(1, untouched.wear());

            click(site, screwdriver(), Direction.NORTH);
            click(site, screwdriver(), Direction.NORTH);
            click(site, monkeyWrench(), Direction.WEST);
            List<String> expected = List.of("Produce whenever there is space", "Only accept Input on empty Input Slots",
                    "Auto Item Input Enabled", "Auto Item Output Disabled");
            assertEquals(expected, click(site, glass(), Direction.NORTH).messages());

            // And after saving and loading.
            CompoundTag saved = oven.saveWithoutMetadata(site.level.registryAccess());
            BasicMachineBlockEntity loaded = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            loaded.loadWithComponents(saved, site.level.registryAccess());
            assertEquals(expected, click(site, glass(), Direction.NORTH).messages());
        });
    }

    @Test
    void waitingForEmptyOutputsKeepsItFromStarting(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            click(site, screwdriver(), Direction.NORTH);
            // It would throw the output out into the world.
            click(site, monkeyWrench(), Direction.WEST);
            oven.inventory().setStackInSlot(INPUT, new ItemStack(Items.COBBLESTONE));
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.STONE));
            heat(site, oven, 200);
            assertEquals(1, oven.inventory().getStackInSlot(INPUT).getCount());
            assertFalse(oven.process().hasJob());

            oven.inventory().setStackInSlot(OUTPUT, ItemStack.EMPTY);
            heat(site, oven, 200);
            assertTrue(oven.inventory().getStackInSlot(INPUT).isEmpty());
            assertEquals(1, oven.inventory().getStackInSlot(OUTPUT).getCount());
        });
    }

    @Test
    void fillingEmptyInputsOnlyRefusesMoreOfTheSame(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            oven.inventory().setStackInSlot(INPUT, new ItemStack(Items.COBBLESTONE));
            IItemHandler fromTheSide = oven.automationAccess(Direction.EAST);
            assertTrue(fromTheSide.insertItem(INPUT, new ItemStack(Items.COBBLESTONE), true).isEmpty());

            click(site, screwdriver(), Direction.NORTH);
            click(site, screwdriver(), Direction.NORTH);
            fromTheSide = oven.automationAccess(Direction.EAST);
            assertEquals(1, fromTheSide.insertItem(INPUT, new ItemStack(Items.COBBLESTONE), true).getCount());
            oven.inventory().setStackInSlot(INPUT, ItemStack.EMPTY);
            assertTrue(fromTheSide.insertItem(INPUT, new ItemStack(Items.COBBLESTONE), true).isEmpty());
        });
    }

    @Test
    void disabledOutputPushesNothing(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            site.level.setBlockAndUpdate(site.center().west(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            click(site, monkeyWrench(), Direction.WEST);
            oven.inventory().setStackInSlot(OUTPUT, new ItemStack(Items.STONE));
            heat(site, oven, 60);
            assertEquals(1, oven.inventory().getStackInSlot(OUTPUT).getCount());

            click(site, monkeyWrench(), Direction.WEST);
            heat(site, oven, 60);
            assertTrue(oven.inventory().getStackInSlot(OUTPUT).isEmpty());
        });
    }

    /** As in the original, a soft hammer throws away the job together with the inputs it has used up. */
    @Test
    void softHammerThrowsAwayTheJob(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            oven.inventory().setStackInSlot(INPUT, new ItemStack(Items.COBBLESTONE));
            heat(site, oven, 3);
            assertTrue(oven.process().hasJob());
            assertTrue(oven.inventory().getStackInSlot(INPUT).isEmpty());

            Click hammer = click(site, GTTools.SOFT_HAMMER.get().create(ToolMaterials.of("Rubber", "Wood")), Direction.NORTH);
            assertEquals(InteractionResult.SUCCESS, hammer.result());
            assertEquals(100, hammer.wear());
            assertFalse(oven.process().hasJob());
            heat(site, oven, 400);
            assertTrue(oven.inventory().getStackInSlot(OUTPUT).isEmpty());
        });
    }

    private static void heat(TestSite site, BasicMachineBlockEntity oven, int ticks) {
        EnergyReceiver heat = oven.energyReceiver(Direction.DOWN);
        for (int i = 0; i < ticks; i++) {
            heat.insert(EnergyType.HEAT, 32, 1, false);
            site.tick(1, oven);
        }
    }
}
