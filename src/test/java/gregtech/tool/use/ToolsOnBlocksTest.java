package gregtech.tool.use;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.registry.GTTools;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.material.MaterialCatalog;
import gregtech.block.tree.TreeBeamBlock;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every reaction of the original's {@code ToolCompat} to a tool on a block of vanilla, with the effort it costs. Each row
 * clicks a block with a tool of steel and checks the block, the wear of the tool and what fell out.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class ToolsOnBlocksTest {
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    /** A wrench, a soft hammer and a screwdriver lose 100 at normal effort; blades as much as one use in a crafting grid. */
    private static final Supplier<ItemStack> WRENCH = () -> GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
    private static final Supplier<ItemStack> MONKEY_WRENCH = () -> GTTools.MONKEY_WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
    private static final Supplier<ItemStack> SOFT_HAMMER = () -> GTTools.SOFT_HAMMER.get().create(ToolMaterials.of("Rubber", "Wood"));
    private static final Supplier<ItemStack> SCREWDRIVER = () -> GTTools.SCREWDRIVER.get().create(ToolMaterials.of("Steel", "Wood"));
    private static final Supplier<ItemStack> AXE = () -> GTTools.AXE.get().create(ToolMaterials.of("Steel", "Wood"));
    private static final Supplier<ItemStack> SAW = () -> GTTools.SAW.get().create(ToolMaterials.of("Steel", "Wood"));
    private static final Supplier<ItemStack> KNIFE = () -> GTTools.KNIFE.get().create(ToolMaterials.of("Steel", "Steel"));
    private static final Supplier<ItemStack> SCISSORS = () -> GTTools.SCISSORS.get().create(ToolMaterials.of("Steel", "Steel"));
    private static final Supplier<ItemStack> HOE = () -> GTTools.HOE.get().create(ToolMaterials.of("Steel", "Wood"));
    private static final Supplier<ItemStack> CHISEL = () -> GTTools.CHISEL.get().create(ToolMaterials.of("Steel", "Wood"));
    private static final Supplier<ItemStack> CROWBAR = () -> GTTools.CROWBAR.get().create(ToolMaterials.of("Steel", "Steel"));

    /** What a click left behind. */
    private record Result(BlockState state, List<ItemEntity> dropped, ServerPlayer player) {
        boolean dropped(Block block) {
            return dropped.stream().anyMatch(item -> item.getItem().is(block.asItem()));
        }
    }

    /**
     * @param wear  what the tool lost, which also tells whether anything happened
     * @param check what has to be true afterwards
     */
    private record Row(String name, Supplier<ItemStack> tool, BlockState before, Direction side, Vec3 hit, long wear,
                       Function<Result, Boolean> check) {}

    private static Row row(String name, Supplier<ItemStack> tool, BlockState before, Direction side, long wear, Function<Result, Boolean> check) {
        return new Row(name, tool, before, side, MIDDLE, wear, check);
    }

    private static Row aimed(String name, Supplier<ItemStack> tool, BlockState before, Direction side, Vec3 hit, long wear, Function<Result, Boolean> check) {
        return new Row(name, tool, before, side, hit, wear, check);
    }

    private static BlockState furnace(Direction facing) {
        return Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, facing);
    }

    private static BlockState piston(Direction facing) {
        return Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, facing);
    }

    private static BlockState hopper(Direction facing) {
        return Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing);
    }

    private static BlockState log(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
    }

    private static Block beam(String name) {
        return GTWoods.beams().stream().filter(beam -> !beam.isFireproof() && beam.name().equals(name)).findFirst().orElseThrow().block().get();
    }

    private static boolean hasBark(ServerPlayer player) {
        ItemStack bark = MaterialItemLookup.stack("dust", MaterialCatalog.get().material("Bark"), 1);
        return player.getInventory().countItem(bark.getItem()) == 1;
    }

    private static List<Row> rows() {
        Vec3 top = new Vec3(0.5, 1, 0.5);
        return List.of(
                // Wrench and monkey wrench
                row("wrench turns a log", WRENCH, log(Blocks.OAK_LOG, Direction.Axis.Y), Direction.NORTH, 50,
                        result -> result.state().getValue(BlockStateProperties.AXIS) == Direction.Axis.X),
                row("monkey wrench turns a pillar", MONKEY_WRENCH, log(Blocks.QUARTZ_PILLAR, Direction.Axis.Z), Direction.NORTH, 50,
                        result -> result.state().getValue(BlockStateProperties.AXIS) == Direction.Axis.Y),
                row("wrench takes a workbench apart", WRENCH, Blocks.CRAFTING_TABLE.defaultBlockState(), Direction.NORTH, 100,
                        result -> result.state().isAir() && result.dropped(Blocks.CRAFTING_TABLE)),
                row("wrench takes a bookshelf apart", WRENCH, Blocks.BOOKSHELF.defaultBlockState(), Direction.NORTH, 100,
                        result -> result.state().isAir() && result.dropped(Blocks.BOOKSHELF)),
                row("wrench at its front takes a furnace", WRENCH, furnace(Direction.NORTH), Direction.NORTH, 100,
                        result -> result.state().isAir() && result.dropped(Blocks.FURNACE) && result.dropped().stream().anyMatch(item -> item.getItem().is(Items.COAL))),
                row("wrench turns a furnace", WRENCH, furnace(Direction.NORTH), Direction.EAST, 100,
                        result -> result.state().getValue(FurnaceBlock.FACING) == Direction.EAST),
                aimed("wrench aimed at the top turns a furnace around", WRENCH, furnace(Direction.NORTH), Direction.UP, top, 100,
                        result -> result.state().getValue(FurnaceBlock.FACING) == Direction.WEST),
                row("wrench turns a piston", WRENCH, piston(Direction.UP), Direction.NORTH, 100,
                        result -> result.state().getValue(PistonBaseBlock.FACING) == Direction.NORTH),
                row("wrench leaves an extended piston", WRENCH, piston(Direction.UP).setValue(PistonBaseBlock.EXTENDED, true), Direction.NORTH, 0,
                        result -> result.state().getValue(PistonBaseBlock.FACING) == Direction.UP),
                row("wrench turns a dropper", WRENCH, Blocks.DROPPER.defaultBlockState(), Direction.DOWN, 100,
                        result -> result.state().getValue(BlockStateProperties.FACING) == Direction.DOWN),
                row("wrench turns a hopper", WRENCH, hopper(Direction.DOWN), Direction.EAST, 100,
                        result -> result.state().getValue(HopperBlock.FACING) == Direction.EAST),
                aimed("a hopper cannot face up", WRENCH, hopper(Direction.DOWN), Direction.UP, top, 0,
                        result -> result.state().getValue(HopperBlock.FACING) == Direction.DOWN),
                row("wrench turns a chest", WRENCH, Blocks.CHEST.defaultBlockState(), Direction.SOUTH, 100,
                        result -> result.state().getValue(ChestBlock.FACING) == Direction.SOUTH),
                row("wrench turns a jack o'lantern", WRENCH, Blocks.JACK_O_LANTERN.defaultBlockState(), Direction.WEST, 100,
                        result -> result.state().getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.WEST),
                aimed("wrench aimed at the top turns stairs", WRENCH, Blocks.OAK_STAIRS.defaultBlockState(), Direction.UP, top, 100,
                        result -> result.state().getValue(StairBlock.FACING) == Direction.WEST),
                row("wrench turns an observer", WRENCH, Blocks.OBSERVER.defaultBlockState(), Direction.UP, 100,
                        result -> result.state().getValue(BlockStateProperties.FACING) == Direction.UP),
                row("wrench leaves repeaters to the screwdriver", WRENCH, Blocks.REPEATER.defaultBlockState(), Direction.UP, 0,
                        result -> result.state().getValue(RepeaterBlock.FACING) == Direction.NORTH),
                row("wrench does nothing to dirt", WRENCH, Blocks.DIRT.defaultBlockState(), Direction.UP, 0,
                        result -> result.state().is(Blocks.DIRT)),
                // Soft hammer
                row("soft hammer lights a lamp", SOFT_HAMMER, Blocks.REDSTONE_LAMP.defaultBlockState(), Direction.UP, 100,
                        result -> result.state().getValue(RedstoneLampBlock.LIT)),
                row("soft hammer switches off a lit lamp", SOFT_HAMMER, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true), Direction.UP, 100,
                        result -> !result.state().getValue(RedstoneLampBlock.LIT)),
                row("soft hammer powers a powered rail", SOFT_HAMMER, Blocks.POWERED_RAIL.defaultBlockState(), Direction.UP, 100,
                        result -> result.state().getValue(BlockStateProperties.POWERED)),
                row("soft hammer powers an activator rail", SOFT_HAMMER, Blocks.ACTIVATOR_RAIL.defaultBlockState(), Direction.UP, 100,
                        result -> result.state().getValue(BlockStateProperties.POWERED)),
                row("soft hammer turns a log", SOFT_HAMMER, log(Blocks.OAK_LOG, Direction.Axis.X), Direction.UP, 50,
                        result -> result.state().getValue(BlockStateProperties.AXIS) == Direction.Axis.Z),
                row("soft hammer cycles a piston", SOFT_HAMMER, piston(Direction.DOWN), Direction.NORTH, 20,
                        result -> result.state().getValue(PistonBaseBlock.FACING) == Direction.UP),
                row("soft hammer cycles a dispenser", SOFT_HAMMER, Blocks.DISPENSER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), Direction.NORTH, 20,
                        result -> result.state().getValue(BlockStateProperties.FACING) == Direction.DOWN),
                row("soft hammer cycles a furnace", SOFT_HAMMER, furnace(Direction.NORTH), Direction.NORTH, 25,
                        result -> result.state().getValue(FurnaceBlock.FACING) == Direction.SOUTH),
                row("soft hammer cycles an ender chest", SOFT_HAMMER, Blocks.ENDER_CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), Direction.NORTH, 25,
                        result -> result.state().getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH),
                row("soft hammer cycles a hopper", SOFT_HAMMER, hopper(Direction.DOWN), Direction.NORTH, 25,
                        result -> result.state().getValue(HopperBlock.FACING) == Direction.NORTH),
                // Screwdriver
                row("screwdriver turns a repeater and keeps its delay", SCREWDRIVER,
                        Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.SOUTH).setValue(RepeaterBlock.DELAY, 3), Direction.UP, 100,
                        result -> result.state().getValue(RepeaterBlock.FACING) == Direction.WEST && result.state().getValue(RepeaterBlock.DELAY) == 3),
                row("screwdriver turns a comparator", SCREWDRIVER, Blocks.COMPARATOR.defaultBlockState(), Direction.UP, 100,
                        result -> result.state().getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST),
                // Blades
                row("axe peels an oak log", AXE, log(Blocks.OAK_LOG, Direction.Axis.Z), Direction.UP, 5,
                        result -> result.state().is(beam("oak")) && result.state().getValue(BlockStateProperties.AXIS) == Direction.Axis.Z
                                && !result.state().getValue(TreeBeamBlock.SEAMLESS) && hasBark(result.player())),
                row("knife peels birch wood", KNIFE, log(Blocks.BIRCH_WOOD, Direction.Axis.Y), Direction.UP, 10,
                        result -> result.state().is(beam("birch")) && result.state().getValue(TreeBeamBlock.SEAMLESS) && hasBark(result.player())),
                row("saw peels a dark oak log", SAW, log(Blocks.DARK_OAK_LOG, Direction.Axis.Y), Direction.UP, 10,
                        result -> result.state().is(beam("dark_oak"))),
                row("scissors peel as a knife", SCISSORS, log(Blocks.ACACIA_LOG, Direction.Axis.Y), Direction.UP, 10,
                        result -> result.state().is(beam("acacia"))),
                row("newer logs become beams of wood", KNIFE, log(Blocks.CHERRY_LOG, Direction.Axis.Y), Direction.UP, 10,
                        result -> result.state().is(beam("wood")) && hasBark(result.player())),
                row("nether stems are stripped without bark", AXE, log(Blocks.CRIMSON_STEM, Direction.Axis.X), Direction.UP, 5,
                        result -> result.state().is(Blocks.STRIPPED_CRIMSON_STEM) && result.state().getValue(BlockStateProperties.AXIS) == Direction.Axis.X
                                && !hasBark(result.player())),
                row("peeled logs stay as they are", KNIFE, log(Blocks.STRIPPED_OAK_LOG, Direction.Axis.Y), Direction.UP, 0,
                        result -> result.state().is(Blocks.STRIPPED_OAK_LOG)),
                // Answered elsewhere, listed here so that the table is complete
                row("hoe tills grass", HOE, Blocks.GRASS_BLOCK.defaultBlockState(), Direction.UP, 100,
                        result -> result.state().is(Blocks.FARMLAND)),
                row("chisel chisels stone", CHISEL, Blocks.STONE.defaultBlockState(), Direction.UP, 25,
                        result -> result.state().is(Blocks.CHISELED_STONE_BRICKS)),
                row("crowbar bends an ordinary rail into a curve", CROWBAR,
                        Blocks.RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, RailShape.SOUTH_WEST), Direction.UP, 20,
                        result -> result.state().getValue(BlockStateProperties.RAIL_SHAPE) == RailShape.NORTH_WEST),
                row("crowbar turns a powered rail", CROWBAR, Blocks.POWERED_RAIL.defaultBlockState(), Direction.UP, 20,
                        result -> result.state().getValue(BlockStateProperties.RAIL_SHAPE_STRAIGHT) == RailShape.EAST_WEST));
    }

    /** A block that is gone has none of the properties a row asks for. */
    private static boolean checks(Row row, Result result) {
        try {
            return row.check().apply(result);
        } catch (IllegalArgumentException missingProperty) {
            return false;
        }
    }

    @Test
    void everyReactionOfTheOriginal(MinecraftServer server) {
        List<Executable> checks = new ArrayList<>();
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            for (Row row : rows()) {
                site.level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                // As if a piston had moved it, so that rails and pistons keep what the row says.
                site.level.setBlock(pos, row.before(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_MOVE_BY_PISTON);
                if (site.level.getBlockEntity(pos) instanceof FurnaceBlockEntity furnace) furnace.setItem(1, new ItemStack(Items.COAL));
                ServerPlayer player = TestPlayers.holding(site.level, row.tool().get());
                BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(row.hit()), row.side(), pos, false);
                List<ItemEntity> dropped = site.itemsDroppedBy(() ->
                        player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit));
                Result result = new Result(site.level.getBlockState(pos), dropped, player);
                long wear = ToolWear.current(player.getMainHandItem());
                boolean right = checks(row, result);
                checks.add(() -> assertEquals(row.wear(), wear, row.name() + ": wear"));
                checks.add(() -> assertTrue(right, row.name() + ": " + result.state()));
                dropped.forEach(ItemEntity::discard);
                site.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        });
        assertAll(checks);
    }

    @Test
    void aChestTurnedAloneLeavesItsPartner(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos left = site.center();
            BlockPos right = left.east();
            site.level.setBlock(left, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.LEFT), Block.UPDATE_ALL);
            site.level.setBlock(right, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.TYPE, ChestType.RIGHT), Block.UPDATE_ALL);
            ServerPlayer player = TestPlayers.holding(site.level, WRENCH.get());
            player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atLowerCornerOf(left).add(MIDDLE), Direction.SOUTH, left, false));
            assertEquals(Direction.SOUTH, site.level.getBlockState(left).getValue(ChestBlock.FACING));
            assertEquals(ChestType.SINGLE, site.level.getBlockState(left).getValue(ChestBlock.TYPE));
            assertEquals(ChestType.SINGLE, site.level.getBlockState(right).getValue(ChestBlock.TYPE));
            assertEquals(Direction.NORTH, site.level.getBlockState(right).getValue(ChestBlock.FACING));
        });
    }

    @Test
    void aLitLampStaysLitWithoutPower(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlock(site.center(), Blocks.REDSTONE_LAMP.defaultBlockState(), Block.UPDATE_ALL);
            ServerPlayer player = TestPlayers.holding(site.level, SOFT_HAMMER.get());
            player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false));
            assertTrue(site.level.getBlockState(site.center()).getValue(RedstoneLampBlock.LIT));
            // Only a change next to it would make it look for power again.
            assertFalse(site.level.getBlockTicks().hasScheduledTick(site.center(), Blocks.REDSTONE_LAMP));
        });
    }
}
