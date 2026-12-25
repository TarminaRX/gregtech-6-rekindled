package gregtech.machine.multiblock.special;

import com.google.gson.JsonElement;
import gregtech.GregTech;
import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.energy.EnergyType;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.BedrockOres;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A bedrock drill at the bottom of the world. Ores in stone stand in for those in bedrock, which do not exist yet. */
@ExtendWith(EphemeralTestServerProvider.class)
class BedrockDrillTest {
    private static final int DRILL = 17999;
    private static final int BOTTOM = -64;
    private static final int SITE_HEIGHT = 200;
    /** Enough for one piece. */
    private static final int PACKETS = 16;

    private static void test(MinecraftServer server, Consumer<MultiblockSite> test) {
        SpecialSite.on(server, new BlockPos(-4, BOTTOM - SITE_HEIGHT, -4), new BlockPos(4, BOTTOM - SITE_HEIGHT + 12, 4), site -> {
            assertEquals(BOTTOM, site.level().getMinBuildHeight());
            test.accept(site);
        });
    }

    private static BlockPos main(MultiblockSite site) {
        return site.center().atY(BOTTOM + 5);
    }

    private static void layFloor(MultiblockSite site, BlockPos main, Block block) {
        BlockPos.betweenClosed(main.offset(-1, -5, -1), main.offset(1, -5, 1))
                .forEach(pos -> site.level().setBlockAndUpdate(pos, block.defaultBlockState()));
    }

    private static BedrockDrillBlockEntity build(MultiblockSite site, Block floor) {
        layFloor(site, main(site), floor);
        return site.build(DRILL, main(site), Direction.UP, BedrockDrillBlockEntity.class);
    }

    private static Block ore(OreKind kind, String material) {
        return GTOreBlocks.all().get(OreBlockTypes.get("stone", kind)).get(MaterialCatalog.get().material(material)).get();
    }

    private static long turn(MultiblockSite site, long speed, long packets) {
        return site.energy(main(site).offset(0, -1, 1), Direction.SOUTH).insert(EnergyType.ROTATION, speed, packets, false);
    }

    private static int lubricate(MultiblockSite site, int amount) {
        return site.fill(main(site).offset(1, -1, 1), Direction.EAST, "lubricant", amount);
    }

    private static int lubricantLeft(MultiblockSite site) {
        return site.fluids(main(site), Direction.UP).getFluidInTank(0).getAmount();
    }

    @Test
    void needsNineBlocksOfBedrockInTheWorld(MinecraftServer server) {
        test(server, site -> {
            var drill = build(site, Blocks.BEDROCK);
            assertTrue(drill.formation().isFormed(), "As low as possible");
            assertEquals(List.of(), drill.ores());
            site.level().setBlockAndUpdate(main(site).offset(1, -5, 0), Blocks.STONE.defaultBlockState());
            assertFalse(drill.formation().check());
            site.level().setBlockAndUpdate(main(site).offset(1, -5, 0), Blocks.BEDROCK.defaultBlockState());
            assertTrue(drill.formation().check());
            BlockPos head = main(site).below(4);
            site.level().removeBlock(head, false);
            assertFalse(drill.formation().isFormed());
            site.level().removeBlock(main(site), false);

            // One lower, the floor would be below the world.
            BlockPos low = main(site).below();
            assertFalse(site.build(DRILL, low, Direction.UP, BedrockDrillBlockEntity.class).formation().isFormed());
            // Higher up is fine, as on the roof of the nether.
            BlockPos high = main(site).above(6);
            site.level().removeBlock(low, false);
            layFloor(site, high, Blocks.BEDROCK);
            assertTrue(site.build(DRILL, high, Direction.UP, BedrockDrillBlockEntity.class).formation().isFormed());
        });
    }

    @Test
    void partsTakeRotationOrLubricant(MinecraftServer server) {
        test(server, site -> {
            build(site, Blocks.BEDROCK);
            BlockPos main = main(site);
            assertTrue(site.energy(main.offset(-1, -1, 0), Direction.WEST).takes(EnergyType.ROTATION));
            assertFalse(site.energy(main.offset(-1, -1, 0), Direction.WEST).takes(EnergyType.ELECTRICITY));
            assertNull(site.fluids(main.offset(-1, -1, 0), Direction.WEST));
            assertNull(site.energy(main.offset(-1, -2, 0), Direction.WEST));
            assertNull(site.fluids(main.offset(-1, -4, 0), Direction.WEST));
            assertEquals(0, site.fill(main.offset(-1, -2, 0), Direction.WEST, "oil", 100));
            assertEquals(100, site.fill(main.offset(-1, -2, 0), Direction.WEST, "lubricant", 100));
            assertTrue(site.fluids(main.offset(-1, -2, 0), Direction.WEST).drain(100, FluidAction.EXECUTE).isEmpty());
            assertEquals(100, site.fluids(main, Direction.NORTH).drain(100, FluidAction.EXECUTE).getAmount());
        });
    }

    @Test
    void digsOnePiecePerTickIntoAChest(MinecraftServer server) {
        test(server, site -> {
            var drill = build(site, Blocks.BEDROCK);
            assertEquals(PACKETS, turn(site, -2_048, PACKETS), "Either direction does");
            site.site().tick(5, drill);
            assertEquals(32_768, drill.process().energy(), "It needs lubricant");
            assertEquals(16_000, lubricate(site, 20_000));
            site.site().tick(1, drill);
            assertEquals(0, drill.process().energy());
            assertEquals(15_900, lubricantLeft(site));
            ItemStack piece = site.items(main(site), Direction.WEST).getStackInSlot(0).copy();
            assertEquals(1, piece.getCount());

            // There is no room for a second one, and what it keeps is limited.
            assertEquals(PACKETS, turn(site, 2_048, PACKETS));
            assertEquals(PACKETS, turn(site, 2_048, PACKETS));
            assertEquals(0, turn(site, 2_048, PACKETS));
            assertTrue(site.energy(main(site), Direction.NORTH).takes(EnergyType.ROTATION), "The axle stays connected");
            site.site().tick(10, drill);
            assertEquals(65_536, drill.process().energy());
            assertTrue(ItemStack.matches(piece, site.items(main(site), Direction.WEST).getStackInSlot(0)));

            site.level().setBlockAndUpdate(main(site).above(), Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) site.level().getBlockEntity(main(site).above());
            for (int tick = 1; tick <= 20; tick++) {
                site.site().tick(1, drill);
                turn(site, 2_048, PACKETS);
                int count = 0;
                for (int slot = 0; slot < chest.getContainerSize(); slot++) count += chest.getItem(slot).getCount();
                assertEquals(tick, count);
                assertEquals(15_900 - 100 * tick, lubricantLeft(site));
            }
            assertEquals(3, turn(site, 1_023, 3), "Too slow, so it is lost");
        });
    }

    @Test
    void oresComeAsOftenAsTheyAreBelow(MinecraftServer server) {
        test(server, site -> {
            BedrockDrillBlockEntity.useFloor(new BedrockFloor("stone"));
            try {
                var drill = build(site, ore(OreKind.NORMAL, "Chalcopyrite"));
                assertEquals(18, drill.ores().size());
                site.level().setBlockAndUpdate(main(site).offset(1, -5, 1), ore(OreKind.SMALL, "Gold").defaultBlockState());
                site.level().setBlockAndUpdate(main(site).offset(0, -5, 1), Blocks.BEDROCK.defaultBlockState());
                drill.formation().check();
                assertEquals(15, drill.ores().size());

                Set<String> allowed = new HashSet<>();
                for (Material ore : Set.copyOf(drill.ores())) BedrockOres.yields(ore).forEach(yield -> allowed.add(yield.material().name()));
                int ores = 0;
                Set<Integer> rocks = new HashSet<>();
                int pieces = 20_000;
                for (int i = 0; i < pieces; i++) {
                    if (i % 100 == 0) lubricate(site, 16_000);
                    turn(site, 2_048, PACKETS);
                    site.site().tick(1, drill);
                    ItemStack piece = site.items(main(site), Direction.EAST).extractItem(0, 64, false);
                    assertEquals(1, piece.getCount(), "Piece " + i);
                    rocks.add(drill.process().rock());
                    if (piece.is(DrilledRocks.rock(drill.process().rock(), false).getItem())) continue;
                    var content = MaterialItemLookup.contentOf(piece).orElseThrow(() -> new AssertionError(piece.toString()));
                    if (content.material().name().equals("Bedrock")) continue;
                    assertTrue(allowed.contains(content.material().name()), piece.toString());
                    ores++;
                }
                assertEquals(pieces * 15 / 128.0, ores, 250);
                assertTrue(rocks.size() > 3, "It moves on to other rocks: " + rocks);
            } finally {
                BedrockDrillBlockEntity.useFloor(null);
            }
        });
    }

    /** Everything that the original can find in bedrock, in every kind of rock. */
    @Test
    void allRocksAndOresExist(MinecraftServer server) {
        Set<Material> found = new HashSet<>();
        var recipes = ReferenceRecipes.read("recipes/gt.recipe.bedrockorelist.json.gz").getAsJsonObject().getAsJsonArray("recipes");
        for (JsonElement recipe : recipes) {
            JsonElement name = recipe.getAsJsonObject().getAsJsonArray("inputs").get(0).getAsJsonObject().get("material");
            if (name == null) continue; // Plain bedrock.
            Material ore = MaterialCatalog.get().material(name.getAsString());
            found.add(ore);
            BedrockOres.yields(ore).forEach(yield -> found.add(yield.material()));
        }
        assertTrue(found.size() > 50);
        Set<String> missing = new TreeSet<>();
        for (int rock = 0; rock < DrilledRocks.COUNT; rock++) {
            assertFalse(DrilledRocks.rock(rock, false).isEmpty());
            for (Material material : found) {
                if (DrilledRocks.ore(material, rock, false).isEmpty() || DrilledRocks.ore(material, rock, true).isEmpty()) missing.add(material.name());
            }
        }
        assertEquals(Set.of(), missing);
        assertEquals(GregTech.id("cobblestone/granite_black"), BuiltInRegistries.ITEM.getKey(DrilledRocks.rock(0, false).getItem()));
        assertEquals(Items.COBBLESTONE, DrilledRocks.rock(17, false).getItem());
        assertEquals(Items.COBBLED_DEEPSLATE, DrilledRocks.rock(18, false).getItem());
        assertEquals(Items.NETHERRACK, DrilledRocks.rock(4, true).getItem());
        assertFalse(MaterialItemLookup.stack("dust", MaterialCatalog.get().material("Bedrock"), 1).isEmpty());
    }

    @Test
    void remembersEverythingAndExplodesIfTurnedTooFast(MinecraftServer server) {
        test(server, site -> {
            var drill = build(site, Blocks.BEDROCK);
            lubricate(site, 150);
            turn(site, 4_096, 9);
            site.site().tick(1, drill);
            ItemStack piece = site.items(main(site), Direction.WEST).getStackInSlot(0).copy();
            int rock = drill.process().rock();
            drill = (BedrockDrillBlockEntity) site.reload(main(site));
            assertEquals(4_096, drill.process().energy());
            assertEquals(rock, drill.process().rock());
            assertEquals(50, lubricantLeft(site));
            assertTrue(ItemStack.matches(piece, site.items(main(site), Direction.WEST).getStackInSlot(0)));

            ServerPlayer player = site.player(GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Steel", "Steel")));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(main(site)), Direction.UP, main(site), false);
            player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            assertEquals(1, site.messages().size());
            assertTrue(site.messages().getFirst().startsWith("50 L of "), site.messages().toString());

            var dropped = site.site().itemsDroppedBy(() -> assertEquals(1, turn(site, 4_097, 1)));
            assertTrue(site.level().isEmptyBlock(main(site)));
            assertTrue(dropped.stream().anyMatch(item -> ItemStack.isSameItem(piece, item.getItem())), dropped.toString());
        });
    }

    @Test
    void aMotorDrivesIt(MinecraftServer server) {
        test(server, site -> {
            var drill = build(site, Blocks.BEDROCK);
            BlockPos pos = main(site).offset(2, -1, 0);
            var motor = site.site().place(pos, "motor/electric/iv", ElectricConverterBlockEntity.class);
            site.level().setBlockAndUpdate(pos, motor.getBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
            lubricate(site, 100);
            for (int tick = 0; tick < 8; tick++) {
                assertEquals(0, lubricantLeft(site) - 100);
                site.energy(pos, Direction.EAST).insert(EnergyType.ELECTRICITY, 8_192, 1, false);
                site.site().tick(1, motor, drill);
            }
            assertEquals(0, lubricantLeft(site));
        });
    }
}
