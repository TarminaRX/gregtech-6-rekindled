package gregtech.machine.button;

import gregtech.machine.sensor.SensorSite;
import gregtech.registry.GTSensors;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class AdvancedButtonTest {
    private static final Direction FRONT = Direction.NORTH;

    private static AdvancedButtonBlockEntity button(SensorSite site) {
        site.site.level.setBlockAndUpdate(site.site.center(), GTSensors.BUTTON.get().defaultBlockState().setValue(AdvancedButtonBlock.FACING, FRONT));
        return (AdvancedButtonBlockEntity) site.site.level.getBlockEntity(site.site.center());
    }

    private static void use(SensorSite site, MaterialToolItem tool, boolean isSneaking) {
        String head = tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : tool == GTTools.MAGNIFYING_GLASS.get() ? "Glass" : "Steel";
        var player = site.player(tool.create(ToolMaterials.of(head, "Steel")));
        player.setShiftKeyDown(isSneaking);
        site.messages.clear();
        assertTrue(site.use(player, site.site.center(), FRONT).consumesAction(), tool.toString());
    }

    private static boolean press(SensorSite site) {
        return site.use(site.player(ItemStack.EMPTY), site.site.center(), FRONT).consumesAction();
    }

    private static int signal(SensorSite site, Direction direction) {
        return site.site.level.getSignal(site.site.center(), direction);
    }

    @Test
    void aButtonComesOutAgain(MinecraftServer server) {
        SensorSite.on(server, site -> {
            AdvancedButtonBlockEntity button = button(site);
            assertTrue(press(site));
            for (Direction side : Direction.values()) assertEquals(15, signal(site, side));
            assertEquals(15, site.site.level.getDirectSignal(site.site.center(), FRONT));
            assertEquals(0, site.site.level.getDirectSignal(site.site.center(), FRONT.getOpposite()));
            assertTrue(button.getBlockState().getValue(AdvancedButtonBlock.LIT));
            site.site.tick(20, button);
            assertEquals(15, signal(site, FRONT));
            site.site.tick(1, button);
            assertEquals(0, signal(site, FRONT));
            assertFalse(button.getBlockState().getValue(AdvancedButtonBlock.LIT));
        });
    }

    @Test
    void aSwitchStaysAndALampOnlyShines(MinecraftServer server) {
        SensorSite.on(server, site -> {
            AdvancedButtonBlockEntity button = button(site);
            use(site, GTTools.MONKEY_WRENCH.get(), false);
            assertTrue(button.settings().isSwitch());
            press(site);
            site.site.tick(100, button);
            assertEquals(15, signal(site, FRONT));
            assertTrue(GTSensors.BUTTON.get().activateRemotely(site.site.level, site.site.center()));
            assertEquals(0, signal(site, FRONT));

            use(site, GTTools.MONKEY_WRENCH.get(), true);
            assertEquals(20, button.settings().length());
            use(site, GTTools.MONKEY_WRENCH.get(), true);
            assertTrue(button.settings().isLamp());
            assertFalse(press(site));
            site.site.level.setBlockAndUpdate(site.site.center().south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            site.site.tick(1, button);
            assertTrue(button.getBlockState().getValue(AdvancedButtonBlock.LIT));
            assertEquals(0, signal(site, FRONT), "It gives no signal");
            site.site.level.removeBlock(site.site.center().south(), false);
            site.site.tick(1, button);
            assertFalse(button.getBlockState().getValue(AdvancedButtonBlock.LIT));
        });
    }

    @Test
    void toolsChangeEverythingAndTheItemKeepsIt(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            AdvancedButtonBlockEntity button = button(site);
            use(site, GTTools.CHISEL.get(), true);
            use(site, GTTools.CHISEL.get(), false);
            assertEquals(new ButtonDesign(1, 1), ButtonDesign.of(button.settings().design()));
            assertEquals(2, button.getBlockState().getValue(AdvancedButtonBlock.DESIGN));
            use(site, GTTools.SCREWDRIVER.get(), true);
            use(site, GTTools.SCREWDRIVER.get(), false);
            assertEquals(41, button.settings().length());
            use(site, GTTools.WIRE_CUTTER.get(), false);
            assertEquals(1, button.settings().strength(), "After 15 comes 1");
            use(site, GTTools.WIRE_CUTTER.get(), true);
            use(site, GTTools.WIRE_CUTTER.get(), true);
            assertEquals(14, button.settings().strength());
            use(site, GTTools.SOFT_HAMMER.get(), false);
            assertEquals(14, signal(site, FRONT), "It gives a signal until somebody presses it");
            press(site);
            assertEquals(0, signal(site, FRONT));
            site.site.tick(42, button);
            assertEquals(14, signal(site, FRONT));
            use(site, GTTools.SOFT_HAMMER.get(), true);
            assertTrue(button.settings().glowsUnpressed());
            use(site, GTTools.MAGNIFYING_GLASS.get(), false);
            assertEquals(5, site.messages.size());
            use(site, GTTools.WRENCH.get(), false);
            assertEquals(FRONT, site.site.level.getBlockState(pos).getValue(AdvancedButtonBlock.FACING));

            ButtonSettings settings = button.settings();
            var dropped = site.site.itemsDroppedBy(() -> site.site.level.destroyBlock(pos, true));
            assertEquals(1, dropped.size());
            ItemStack item = dropped.getFirst().getItem();
            assertEquals(settings, item.get(GTSensors.BUTTON_SETTINGS));
            var player = site.player(item);
            site.site.level.setBlockAndUpdate(pos.south(), Blocks.STONE.defaultBlockState());
            var context = new BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, item,
                    new BlockHitResult(Vec3.atCenterOf(pos.south()), FRONT, pos.south(), false));
            var placed = GTSensors.BUTTON.get().getStateForPlacement(context);
            assertEquals(FRONT, placed.getValue(AdvancedButtonBlock.FACING));
            assertEquals(2, placed.getValue(AdvancedButtonBlock.DESIGN));

            button(site);
            dropped = site.site.itemsDroppedBy(() -> site.site.level.destroyBlock(pos, true));
            assertNull(dropped.getFirst().getItem().get(GTSensors.BUTTON_SETTINGS), "It stacks with new ones");
        });
    }

    @Test
    void designsAreInOrder() {
        assertEquals(94, ButtonDesign.count());
        for (int index = 0; index < ButtonDesign.count(); index++) assertEquals(index, ButtonDesign.of(index).index());
        assertEquals(new ButtonDesign(6, 0), new ButtonDesign(6, 21).next());
        assertEquals(new ButtonDesign(0, 0), new ButtonDesign(6, 21).nextGroup());
    }
}
