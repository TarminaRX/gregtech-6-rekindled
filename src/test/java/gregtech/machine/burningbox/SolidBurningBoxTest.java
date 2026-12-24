package gregtech.machine.burningbox;

import gregtech.machine.GTItemAbilities;
import gregtech.machine.TestSite;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTMachines;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class SolidBurningBoxTest {
    private static final String BRICK = "burning_box/solid/brick";

    @Test
    void everyBoxHasTheExportedValues(MinecraftServer server) {
        assertEquals(27, GTMachines.solidBurningBoxes().size());
        SolidBurningBoxBlock brick = GTMachines.solidBurningBoxes().getFirst().get();
        assertEquals(16, brick.rate());
        assertEquals(2_500, brick.efficiency());
        assertEquals(6, brick.defaultBlockState().getExplosionResistance(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, null));
        assertEquals(6, brick.defaultDestroyTime());
    }

    @Test
    void burnsCoalWithTheTimingOfTheOriginal(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = burningBoxWith(site, new ItemStack(Items.COAL, 1));
            site.tick(1, box);
            assertEquals(10_000, box.storedEnergy());
            assertTrue(box.inventory().getStackInSlot(0).isEmpty());
            // Ashes only fall down when the box looks for new fuel, below twice its rate.
            site.tick(623, box);
            assertEquals(32, box.storedEnergy());
            assertTrue(ashes(box).isEmpty());
            site.tick(1, box);
            assertEquals(16, box.storedEnergy());
            assertTrue(ashes(box).is(smallDust("DarkAshes").getItem()));
            assertEquals(1, ashes(box).getCount());
            assertTrue(box.isLit());
            site.tick(1, box);
            assertEquals(0, box.storedEnergy());
            assertFalse(box.isLit());
        });
    }

    @Test
    void goesOutWithoutFuelAndWithoutAir(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity empty = burningBoxWith(site, ItemStack.EMPTY);
            site.tick(1, empty);
            assertFalse(empty.isLit());

            SolidBurningBoxBlockEntity covered = burningBoxWith(site, new ItemStack(Items.COAL));
            site.level.setBlockAndUpdate(site.center().north(), Blocks.STONE.defaultBlockState());
            site.tick(1, covered);
            assertFalse(covered.isLit());
            assertEquals(1, covered.inventory().getStackInSlot(0).getCount());
        });
    }

    @Test
    void ashesDependOnTheFuel(MinecraftServer server) {
        TestSite.on(server, site -> {
            // A log is 8 wood and 1 bark, and each unit leaves a ninth.
            assertResidue(Items.OAK_LOG, "dust", "Ashes", 1);
            assertResidue(Items.OAK_PLANKS, "dustTiny", "Ashes", 1);
            assertResidue(Items.STICK, "dustDiv72", "Ashes", 4);
            assertResidue(Items.CHARCOAL, "dustSmall", "Ashes", 1);
            assertTrue(SolidFuel.of(new ItemStack(Items.WHITE_WOOL)).orElseThrow().residue().isEmpty());
            assertTrue(SolidFuel.of(new ItemStack(Items.LAVA_BUCKET)).isEmpty());
            assertTrue(SolidFuel.of(new ItemStack(Items.DIRT)).isEmpty());
        });
    }

    @Test
    void fullAshSlotStopsTheNextFuel(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = burningBoxWith(site, new ItemStack(Items.COAL, 2));
            box.inventory().setStackInSlot(1, new ItemStack(Items.DIRT));
            site.tick(627, box);
            assertFalse(box.isLit());
            assertEquals(1, box.inventory().getStackInSlot(0).getCount());
        });
    }

    @Test
    void lightsThingsInFrontWhenItRefuels(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = burningBoxWith(site, new ItemStack(Items.COAL));
            BlockPos front = site.center().north();
            site.level.setBlockAndUpdate(front.north(2), Blocks.OAK_PLANKS.defaultBlockState());
            site.tick(1, box);
            assertTrue(site.level.getBlockState(front.north()).is(Blocks.FIRE));
            assertTrue(site.level.getBlockState(front.south(3)).isAir());
        });
    }

    @Test
    void fireInFrontLightsIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = site.place(site.center(), BRICK, SolidBurningBoxBlockEntity.class);
            box.inventory().setStackInSlot(0, new ItemStack(Items.COAL));
            site.tick(5_000, box);
            assertFalse(box.isLit());
            site.level.setBlockAndUpdate(site.center().north().below(), Blocks.NETHERRACK.defaultBlockState());
            site.level.setBlockAndUpdate(site.center().north(), Blocks.FIRE.defaultBlockState());
            int ticks = 0;
            while (!box.isLit() && ticks++ < 10_000) site.tick(1, box);
            assertTrue(box.isLit(), "a chance of 1 in 200 per tick should have worked by now");
        });
    }

    @Test
    void playersUseItsFrontWithoutAScreen(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = site.place(site.center(), BRICK, SolidBurningBoxBlockEntity.class);
            Player player = FakePlayerFactory.getMinecraft(site.level);
            hold(player, new ItemStack(Items.COAL, 10));
            click(site, player, Direction.EAST);
            assertEquals(10, player.getMainHandItem().getCount());
            click(site, player, Direction.NORTH);
            assertTrue(player.getMainHandItem().isEmpty());
            assertEquals(10, box.inventory().getStackInSlot(0).getCount());
            hold(player, new ItemStack(Items.COAL, 60));
            click(site, player, Direction.NORTH);
            assertEquals(64, box.inventory().getStackInSlot(0).getCount());
            assertEquals(6, player.getMainHandItem().getCount());

            hold(player, ItemStack.EMPTY);
            box.inventory().setStackInSlot(1, smallDust("DarkAshes"));
            click(site, player, Direction.NORTH);
            assertTrue(player.getMainHandItem().is(smallDust("DarkAshes").getItem()));
            hold(player, ItemStack.EMPTY);
            click(site, player, Direction.NORTH);
            assertEquals(64, player.getMainHandItem().getCount());
            hold(player, ItemStack.EMPTY);
        });
    }

    @Test
    void lightersWorkOnTheFrontOnly(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = site.place(site.center(), BRICK, SolidBurningBoxBlockEntity.class);
            assertFalse(litAfterUsing(site, box, Direction.EAST));
            assertTrue(litAfterUsing(site, box, Direction.NORTH));
            UseOnContext withoutTool = context(site, new ItemStack(Items.STICK), Direction.NORTH);
            assertNull(box.getBlockState().getToolModifiedState(withoutTool, GTItemAbilities.EXTINGUISH, true));
        });
    }

    @Test
    void isSixteenTimesHarderToBreakWhileBurning(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = site.place(site.center(), BRICK, SolidBurningBoxBlockEntity.class);
            Player player = FakePlayerFactory.getMinecraft(site.level);
            float cold = box.getBlockState().getDestroyProgress(player, site.level, site.center());
            light(site);
            float burning = box.getBlockState().getDestroyProgress(player, site.level, site.center());
            assertEquals(cold / 16, burning, 1e-9);
        });
    }

    @Test
    void hurtsWhoeverStandsOnItWhileBurning(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = site.place(site.center(), BRICK, SolidBurningBoxBlockEntity.class);
            LivingEntity cow = EntityType.COW.create(site.level);
            box.getBlockState().entityInside(site.level, site.center(), cow);
            assertEquals(10, cow.getHealth());
            light(site);
            box.getBlockState().entityInside(site.level, site.center(), cow);
            assertEquals(8.4F, cow.getHealth(), 1e-5F); // a tenth of the 16 heat per tick
            LivingEntity blaze = EntityType.BLAZE.create(site.level);
            box.getBlockState().entityInside(site.level, site.center(), blaze);
            assertEquals(blaze.getMaxHealth(), blaze.getHealth());
        });
    }

    @Test
    void automationUsesEverySideButTheFront(MinecraftServer server) {
        TestSite.on(server, site -> {
            SolidBurningBoxBlockEntity box = site.place(site.center(), BRICK, SolidBurningBoxBlockEntity.class);
            assertNull(automation(site, Direction.NORTH));
            IItemHandler side = automation(site, Direction.EAST);
            assertEquals(1, side.insertItem(0, new ItemStack(Items.DIRT), false).getCount());
            assertEquals(1, side.insertItem(1, new ItemStack(Items.COAL), false).getCount());
            assertTrue(side.insertItem(0, new ItemStack(Items.COAL), false).isEmpty());
            assertTrue(side.extractItem(0, 1, false).isEmpty());
            box.inventory().setStackInSlot(1, smallDust("Ashes"));
            assertEquals(1, side.extractItem(1, 1, false).getCount());

            // A vanilla hopper on top.
            HopperBlockEntity hopper = placeHopper(site);
            hopper.setItem(0, new ItemStack(Items.COAL, 1));
            for (int i = 0; i < 20; i++) {
                HopperBlockEntity.pushItemsTick(site.level, hopper.getBlockPos(), hopper.getBlockState(), hopper);
            }
            assertEquals(2, box.inventory().getStackInSlot(0).getCount());
        });
    }

    private static HopperBlockEntity placeHopper(TestSite site) {
        site.level.setBlockAndUpdate(site.center().above(), Blocks.HOPPER.defaultBlockState());
        return (HopperBlockEntity) site.level.getBlockEntity(site.center().above());
    }

    private static SolidBurningBoxBlockEntity burningBoxWith(TestSite site, ItemStack fuel) {
        site.level.removeBlock(site.center(), false);
        SolidBurningBoxBlockEntity box = site.place(site.center(), BRICK, SolidBurningBoxBlockEntity.class);
        box.inventory().setStackInSlot(0, fuel);
        light(site);
        return box;
    }

    private static void light(TestSite site) {
        assertTrue(new ItemStack(Items.FLINT_AND_STEEL)
                .useOn(context(site, new ItemStack(Items.FLINT_AND_STEEL), Direction.NORTH)).consumesAction());
    }

    private static boolean litAfterUsing(TestSite site, SolidBurningBoxBlockEntity box, Direction side) {
        ItemStack fireCharge = new ItemStack(Items.FIRE_CHARGE);
        fireCharge.useOn(context(site, fireCharge, side));
        return box.isLit();
    }

    private static UseOnContext context(TestSite site, ItemStack tool, Direction side) {
        return new UseOnContext(site.level, null, InteractionHand.MAIN_HAND, tool, hit(site, side));
    }

    private static BlockHitResult hit(TestSite site, Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(site.center()), side, site.center(), false);
    }

    private static void hold(Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /** What the server does when a player clicks a block. */
    private static void click(TestSite site, Player player, Direction side) {
        var state = site.level.getBlockState(site.center());
        var result = state.useItemOn(player.getMainHandItem(), site.level, player, InteractionHand.MAIN_HAND, hit(site, side));
        if (!result.consumesAction()) state.useWithoutItem(site.level, player, hit(site, side));
    }

    private static IItemHandler automation(TestSite site, Direction side) {
        return site.level.getCapability(Capabilities.ItemHandler.BLOCK, site.center(), side);
    }

    private static ItemStack ashes(SolidBurningBoxBlockEntity box) {
        return box.inventory().getStackInSlot(1);
    }

    private static ItemStack smallDust(String material) {
        Material found = MaterialCatalog.get().material(material);
        return MaterialItemLookup.stack("dustSmall", found, 1);
    }

    private static void assertResidue(Item fuel, String form, String material, int count) {
        ItemStack residue = SolidFuel.of(new ItemStack(fuel)).orElseThrow().residue();
        ItemStack expected = MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
        assertTrue(ItemStack.matches(expected, residue), () -> fuel + " left " + residue);
    }
}
