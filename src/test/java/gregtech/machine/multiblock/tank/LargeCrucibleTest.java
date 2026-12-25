package gregtech.machine.multiblock.tank;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.crucible.BasinBlockEntity;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.machine.crucible.CrucibleInterior;
import gregtech.machine.crucible.FaucetBlock;
import gregtech.machine.crucible.MoldBlockEntity;
import gregtech.machine.melting.CrucibleProcess;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.multiblock.process.CrucibleSize;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTMultiblocks;
import gregtech.registry.GTTools;
import gregtech.registry.LargeTanks;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class LargeCrucibleTest {
    private static final long UNIT = MaterialUnits.UNIT;
    private static final int STAINLESS_STEEL = 17302;
    private static final int TUNGSTEN = 17304;
    private static final int INVAR = 17307;
    private static final int HAFNIUM = 17312;
    private static final int INGOT = 0b01110_01110_01110_01110_01110;

    @Test
    void allFormAndOnlyTheRightPartsLeadIn(MinecraftServer server) {
        assertEquals(8, LargeTanks.crucibles().size());
        assertEquals("multiblock/large_crucible/tantalum_hafnium_carbide", GTMultiblocks.mains().get(HAFNIUM).getId().getPath());
        MultiblockSite.on(server, site -> {
            for (var block : LargeTanks.crucibles()) {
                site.clear();
                assertTrue(build(site, block.get().definition().id()).isComplete());
            }
            BlockPos side = site.center().east();
            assertEquals(3, site.energy(side, Direction.DOWN).insert(EnergyType.HEAT, 5, 3, false));
            assertEquals(2, site.energy(side, Direction.EAST).insert(EnergyType.COLD, 4, 2, false));
            assertEquals(15 - 8, crucible(site).interior().process().energy());
            assertNull(site.items(side, Direction.EAST));
            assertNull(site.energy(side.above(), Direction.EAST));
            assertNull(site.items(side.above(), Direction.EAST));
            assertNull(site.energy(side.above(2), Direction.EAST));
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 5);
            assertTrue(site.items(side.above(2), Direction.EAST).insertItem(0, iron, false).isEmpty(), "From all sides, not only from above");
            assertEquals(5, site.items(side.above(2), Direction.UP).insertItem(0, iron, false).getCount(), "Only when the last ones have melted");
        });
    }

    /** Burning boxes, items thrown in, strokes of an engine, a faucet and a mold: the whole way to an ingot of steel. */
    @Test
    void makesSteelOnBurningBoxesAndFillsAMold(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos base = site.center().above();
            LargeCrucibleBlockEntity large = site.build(TUNGSTEN, base, Direction.NORTH, LargeCrucibleBlockEntity.class);
            CrucibleProcess process = large.interior().process();
            process.setTemperature(293);
            List<SolidBurningBoxBlockEntity> boxes = new ArrayList<>();
            for (Direction side : Direction.Plane.HORIZONTAL) boxes.add(burningBox(site, base.below().relative(side), side));

            throwIn(site, base, new ItemStack(Items.IRON_INGOT, 64));
            throwIn(site, base, new ItemStack(Items.IRON_INGOT, 36));
            int ticks = 0;
            for (; ticks < 40_000 && process.temperature() < 2100; ticks++) {
                for (SolidBurningBoxBlockEntity box : boxes) {
                    if (box.inventory().getStackInSlot(0).isEmpty()) box.inventory().setStackInSlot(0, new ItemStack(Items.COAL_BLOCK, 16));
                    site.site().tick(1, box);
                }
                site.site().tick(1, large);
                if (ticks == 99) assertEquals(100 * UNIT, process.contents().total(), "One item goes in per tick");
            }
            assertTrue(process.temperature() >= 2100, "Only " + process.temperature() + " K after " + ticks + " ticks");
            // All the heat of the boxes is in the walls and the iron: no more and no less than that takes.
            double weight = process.ownWeight() + process.contents().weight();
            assertEquals((2100 - 293) * (1 + (long) (weight / 100)), ticks * 4 * 128, 60 * (1 + (long) (weight / 100)));
            assertEquals(100 * UNIT, amountOf(large, "WroughtIron"));

            site.energy(base.east(), Direction.EAST).insert(EnergyType.PISTON, 1000, 10, false);
            site.site().tick(1, large);
            assertEquals(10 * UNIT, amountOf(large, "Steel"), "Air and iron, one to one");

            // Wrought iron is still there, so only what is poured first counts.
            process.contents().remove(MaterialCatalog.get().material("WroughtIron"), 90 * UNIT);
            BlockPos faucet = base.above().south(2);
            hang(site, faucet);
            CastSite cast = mold(site, faucet.below(2));
            click(site, faucet, ItemStack.EMPTY, Direction.UP);
            assertEquals(9 * UNIT, amountOf(large, "Steel"));
            cast.cool();
            assertTrue(ItemStack.matches(MaterialItemLookup.stack("ingot", MaterialCatalog.get().material("Steel"), 1), cast.take()));
        });
    }

    @Test
    void metalFlowsThroughMiddlePartsOnly(MinecraftServer server) {
        with(server, STAINLESS_STEEL, (site, large) -> {
            fill(large, "Tin", 100, 1100);
            BlockPos wall = site.center().above().south();
            // Not at the top or bottom.
            for (BlockPos wrong : List.of(wall.above(), wall.below())) {
                hang(site, wrong.south());
                CastSite cast = mold(site, wrong.south().below(3));
                click(site, wrong.south(), ItemStack.EMPTY, Direction.UP);
                assertTrue(cast.isEmpty());
                site.level().removeBlock(wrong.south(), false);
                cast.remove();
            }
            // Through two crossings and a faucet into a basin.
            site.level().setBlockAndUpdate(wall.south(), block("crossing/ceramic").defaultBlockState());
            site.level().setBlockAndUpdate(wall.south(2), block("crossing/ceramic").defaultBlockState());
            hang(site, wall.south(3));
            BasinBlockEntity basin = site.site().place(wall.south(3).below(), "basin/ceramic", BasinBlockEntity.class);
            click(site, wall.south(3), ItemStack.EMPTY, Direction.UP);
            assertEquals("Tin", basin.displayedMaterial().name());
            assertEquals(91 * UNIT, amountOf(large, "Tin"));
            // A mold right next to the wall, clicked in the middle.
            CastSite mold = mold(site, wall.east().east());
            click(site, wall.east().east(), ItemStack.EMPTY, Direction.UP);
            assertFalse(mold.isEmpty());
            assertEquals(90 * UNIT, amountOf(large, "Tin"));

            site.level().removeBlock(site.center().above(2).east(), false);
            mold.remove();
            CastSite next = mold(site, wall.east().east());
            click(site, wall.east().east(), ItemStack.EMPTY, Direction.UP);
            assertTrue(next.isEmpty(), "Nothing comes out while a part is missing");
        });
    }

    @Test
    void aFaucetAboveFillsIt(MinecraftServer server) {
        with(server, STAINLESS_STEEL, (site, large) -> {
            large.interior().process().setTemperature(1100);
            BlockPos small = site.center().above(4).north();
            CrucibleBlockEntity source = site.site().place(small, "crucible/ceramic", CrucibleBlockEntity.class);
            source.process().setTemperature(1100);
            source.process().add(List.of(new MaterialAmount("Tin", 12 * UNIT)), 1100);
            hang(site, small.south());
            click(site, small.south(), ItemStack.EMPTY, Direction.UP);
            assertEquals(12 * UNIT, amountOf(large, "Tin"));
            assertEquals(0, source.process().contents().total());
        });
    }

    @Test
    void withoutAPartItOnlyCoolsDownAndKeepsItsContents(MinecraftServer server) {
        with(server, STAINLESS_STEEL, (site, large) -> {
            fill(large, "Tin", 50, 1100);
            BlockPos hole = site.center().above(2).east();
            site.site().tick(1, large);
            assertTrue(large.isDisplayedComplete());
            site.level().removeBlock(hole, false);
            throwIn(site, site.center(), new ItemStack(Items.IRON_INGOT));
            large.interior().process().addHeat(1_000_000);
            site.site().tick(1, large);
            assertFalse(large.isDisplayedComplete());
            assertEquals(1, site.level().getEntitiesOfClass(ItemEntity.class, new AABB(site.center()).inflate(4)).size());
            assertEquals(1_000_000, large.interior().process().energy(), "Heat waits");
            assertEquals(0, large.interior().fill(MaterialCatalog.get().material("Tin"), UNIT, 1100));
            assertEquals(50 * UNIT, amountOf(large, "Tin"));
            click(site, site.center(), ItemStack.EMPTY, Direction.UP);
            // The clock of the test world decides whether this is one of the ticks that cool.
            boolean cools = site.level().getGameTime() % 10 == 0;
            assertEquals(cools ? 1099 : 1100, large.interior().process().temperature());

            LargeCrucibleBlockEntity loaded = (LargeCrucibleBlockEntity) site.reload(site.center());
            assertEquals(50 * UNIT, amountOf(loaded, "Tin"));
            site.put(hole, 18002);
            assertTrue(loaded.formation().check());
            site.site().tick(1, loaded);
            assertTrue(loaded.interior().process().temperature() > 1100, "Now it warms up");
            assertTrue(loaded.isDisplayedComplete());

            site.level().destroyBlock(site.center(), true);
            assertTrue(site.state(site.center()).isAir(), "No lava, however hot it was");
            LargeCrucibleBlockEntity next = site.main(STAINLESS_STEEL, site.center(), Direction.NORTH, LargeCrucibleBlockEntity.class);
            assertEquals(0, next.interior().process().contents().total());
        });
    }

    @Test
    void meltsDownIntoTwentySevenBlocksOfLava(MinecraftServer server) {
        with(server, INVAR, (site, large) -> {
            CrucibleProcess process = large.interior().process();
            assertEquals(CrucibleSize.LARGE.maximumTemperature(MaterialCatalog.get().material("Invar").meltingPoint()), process.maximumTemperature());
            process.setTemperature(process.maximumTemperature());
            site.site().tick(1, large);
            assertTrue(large.isDisplayedOverheating());
            process.setTemperature(process.maximumTemperature() + 1);
            site.site().tick(1, large);
            BlockPos.betweenClosed(site.center().offset(-1, 0, -1), site.center().offset(1, 2, 1))
                    .forEach(pos -> assertTrue(site.state(pos).is(Blocks.LAVA), pos.toString()));
        });
    }

    @Test
    void acidOnlyTakesTheMainBlock(MinecraftServer server) {
        String acid = MaterialCatalog.get().materials().stream()
                .filter(material -> material.hasTag(MaterialTags.ACID) && material.boilingPoint() > 320 && material.density() > 0.01).findFirst().orElseThrow().name();
        for (int number : new int[] {STAINLESS_STEEL, INVAR}) {
            with(server, number, (site, large) -> {
                large.interior().process().add(List.of(new MaterialAmount(acid, UNIT)), 293);
                site.site().tick(1, large);
                assertEquals(number == INVAR, site.state(site.center()).isAir());
                MultiblockSite.forEachPart(number, site.center(), Direction.NORTH, (pos, part) -> assertFalse(site.state(pos).isAir()));
            });
        }
    }

    @Test
    void boilingMetalHurtsFromFurtherAway(MinecraftServer server) {
        with(server, HAFNIUM, (site, large) -> {
            var pig = EntityType.PIG.create(site.level());
            pig.setPos(Vec3.atBottomCenterOf(site.center().east(5)));
            site.level().addFreshEntity(pig);
            long boiling = MaterialCatalog.get().material("Zinc").boilingPoint();
            fill(large, "Zinc", 5, boiling - 1);
            large.interior().process().setTemperature(boiling);
            site.site().tick(1, large);
            assertEquals(0, amountOf(large, "Zinc"));
            assertFalse(pig.isAlive());
        });
    }

    @Test
    void creaturesOnAnyPartBurnAndMelt(MinecraftServer server) {
        with(server, STAINLESS_STEEL, (site, large) -> {
            large.interior().process().setTemperature(1400);
            for (BlockPos pos : List.of(site.center(), site.center().above(2).west())) {
                long before = large.interior().process().contents().total();
                var zombie = EntityType.ZOMBIE.create(site.level());
                zombie.setHealth(1);
                site.state(pos).getBlock().stepOn(site.level(), pos, site.state(pos), zombie);
                assertFalse(zombie.isAlive());
                assertTrue(large.interior().process().contents().total() > before);
            }
        });
    }

    @Test
    void handsShovelsAndInstruments(MinecraftServer server) {
        with(server, STAINLESS_STEEL, (site, large) -> {
            large.interior().process().add(List.of(new MaterialAmount("Bronze", 2 * UNIT)), 293);
            ItemStack scrap = MaterialItemLookup.stack("scrapGt", MaterialCatalog.get().material("Bronze"), 1);
            ServerPlayer player = click(site, site.center(), ItemStack.EMPTY, Direction.UP);
            assertTrue(ItemStack.matches(scrap, player.getMainHandItem()));
            // A shovel also reaches in from the top of a wall.
            ItemStack shovel = GTTools.SHOVEL.get().create(ToolMaterials.of("Bronze", "Wood"));
            player = click(site, site.center().above(2).east(), shovel, Direction.UP);
            assertEquals(17, player.getInventory().countItem(scrap.getItem()));
            assertEquals(0, large.interior().process().contents().total());
            click(site, site.center().east(), GTTools.THERMOMETER.toStack(), Direction.EAST);
            assertEquals(List.of(Component.translatable("message.gregtech.temperature", 293).getString()), site.messages());

            site.site().tick(1, large); // The first click on what is left would only clear that away.
            click(site, site.center(), new ItemStack(Items.WATER_BUCKET), Direction.UP);
            assertTrue(amountOf(large, "Water") > 0);
        });
    }

    @Test
    void clientsLearnWhatTheySee(MinecraftServer server) {
        with(server, STAINLESS_STEEL, (site, large) -> {
            fill(large, "Tin", 216, 1000);
            site.site().tick(1, large);
            LargeCrucibleBlockEntity client = new LargeCrucibleBlockEntity(large.getBlockPos(), large.getBlockState());
            client.handleUpdateTag(large.getUpdateTag(site.level().registryAccess()), site.level().registryAccess());
            assertTrue(client.isDisplayedComplete());
            assertFalse(client.isDisplayedOverheating());
            assertEquals("Tin", client.interior().displayedMaterial().name());
            assertEquals(1 + CrucibleInterior.LEVELS / 2, client.interior().displayedLevel());
            assertNotNull(large.getUpdatePacket());
        });
    }

    /** Amounts are large numbers. A full large crucible must not leave the range of a long. */
    @Test
    void everyMaterialCanMeltInAFullOne(MinecraftServer server) {
        var walls = MaterialCatalog.get().material("Tungsten");
        for (var material : MaterialCatalog.get().materials()) {
            CrucibleProcess process = new CrucibleProcess(CrucibleSize.LARGE, walls, true);
            process.setTemperature(material.meltingPoint() + 1);
            assertTrue(process.add(List.of(new MaterialAmount(material.name(), CrucibleSize.LARGE.capacity())), material.meltingPoint() - 1), material.name());
            assertFalse(process.add(List.of(new MaterialAmount(material.name(), 1 + CrucibleSize.LARGE.capacity())), 293));
        }
    }

    private static void with(MinecraftServer server, int number, BiConsumer<MultiblockSite, LargeCrucibleBlockEntity> test) {
        MultiblockSite.on(server, site -> {
            LargeCrucibleBlockEntity large = build(site, number);
            large.interior().process().setTemperature(293);
            test.accept(site, large);
        });
    }

    private static LargeCrucibleBlockEntity build(MultiblockSite site, int number) {
        return site.build(number, site.center(), Direction.NORTH, LargeCrucibleBlockEntity.class);
    }

    private static LargeCrucibleBlockEntity crucible(MultiblockSite site) {
        return (LargeCrucibleBlockEntity) site.level().getBlockEntity(site.center());
    }

    private static void fill(LargeCrucibleBlockEntity large, String metal, int units, long temperature) {
        large.interior().process().setTemperature(temperature);
        assertTrue(large.interior().process().add(List.of(new MaterialAmount(metal, units * UNIT)), temperature));
        large.interior().process().load(0, temperature, temperature);
    }

    private static long amountOf(LargeCrucibleBlockEntity large, String material) {
        return large.interior().process().contents().amountOf(MaterialCatalog.get().material(material));
    }

    private static void throwIn(MultiblockSite site, BlockPos main, ItemStack stack) {
        site.level().addFreshEntity(new ItemEntity(site.level(), main.getX() + 0.5, main.getY() + 1.5, main.getZ() + 0.5, stack, 0, 0, 0));
    }

    private static SolidBurningBoxBlockEntity burningBox(MultiblockSite site, BlockPos pos, Direction front) {
        SolidBurningBoxBlockEntity box = site.site().place(pos, "burning_box/solid/tungsten", SolidBurningBoxBlockEntity.class);
        site.level().setBlockAndUpdate(pos, box.getBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front));
        box.inventory().setStackInSlot(0, new ItemStack(Items.COAL_BLOCK, 16));
        ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
        lighter.useOn(new UseOnContext(site.level(), null, InteractionHand.MAIN_HAND, lighter, new BlockHitResult(Vec3.atCenterOf(pos), front, pos, false)));
        site.site().tick(1, box);
        assertTrue(box.storedEnergy() > 0, "It burns");
        return box;
    }

    /** Behind the wall in the north. */
    private static void hang(MultiblockSite site, BlockPos pos) {
        BlockState faucet = block("faucet/ceramic").defaultBlockState().setValue(FaucetBlock.FACING, Direction.NORTH);
        site.level().setBlockAndUpdate(pos, faucet);
    }

    private static CastSite mold(MultiblockSite site, BlockPos pos) {
        var mold = site.site().place(pos, "mold/ceramic", MoldBlockEntity.class);
        ServerPlayer player = site.player(ItemStack.EMPTY);
        // An ingot, carved like a player would.
        ItemStack chisel = GTTools.CHISEL.get().create(ToolMaterials.of("Steel", "Wood"));
        player.setItemInHand(InteractionHand.MAIN_HAND, chisel);
        for (int square = 0; square < 25; square++) {
            if ((INGOT >> square & 1) == 0) continue;
            Vec3 where = Vec3.atLowerCornerOf(pos).add(2 / 16.0 + (square / 5 + 0.5) * 12 / 80.0, 0.2, 2 / 16.0 + (square % 5 + 0.5) * 12 / 80.0);
            chisel.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(where, Direction.UP, pos, false)));
        }
        assertEquals(INGOT, mold.shape());
        return new CastSite(site, pos, mold);
    }

    private record CastSite(MultiblockSite site, BlockPos pos, MoldBlockEntity mold) {
        boolean isEmpty() {
            return mold.displayedMaterial() == null;
        }

        void cool() {
            site.site().tick(200, mold);
        }

        ItemStack take() {
            return click(site, pos, ItemStack.EMPTY, Direction.UP).getMainHandItem();
        }

        void remove() {
            site.level().removeBlock(pos, false);
        }
    }

    private static ServerPlayer click(MultiblockSite site, BlockPos pos, ItemStack held, Direction face) {
        site.messages().clear();
        ServerPlayer player = site.player(held);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
        player.gameMode.useItemOn(player, site.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        return player;
    }

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.get(GregTech.id(path));
    }
}
