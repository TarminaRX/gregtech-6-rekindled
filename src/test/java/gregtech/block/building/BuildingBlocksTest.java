package gregtech.block.building;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.cover.CoverPicture;
import gregtech.machine.TestSite;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Concrete, asphalt, foam, glass and paths in the world. */
@ExtendWith(EphemeralTestServerProvider.class)
class BuildingBlocksTest {
    private static BlockState block(BuildingKind kind, DyeColor color) {
        return GTBuildingBlocks.block(kind, color).get().defaultBlockState();
    }

    private static BlockState slab(BuildingKind kind, DyeColor color, Direction side) {
        return GTBuildingBlocks.slab(kind, color).get().defaultBlockState().setValue(ColoredSlabBlock.SIDE, side);
    }

    private static ItemStack steel(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Wood"));
    }

    static void click(ServerPlayer player, BlockPos pos, Direction side, Vec3 hit) {
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(hit, side, pos, false));
    }

    static void click(ServerPlayer player, BlockPos pos, Direction side) {
        click(player, pos, side, Vec3.atCenterOf(pos).relative(side, 0.5));
    }

    @Test
    void coloursKeepTheirOldNumbers(MinecraftServer server) {
        assertEquals("gregtech:concrete/black", idOf("gregtech:gt.block.concrete", 0));
        assertEquals("gregtech:concrete/light_gray", idOf("gregtech:gt.block.concrete", 7));
        assertEquals("gregtech:glowing_glass_slab/white", idOf("gregtech:gt.block.glass.glow.slab.0", 15));
        assertEquals("gregtech:asphalt_slab/red", idOf("gregtech:gt.block.asphalt.slab.4", 1));
        assertEquals("gregtech:construction_foam_panel/magenta", idOf(OldItems.MACHINES, 32_481));
        assertEquals("gregtech:spray_can/owned_construction_foam/orange", idOf(OldItems.SMALL_THINGS, 1160));
        assertEquals("gregtech:booster_track/tungsten_carbide", idOf("gregtech:gt.block.rail.booster.tungstencarbide", 0));
        assertEquals(224, GTBuildingBlocks.colored().count());
        assertEquals(48, GTBuildingBlocks.panels().size());
        assertEquals(30, GTBuildingBlocks.tracks().size());
    }

    private static String idOf(String old, int meta) {
        return BuiltInRegistries.ITEM.getKey(OldItems.find(old, meta).iterator().next()).toString();
    }

    /** Strengths are 1.5 and 6 for stone, times what the constructors of the original say. Slabs have half of it. */
    @Test
    void strengthsAreThoseOfTheOriginal(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertStrength(site, block(BuildingKind.CONCRETE, DyeColor.RED), 1.5F, 12);
            assertStrength(site, slab(BuildingKind.CONCRETE, DyeColor.RED, Direction.UP), 0.75F, 6);
            assertStrength(site, block(BuildingKind.REINFORCED_CONCRETE, DyeColor.RED), 6, 48);
            assertStrength(site, block(BuildingKind.ASPHALT, DyeColor.RED), 1.5F, 6);
            assertStrength(site, block(BuildingKind.FOAM, DyeColor.RED), 2.25F, 24);
            assertStrength(site, block(BuildingKind.FRESH_FOAM, DyeColor.RED), 0, 6);
            assertStrength(site, block(BuildingKind.GLASS, DyeColor.RED), 0.75F, 3);
            assertTrue(block(BuildingKind.REINFORCED_CONCRETE, DyeColor.RED).is(BlockTags.NEEDS_DIAMOND_TOOL));
            assertTrue(block(BuildingKind.CONCRETE, DyeColor.RED).is(BlockTags.NEEDS_STONE_TOOL));
            assertEquals(15, block(BuildingKind.GLOWING_GLASS, DyeColor.RED).getLightEmission());
            assertTrue(block(BuildingKind.FRESH_FOAM, DyeColor.RED).getCollisionShape(site.level, site.center()).isEmpty());
            assertFalse(block(BuildingKind.CONCRETE, DyeColor.RED).isValidSpawn(site.level, site.center(), EntityType.ZOMBIE));
        });
    }

    private static void assertStrength(TestSite site, BlockState state, float hardness, float resistance) {
        assertEquals(hardness, state.getDestroySpeed(site.level, site.center()), state.toString());
        assertEquals(resistance, state.getBlock().getExplosionResistance(), state.toString());
    }

    @Test
    void breakingGivesTheBlockOrWhatIsLeftOfIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack plain = new ItemStack(Items.NETHERITE_PICKAXE);
            ItemStack silky = plain.copy();
            silky.enchant(site.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
            GTBuildingBlocks.colored().forEach(holder -> {
                BlockState state = holder.get().defaultBlockState();
                int count = Block.getDrops(state, site.level, site.center(), null, null, plain).stream().mapToInt(ItemStack::getCount).sum();
                List<ItemStack> withSilk = Block.getDrops(state, site.level, site.center(), null, null, silky);
                boolean isSlab = holder.get() instanceof ColoredSlabBlock;
                if (holder.get().kind() == BuildingKind.FRESH_FOAM) {
                    assertEquals(0, count);
                    return;
                }
                assertEquals(holder.get().kind().isGlass() ? isSlab ? 40 : 80 : 1, count, holder.getId().toString());
                assertTrue(withSilk.size() == 1 && withSilk.getFirst().is(holder.asItem()), holder.getId().toString());
            });
            BlockState path = GTBuildingBlocks.PATH.get().defaultBlockState();
            assertTrue(Block.getDrops(path, site.level, site.center(), null).getFirst().is(Items.DIRT));
            GTBuildingBlocks.tracks().forEach(track ->
                    assertTrue(Block.getDrops(track.block().get().defaultBlockState(), site.level, site.center(), null).getFirst().is(track.block().asItem())));
        });
    }

    @Test
    void aDrillPutsRodsIntoConcrete(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), block(BuildingKind.CONCRETE, DyeColor.BLUE));
            ServerPlayer player = TestPlayers.holding(site.level, steel(GTTools.HAND_DRILL.get()));
            click(player, site.center(), Direction.UP);
            assertEquals(block(BuildingKind.CONCRETE, DyeColor.BLUE), site.level.getBlockState(site.center()), "Without a rod nothing happens");

            ItemStack rods = new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id("stick/iron")), 3);
            assertFalse(rods.isEmpty());
            player.getInventory().setItem(20, rods);
            click(player, site.center(), Direction.UP);
            assertEquals(block(BuildingKind.REINFORCED_CONCRETE, DyeColor.BLUE), site.level.getBlockState(site.center()));
            assertEquals(2, player.getInventory().getItem(20).getCount());

            site.level.setBlockAndUpdate(site.center(), slab(BuildingKind.CONCRETE, DyeColor.BLUE, Direction.DOWN));
            click(player, site.center(), Direction.UP);
            assertEquals(2, player.getInventory().getItem(20).getCount(), "Slabs are too thin");
        });
    }

    @Test
    void slabsLieOnAnySideAndMakeWholeBlocks(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos floor = site.center();
            site.level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, GTBuildingBlocks.slab(BuildingKind.ASPHALT, DyeColor.BLACK).toStack(3));
            click(player, floor, Direction.UP);
            assertEquals(slab(BuildingKind.ASPHALT, DyeColor.BLACK, Direction.DOWN), site.level.getBlockState(floor.above()));
            click(player, floor.above(), Direction.UP, Vec3.atCenterOf(floor.above()));
            assertEquals(block(BuildingKind.ASPHALT, DyeColor.BLACK), site.level.getBlockState(floor.above()));
            click(player, floor, Direction.NORTH, Vec3.atLowerCornerOf(floor).add(0.05, 0.5, 0));
            assertEquals(slab(BuildingKind.ASPHALT, DyeColor.BLACK, Direction.WEST), site.level.getBlockState(floor.north()));
            assertTrue(player.getMainHandItem().isEmpty());
        });
    }

    // Walking

    @Test
    void asphaltAndPathsAreFaster(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertEquals(1.3, speedOn(site, block(BuildingKind.ASPHALT, DyeColor.BLACK), Blocks.STONE), 1e-6);
            assertEquals(1.3, speedOn(site, slab(BuildingKind.ASPHALT, DyeColor.BLACK, Direction.DOWN), Blocks.STONE), 1e-6);
            assertEquals(1.05, speedOn(site, slab(BuildingKind.ASPHALT, DyeColor.BLACK, Direction.DOWN), Blocks.ICE), 1e-6);
            assertEquals(1.3, speedOn(site, slab(BuildingKind.ASPHALT, DyeColor.BLACK, Direction.UP), Blocks.ICE), 1e-6);
            assertEquals(1.1, speedOn(site, GTBuildingBlocks.PATH.get().defaultBlockState(), Blocks.ICE), 1e-6);
            assertEquals(1, speedOn(site, block(BuildingKind.CONCRETE, DyeColor.BLACK), Blocks.STONE), 1e-6);
        });
    }

    private static double speedOn(TestSite site, BlockState state, Block below) {
        site.level.setBlockAndUpdate(site.center().below(), below.defaultBlockState());
        site.level.setBlockAndUpdate(site.center(), state);
        Pig pig = new Pig(EntityType.PIG, site.level);
        pig.setDeltaMovement(1, 0, 0);
        state.getBlock().stepOn(site.level, site.center(), state, pig);
        return pig.getDeltaMovement().x;
    }

    @Test
    void pathsSinkNextToLowerOnes(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos high = site.center();
            BlockPos low = high.east().below();
            PathBlock path = GTBuildingBlocks.PATH.get();
            site.level.setBlockAndUpdate(high, path.defaultBlockState());
            assertFalse(site.level.getBlockState(high).getValue(PathBlock.HALF));
            site.level.setBlockAndUpdate(low, path.defaultBlockState());
            assertTrue(site.level.getBlockState(high).getValue(PathBlock.HALF));
            assertEquals(0.5, site.level.getBlockState(high).getCollisionShape(site.level, high).max(Direction.Axis.Y));
            site.level.removeBlock(low, false);
            assertFalse(site.level.getBlockState(high).getValue(PathBlock.HALF));
            assertEquals(1, site.level.getBlockState(high).getCollisionShape(site.level, high).max(Direction.Axis.Y));
        });
    }

    @Test
    void shovelsMakePathsAndPlayersTurnOthersIntoThem(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (Block ground : List.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.PODZOL, Blocks.MYCELIUM)) {
                site.level.setBlockAndUpdate(site.center(), ground.defaultBlockState());
                click(TestPlayers.holding(site.level, steel(GTTools.SHOVEL.get())), site.center(), Direction.UP);
                assertTrue(site.level.getBlockState(site.center()).is(GTBuildingBlocks.PATH.get()), ground.toString());
            }
            site.level.setBlockAndUpdate(site.center(), Blocks.DIRT.defaultBlockState());
            click(TestPlayers.holding(site.level, new ItemStack(Items.IRON_SHOVEL)), site.center(), Direction.UP);
            assertTrue(site.level.getBlockState(site.center()).is(Blocks.DIRT_PATH));
            ServerPlayer walker = TestPlayers.holding(site.level, ItemStack.EMPTY);
            walker.setPos(Vec3.atBottomCenterOf(site.center().above()));
            Walking.onPlayerTick(new PlayerTickEvent.Post(walker));
            assertTrue(site.level.getBlockState(site.center()).is(GTBuildingBlocks.PATH.get()));
        });
    }

    // Foam

    @Test
    void foamDriesOnItsOwnAndKeepsItsPlace(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (Direction side : Direction.values()) {
                BlockState fresh = slab(BuildingKind.FRESH_FOAM, DyeColor.PINK, side);
                site.level.setBlockAndUpdate(site.center(), fresh);
                assertTrue(site.level.getBlockTicks().hasScheduledTick(site.center(), fresh.getBlock()));
                fresh.tick(site.level, site.center(), site.level.random);
                assertEquals(slab(BuildingKind.FOAM, DyeColor.PINK, side), site.level.getBlockState(site.center()));
                site.level.getBlockTicks().clearArea(BoundingBox.fromCorners(site.center(), site.center()));
            }
        });
    }

    @Test
    void cansSprayBlocksLinesAreasAndSlabs(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos wall = site.center();
            BlockState foam = block(BuildingKind.FRESH_FOAM, DyeColor.LIME);
            // Mode, blocks and what is used up. The player looks east at a wall.
            int[][] expected = {{0, 1, 10}, {1, 4, 40}, {2, 9, 90}, {3, 1, 5}, {4, 9, 45}};
            for (int[] mode : expected) {
                ServerPlayer player = sprayer(site, 1100 + 2 * BuildingKind.originalMeta(DyeColor.LIME));
                player.getMainHandItem().set(GTBuildingBlocks.SPRAY_MODE, mode[0]);
                site.level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                // The line goes away from the player, so it needs a wall at its side.
                Direction face = mode[0] == 1 ? Direction.UP : Direction.WEST;
                click(player, wall, face);
                int placed = 0;
                for (BlockPos pos : BlockPos.betweenClosed(wall.offset(-4, -4, -4), wall.offset(4, 4, 4))) {
                    BlockState state = site.level.getBlockState(pos);
                    if (state.isAir() || state.is(Blocks.STONE)) continue;
                    placed++;
                    assertEquals(mode[0] < 3 ? foam : slab(BuildingKind.FRESH_FOAM, DyeColor.LIME, Direction.EAST), state);
                    if (mode[0] == 1) assertTrue(pos.getY() == wall.getY() + 1 && pos.getX() >= wall.getX(), pos.toString());
                    else assertEquals(wall.getX() - 1, pos.getX());
                    site.level.removeBlock(pos.immutable(), false);
                }
                assertEquals(mode[1], placed, "Mode " + mode[0]);
                assertEquals(FoamCanItem.CAPACITY - mode[2], FoamCanItem.left(player.getMainHandItem()));
            }
        });
    }

    private static ServerPlayer sprayer(TestSite site, int can) {
        ServerPlayer player = TestPlayers.holding(site.level, GTBuildingBlocks.cans().get(can).toStack());
        player.setPos(Vec3.atBottomCenterOf(site.center().west(3)));
        player.setYRot(-90);
        return player;
    }

    @Test
    void sneakingSwitchesBetweenModesAndEmptyCansStay(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (int first : new int[] {1100, 1132}) {
                ServerPlayer player = sprayer(site, first);
                player.setShiftKeyDown(true);
                int modes = first == 1100 ? 5 : 3;
                for (int i = 1; i <= modes; i++) {
                    player.gameMode.useItem(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                    assertEquals(i % modes, FoamSprayItem.mode(player.getMainHandItem()).ordinal());
                }
            }
            ServerPlayer player = sprayer(site, 1100);
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            player.getMainHandItem().set(GTBuildingBlocks.SPRAY_LEFT, 10);
            player.getMainHandItem().set(GTBuildingBlocks.SPRAY_MODE, 2);
            click(player, site.center(), Direction.WEST);
            assertTrue(player.getMainHandItem().is(GTBuildingBlocks.EMPTY_CAN) && player.getMainHandItem().getCount() == 1);
            ServerPlayer careless = sprayer(site, 1100);
            careless.getMainHandItem().setCount(2);
            click(careless, site.center(), Direction.UP);
            assertTrue(site.level.isEmptyBlock(site.center().above()), "Not usable when stacked");
        });
    }

    @Test
    void cansHardenAndRemoveFoam(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer hardener = sprayer(site, 1198);
            site.level.setBlockAndUpdate(site.center(), slab(BuildingKind.FRESH_FOAM, DyeColor.RED, Direction.UP));
            click(hardener, site.center(), Direction.WEST);
            assertEquals(slab(BuildingKind.FOAM, DyeColor.RED, Direction.UP), site.level.getBlockState(site.center()));
            assertEquals(FoamCanItem.CAPACITY - 5, FoamCanItem.left(hardener.getMainHandItem()));
            click(hardener, site.center(), Direction.WEST);
            assertEquals(FoamCanItem.CAPACITY - 5, FoamCanItem.left(hardener.getMainHandItem()), "It is hard already");

            ServerPlayer remover = sprayer(site, 1196);
            click(remover, site.center(), Direction.WEST);
            assertTrue(site.level.isEmptyBlock(site.center()));
            assertEquals(FoamCanItem.CAPACITY - 10, FoamCanItem.left(remover.getMainHandItem()));
        });
    }

    @Test
    void ownedFoamIsSafeFromOthersOnceItIsDry(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
            BlockPos pos = site.center().west();
            ServerPlayer owner = sprayer(site, 1132 + 2 * BuildingKind.originalMeta(DyeColor.CYAN));
            ServerPlayer other = sprayer(site, 1196);
            click(owner, site.center(), Direction.WEST);
            BlockState fresh = site.level.getBlockState(pos);
            assertTrue(fresh.getValue(OwnedFoamBlock.OWNED) && !fresh.getValue(OwnedFoamBlock.DRY));
            assertEquals(1, fresh.getDestroyProgress(other, site.level, pos));
            assertTrue(site.level.getBlockTicks().hasScheduledTick(pos, fresh.getBlock()));

            fresh.tick(site.level, pos, site.level.random);
            BlockState dry = site.level.getBlockState(pos);
            assertTrue(dry.getValue(OwnedFoamBlock.DRY));
            assertEquals(0, dry.getDestroyProgress(other, site.level, pos));
            assertTrue(dry.getDestroyProgress(owner, site.level, pos) > 0);
            click(other, pos, Direction.WEST);
            assertEquals(dry, site.level.getBlockState(pos));

            // Saving and loading keeps the owner.
            OwnedFoamBlockEntity foam = (OwnedFoamBlockEntity) site.level.getBlockEntity(pos);
            OwnedFoamBlockEntity loaded = new OwnedFoamBlockEntity(pos, dry);
            loaded.loadWithComponents(foam.saveWithFullMetadata(site.level.registryAccess()), site.level.registryAccess());
            assertTrue(loaded.color() == DyeColor.CYAN && loaded.belongsTo(owner) && !loaded.belongsTo(other));

            // The item keeps everything but the owner.
            ItemStack item = Block.getDrops(dry, site.level, pos, foam).getFirst();
            assertEquals(BuildingKind.rgb(DyeColor.CYAN), OwnedFoamBlock.colorOf(item));
            site.level.removeBlock(pos, false);
            other.setItemInHand(InteractionHand.MAIN_HAND, item);
            click(other, site.center(), Direction.WEST);
            assertEquals(dry, site.level.getBlockState(pos));
            OwnedFoamBlockEntity placed = (OwnedFoamBlockEntity) site.level.getBlockEntity(pos);
            assertTrue(placed.color() == DyeColor.CYAN && placed.belongsTo(other) && !placed.belongsTo(owner));
        });
    }

    @Test
    void panelsLookLikeTheirBlocks(MinecraftServer server) {
        GTBuildingBlocks.panels().values().forEach(panel -> {
            CoverPicture picture = new PanelOfColor(panel.get()).surface(0).getFirst();
            assertEquals(0xFF000000 | BuildingKind.rgb(panel.get().color()), picture.color());
            assertNotNull(getClass().getResource("/assets/gregtech/textures/" + picture.texture().getPath() + ".png"));
        });
    }
}
