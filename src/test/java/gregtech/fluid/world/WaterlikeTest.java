package gregtech.fluid.world;

import gregtech.ServerWorldExtension;
import gregtech.TestPlayers;
import gregtech.registry.GTGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class WaterlikeTest {
    private static final WorldFluidKind[] KINDS = {WorldFluidKind.SEA, WorldFluidKind.RIVER, WorldFluidKind.SWAMP};

    private static void fill(FluidSite site, Block block, int fromX, int toX) {
        for (int x = fromX; x <= toX; x++) {
            for (int z = -5; z <= 5; z++) for (int y = 0; y < 3; y++) site.set(x, y, z, block);
        }
    }

    private static int sources(FluidSite site, Block block) {
        return site.count(state -> state.is(block) && state.getValue(LiquidBlock.LEVEL) == 0);
    }

    /** A hole closes again, as with all water. */
    @Test
    void holesClose(MinecraftServer server) {
        for (WorldFluidKind kind : KINDS) {
            try (FluidSite site = new FluidSite(server)) {
                fill(site, kind.block(), -5, 5);
                site.flow(3);
                assertEquals(3 * 121, sources(site, kind.block()), kind.toString());
                site.set(0, 2, 0, Blocks.AIR);
                site.flow(6);
                assertEquals(3 * 121, sources(site, kind.block()), kind.toString());
            }
        }
    }

    /** A single block of a river runs out over the floor. A single one of the others vanishes. */
    @Test
    void waterFlowsLikeWater(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            site.set(0, 0, 0, WorldFluidKind.RIVER.block());
            site.flow(12);
            assertEquals(1, sources(site, WorldFluidKind.RIVER.block()));
            assertEquals(3, site.get(3, 0, 0).getValue(LiquidBlock.LEVEL));
            assertEquals(5, site.get(3, 0, 2).getValue(LiquidBlock.LEVEL));
            site.set(0, 0, 0, Blocks.AIR);
            site.flow(30);
            assertEquals(0, site.count(state -> state.getBlock() instanceof LiquidBlock));
        }
        for (WorldFluidKind kind : new WorldFluidKind[] {WorldFluidKind.SEA, WorldFluidKind.SWAMP}) {
            try (FluidSite site = new FluidSite(server)) {
                site.set(0, 0, 0, kind.block());
                site.flow(30);
                assertEquals(0, site.count(state -> state.getBlock() instanceof LiquidBlock), kind.toString());
            }
        }
    }

    /** The sea takes over the water of vanilla and of rivers, and dirty water that of vanilla only. */
    @Test
    void kindsTakeOverEachOther(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            fill(site, WorldFluidKind.SEA.block(), -5, -2);
            fill(site, WorldFluidKind.RIVER.block(), -1, 1);
            fill(site, Blocks.WATER, 2, 5);
            site.flow(30);
            assertEquals(3 * 121, sources(site, WorldFluidKind.SEA.block()));
        }
        try (FluidSite site = new FluidSite(server)) {
            fill(site, WorldFluidKind.SWAMP.block(), -5, -2);
            fill(site, Blocks.WATER, -1, 1);
            fill(site, WorldFluidKind.RIVER.block(), 2, 5);
            site.flow(30);
            assertEquals(3 * 7 * 11, sources(site, WorldFluidKind.SWAMP.block()));
            assertEquals(3 * 4 * 11, sources(site, WorldFluidKind.RIVER.block()));
        }
    }

    @Test
    void dirtyWaterMakesMudAndIsDarkBelow(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) site.set(x, 0, z, x < 0 ? Blocks.DIRT : x == 0 ? Blocks.SAND : Blocks.CLAY);
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = 1; y <= 2; y++) site.set(x, y, z, WorldFluidKind.SWAMP.block());
            site.flow(5);
            assertEquals(6 * 11, site.count(state -> state.is(GTGround.MUD.block().get())));
            assertEquals(5 * 11, site.count(state -> state.is(Blocks.CLAY)));
            assertTrue(site.get(0, 1, 0).getValue(SwampBlock.DEEP));
            assertFalse(site.get(0, 2, 0).getValue(SwampBlock.DEEP));
            assertEquals(15, site.get(0, 1, 0).getLightBlock(site.level, FluidSite.at(0, 1, 0)));
            assertEquals(1, site.get(0, 2, 0).getLightBlock(site.level, FluidSite.at(0, 2, 0)));

            Cow cow = EntityType.COW.create(site.level);
            cow.moveTo(FluidSite.CENTER.getX() + 0.5, FluidSite.CENTER.getY() + 1, FluidSite.CENTER.getZ() + 0.5);
            site.get(0, 2, 0).entityInside(site.level, FluidSite.at(0, 2, 0), cow);
            assertTrue(cow.hasEffect(MobEffects.HUNGER) && cow.hasEffect(MobEffects.CONFUSION));
        }
    }

    @Test
    void creaturesAndPlantsTreatItAsWater(MinecraftServer server) {
        for (WorldFluidKind kind : KINDS) {
            try (FluidSite site = new FluidSite(server)) {
                fill(site, kind.block(), -5, 5);
                Cow cow = EntityType.COW.create(site.level);
                cow.moveTo(FluidSite.CENTER.getX() + 0.5, FluidSite.CENTER.getY(), FluidSite.CENTER.getZ() + 0.5);
                cow.setRemainingFireTicks(100);
                cow.baseTick();
                cow.baseTick();
                assertTrue(cow.isInWater() && cow.isUnderWater() && !cow.isOnFire(), kind.toString());
                assertTrue(cow.getAirSupply() < cow.getMaxAirSupply(), "It drowns in " + kind);
                assertTrue(kind.source().getFluidType().supportsBoating(null), kind.toString());

                // Lily pads float, and kelp grows.
                assertTrue(Blocks.LILY_PAD.defaultBlockState().canSurvive(site.level, FluidSite.at(0, 3, 0)), kind.toString());
                site.set(1, 0, 1, Blocks.KELP);
                assertTrue(site.get(1, 0, 1).is(Blocks.KELP) && site.get(1, 0, 1).getFluidState().is(Fluids.WATER));
                ((BonemealableBlock) Blocks.KELP).performBonemeal(site.level, site.level.random, FluidSite.at(1, 0, 1), site.get(1, 0, 1));
                assertTrue(site.get(1, 1, 1).is(Blocks.KELP), "Kelp grows in " + kind);
                BoneMealItem.growWaterPlant(new ItemStack(Items.BONE_MEAL), site.level, FluidSite.at(-2, 0, -2), Direction.UP);
                assertTrue(site.count(state -> state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS)) > 0, "Seagrass grows in " + kind);

                // Farmland gets wet, and concrete hardens.
                assertTrue(kind.block().defaultBlockState().canBeHydrated(site.level, FluidSite.at(0, 2, 0), site.get(0, 2, 0).getFluidState(), FluidSite.at(0, 2, 0)));
            }
        }
    }

    @Test
    void spongesAndBubblesWorkInIt(MinecraftServer server) {
        for (WorldFluidKind kind : KINDS) {
            try (FluidSite site = new FluidSite(server)) {
                fill(site, kind.block(), -5, 5);
                site.set(3, -1, 3, Blocks.SOUL_SAND);
                BubbleColumnBlock.updateColumn(site.level, FluidSite.at(3, 0, 3), site.get(3, -1, 3));
                assertTrue(site.get(3, 0, 3).is(Blocks.BUBBLE_COLUMN) && site.get(3, 2, 3).is(Blocks.BUBBLE_COLUMN), "Bubbles rise in " + kind);
                site.set(0, 0, 0, Blocks.SPONGE);
                assertTrue(site.get(0, 0, 0).is(Blocks.WET_SPONGE) && site.get(1, 0, 0).isAir(), "Sponges soak up " + kind);
            }
        }
    }

    /** The rule of vanilla for cod, squid and the like, at sea level. */
    @Test
    void fishSpawnInTheSea(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            int seaLevel = site.level.getSeaLevel();
            BlockPos pos = new BlockPos(FluidSite.CENTER.getX(), seaLevel - 5, FluidSite.CENTER.getZ());
            BlockState before = site.level.getBlockState(pos);
            for (int y = -1; y <= 1; y++) site.level.setBlock(pos.above(y), WorldFluidKind.SEA.block().defaultBlockState(), Block.UPDATE_CLIENTS);
            for (EntityType<?> type : new EntityType<?>[] {EntityType.COD, EntityType.SQUID, EntityType.DOLPHIN, EntityType.SALMON}) {
                assertTrue(SpawnPlacements.isSpawnPositionOk(type, site.level, pos), type.toString());
                assertTrue(SpawnPlacements.checkSpawnRules(type, site.level, MobSpawnType.NATURAL, pos, site.level.random), type.toString());
            }
            for (int y = -1; y <= 1; y++) site.level.setBlock(pos.above(y), before, Block.UPDATE_CLIENTS);
        }
    }

    @Test
    void lavaHardensInIt(MinecraftServer server) {
        for (WorldFluidKind kind : KINDS) {
            try (FluidSite site = new FluidSite(server)) {
                site.set(0, 0, 0, kind.block());
                site.set(1, 0, 0, Blocks.LAVA);
                assertTrue(site.get(1, 0, 0).is(Blocks.OBSIDIAN), kind.toString());
            }
        }
    }

    @Test
    void bucketsOnlyTakeRiverWater(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            for (WorldFluidKind kind : WorldFluidKind.values()) {
                site.set(0, 0, 0, FluidSite.of(kind, 8));
                ServerPlayer player = lookingDown(site, new ItemStack(Items.BUCKET));
                ItemStack after = player.getMainHandItem().use(site.level, player, InteractionHand.MAIN_HAND).getObject();
                boolean isRiver = kind == WorldFluidKind.RIVER;
                assertEquals(isRiver, after.is(Items.WATER_BUCKET), kind.toString());
                assertEquals(isRiver ? Blocks.AIR : kind.block(), site.get(0, 0, 0).getBlock(), kind.toString());
                // Without a player it is a dispenser that asks.
                site.set(0, 0, 0, FluidSite.of(kind, 8));
                BlockState state = site.get(0, 0, 0);
                assertEquals(isRiver, !((WorldFluidBlock) kind.block()).pickupBlock(null, site.level, FluidSite.at(0, 0, 0), state).isEmpty());
                assertEquals(isRiver, site.get(0, 0, 0).isAir(), kind.toString());
            }
        } finally {
            TestPlayers.dismissAll();
        }
    }

    @Test
    void bottlesDoNotCleanDirtyWater(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            for (WorldFluidKind kind : WorldFluidKind.values()) {
                site.set(0, 0, 0, FluidSite.of(kind, 8));
                ServerPlayer player = lookingDown(site, new ItemStack(Items.GLASS_BOTTLE));
                player.gameMode.useItem(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                boolean isWaterBottle = player.getMainHandItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
                assertEquals(kind == WorldFluidKind.RIVER, isWaterBottle, kind.toString());
                assertTrue(site.get(0, 0, 0).is(kind.block()), "Nothing is used up");
            }
        } finally {
            TestPlayers.dismissAll();
        }
    }

    private static ServerPlayer lookingDown(FluidSite site, ItemStack stack) {
        ServerPlayer player = TestPlayers.holding(site.level, stack);
        player.moveTo(FluidSite.CENTER.getX() + 0.5, FluidSite.CENTER.getY() + 1.5, FluidSite.CENTER.getZ() + 0.5, 0, 90);
        return player;
    }

    /** Slabs and the like can stand in it, and the sea closes up when they are gone. */
    @Test
    void blocksCanStandInIt(MinecraftServer server) {
        try (FluidSite site = new FluidSite(server)) {
            fill(site, WorldFluidKind.SEA.block(), -5, 5);
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.OAK_SLAB));
            BlockPos floor = FluidSite.at(0, -1, 0);
            player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
            assertTrue(site.get(0, 0, 0).is(Blocks.OAK_SLAB) && site.get(0, 0, 0).getValue(SlabBlock.WATERLOGGED), site.get(0, 0, 0).toString());
            site.level.destroyBlock(FluidSite.at(0, 0, 0), false);
            site.flow(5);
            assertTrue(site.get(0, 0, 0).is(WorldFluidKind.SEA.block()), site.get(0, 0, 0).toString());
        } finally {
            TestPlayers.dismissAll();
        }
    }
}
