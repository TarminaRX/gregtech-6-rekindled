package gregtech.tool;

import gregtech.TestPlayers;
import gregtech.block.anvil.AnvilBlock;
import gregtech.block.anvil.AnvilBlockEntity;
import gregtech.machine.MachineBlock;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.burningbox.SolidBurningBoxBlock;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class WrenchTest {
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    @Test
    void theClickedAreaDecidesTheSide(MinecraftServer server) {
        assertEquals(Direction.NORTH, WrenchItem.targetSide(Direction.NORTH, MIDDLE));
        assertEquals(Direction.WEST, WrenchItem.targetSide(Direction.NORTH, new Vec3(0.1, 0.5, 0)));
        assertEquals(Direction.EAST, WrenchItem.targetSide(Direction.NORTH, new Vec3(0.9, 0.5, 0)));
        assertEquals(Direction.UP, WrenchItem.targetSide(Direction.NORTH, new Vec3(0.5, 0.9, 0)));
        assertEquals(Direction.SOUTH, WrenchItem.targetSide(Direction.NORTH, new Vec3(0.1, 0.9, 0)));
        assertEquals(Direction.SOUTH, WrenchItem.targetSide(Direction.UP, new Vec3(0.5, 1, 0.9)));
        assertEquals(Direction.DOWN, WrenchItem.targetSide(Direction.UP, new Vec3(0.9, 1, 0.9)));
        assertEquals(Direction.NORTH, WrenchItem.targetSide(Direction.EAST, new Vec3(1, 0.5, 0.1)));
    }

    @Test
    void turnsMachinesAndKeepsTheirContents(MinecraftServer server) {
        TestSite.on(server, site -> {
            BasicMachineBlockEntity oven = site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            oven.inventory().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
            ServerPlayer player = TestPlayers.holding(site.level, wrench());

            assertEquals(InteractionResult.SUCCESS, use(player, site.center(), Direction.EAST, MIDDLE));
            assertEquals(Direction.EAST, state(site).getValue(MachineBlock.FACING));
            assertEquals(oven, site.level.getBlockEntity(site.center()));
            assertTrue(oven.inventory().getStackInSlot(0).is(Items.COBBLESTONE));
            assertEquals(100, ToolWear.current(player.getMainHandItem()));

            assertEquals(InteractionResult.PASS, use(player, site.center(), Direction.UP, MIDDLE));
            assertEquals(Direction.EAST, state(site).getValue(MachineBlock.FACING));
        });
    }

    @Test
    void leavesRunningMachinesAlone(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, wrench());
            site.place(site.center(), "burning_box/solid/lead", SolidBurningBoxBlockEntity.class);
            site.level.setBlockAndUpdate(site.center(), state(site).setValue(SolidBurningBoxBlock.LIT, true));
            assertEquals(InteractionResult.PASS, use(player, site.center(), Direction.EAST, MIDDLE));
            assertEquals(Direction.NORTH, state(site).getValue(MachineBlock.FACING));

            site.place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            BlockState oven = state(site);
            Turnable block = (Turnable) oven.getBlock();
            assertTrue(block.canTurn(oven.setValue(BasicMachineBlock.ACTIVITY, MachineActivity.RUNNING)));
            assertFalse(block.canTurn(oven.setValue(BasicMachineBlock.ACTIVITY, MachineActivity.ACTIVE)));
        });
    }

    @Test
    void turnsAnvils(MinecraftServer server) {
        TestSite.on(server, site -> {
            AnvilBlockEntity anvil = site.place(site.center(), "anvil/bronze", AnvilBlockEntity.class);
            ServerPlayer player = TestPlayers.holding(site.level, wrench());
            use(player, site.center(), Direction.WEST, MIDDLE);
            assertEquals(Direction.WEST, state(site).getValue(AnvilBlock.FACING));
            assertEquals(anvil, site.level.getBlockEntity(site.center()));
        });
    }

    @Test
    void picksUpMetalMachinesButNotBrickOnes(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack wrench = wrench();
            ItemStack pickaxe = GTTools.PICKAXE.get().create(ToolMaterials.of("Steel", "Wood"));
            site.place(site.center(), "burning_box/solid/lead", SolidBurningBoxBlockEntity.class);
            Item box = state(site).getBlock().asItem();
            assertFalse(pickaxe.isCorrectToolForDrops(state(site)));
            assertFalse(new ItemStack(Items.NETHERITE_PICKAXE).isCorrectToolForDrops(state(site)));

            ServerPlayer player = TestPlayers.holding(site.level, wrench);
            player.gameMode.destroyBlock(site.center());
            assertTrue(state(site).isAir());
            assertEquals(1, player.getInventory().countItem(box));
            assertEquals(50 * 4, ToolWear.current(player.getMainHandItem())); // Its hardness is 4.

            site.place(site.center(), "burning_box/solid/brick", SolidBurningBoxBlockEntity.class);
            assertFalse(wrench.isCorrectToolForDrops(state(site)));
            assertTrue(pickaxe.isCorrectToolForDrops(state(site)));

            site.place(site.center(), "burning_box/solid/tungstensteel", SolidBurningBoxBlockEntity.class);
            assertFalse(wrench.isCorrectToolForDrops(state(site)));
            assertTrue(GTTools.WRENCH.get().create(ToolMaterials.of("Tungstensteel", "Tungstensteel")).isCorrectToolForDrops(state(site)));
        });
    }

    @Test
    void leavesDropsThatDoNotFit(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.HOPPER.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, wrench());
            for (int slot = 1; slot < player.getInventory().items.size(); slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            var dropped = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(site.center()));
            assertEquals(1, dropped.size());
            assertTrue(dropped.getFirst().getItem().is(Items.HOPPER));
        });
    }

    private static BlockState state(TestSite site) {
        return site.level.getBlockState(site.center());
    }

    private static InteractionResult use(ServerPlayer player, BlockPos pos, Direction side, Vec3 where) {
        BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(where), side, pos, false);
        return player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static ItemStack wrench() {
        return GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
    }
}
