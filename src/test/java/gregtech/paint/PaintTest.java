package gregtech.paint;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.block.building.BuildingKind;
import gregtech.block.building.ColoredSlabBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.TestSite;
import gregtech.machine.extender.ExtenderBlockEntity;
import gregtech.recipe.BathRecipes;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTExtenders;
import gregtech.registry.GTFluids;
import gregtech.registry.GTGround;
import gregtech.registry.GTMortars;
import gregtech.registry.GTPaint;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cans of paint, everything they work on, and what becomes of the paint. */
@ExtendWith(EphemeralTestServerProvider.class)
class PaintTest {
    private static final int RED = 0xFF0000;
    private static final int BLUE = 0x0000FF;
    private static final int RED_AND_BLUE = 0x7F007F;
    private static final int FULL = PaintCanItem.PAINT;

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.getOptional(GregTech.id(path)).orElseThrow();
    }

    private static ItemStack can(DyeColor color) {
        return new ItemStack(GTPaint.can(color));
    }

    private static ItemStack remover() {
        return GTPaint.REMOVER.toStack();
    }

    private static ServerPlayer click(TestSite site, ItemStack held, BlockPos pos, Direction side) {
        ServerPlayer player = TestPlayers.holding(site.level, held);
        player.setPos(Vec3.atBottomCenterOf(pos.west(3)));
        player.gameMode.useItemOn(player, site.level, held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(side, 0.5), side, pos, false));
        return player;
    }

    /** What is left in the can afterwards. */
    private static int spray(TestSite site, ItemStack can) {
        return click(site, can, site.center(), Direction.UP).getMainHandItem().getOrDefault(GTBuildingBlocks.SPRAY_LEFT, FULL);
    }

    private static Integer color(TestSite site) {
        return Painting.colorAt(site.level, site.center(), site.level.getBlockState(site.center()));
    }

    private static List<ItemStack> drops(TestSite site) {
        BlockPos pos = site.center();
        return site.level.getBlockState(pos).getDrops(new LootParams.Builder(site.level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.NETHERITE_PICKAXE))
                .withOptionalParameter(LootContextParams.BLOCK_ENTITY, site.level.getBlockEntity(pos)));
    }

    /** Counted in the source of the original: every class with its class for paint that does not refuse it. */
    @Test
    void theSameBlocksAsInTheOriginalTakePaint(MinecraftServer server) {
        List<MachineDefinition> takers = MachineDefinitions.matching(machine -> Paintables.takesPaint(machine.originalClass()));
        assertEquals(3914, takers.size());
        for (Block block : List.of(Blocks.STONE, block("ore/stone/iron"), block("resin_hole/rubber"))) assertFalse(Paintables.contains(block), block.toString());
        assertTrue(Paintables.all().size() >= 3292, "Only " + Paintables.all().size());
    }

    /** Paints, breaks and cleans every single one. */
    @Test
    void everyBlockKeepsItsPaint(MinecraftServer server) {
        TreeSet<String> mistakes = new TreeSet<>();
        List<Block> withoutEntity = new ArrayList<>();
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            for (Block block : Paintables.all()) {
                site.level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                BlockState state = site.level.getBlockState(pos);
                if (!state.is(block)) {
                    site.level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                if (!site.level.getBlockState(pos).is(block)) {
                    mistakes.add("not there: " + block);
                    continue;
                }
                if (site.level.getBlockEntity(pos) == null) withoutEntity.add(block);
                boolean isRed = Paintables.colorOf(block) == RED;
                boolean isFoam = block == GTBuildingBlocks.OWNED_FOAM.get();
                if (!isFoam && color(site) != null) mistakes.add("painted already: " + block);
                Painting.paint(site.level, pos, DyeColor.RED);
                if (!isFoam && !isRed && (color(site) == null || color(site) != RED)) mistakes.add("not red: " + block);
                Painting.paint(site.level, pos, DyeColor.BLUE);
                if (!isFoam && (color(site) == null || color(site) != (isRed ? BLUE : RED_AND_BLUE))) mistakes.add("does not mix: " + block);
                Integer color = color(site);
                for (ItemStack drop : drops(site)) {
                    if (drop.is(block.asItem()) && !color.equals(Painting.colorOf(drop))) mistakes.add("the item loses it: " + block);
                }
                if (!Painting.strip(site.level, pos)) mistakes.add("does not come off: " + block);
                if (Painting.strip(site.level, pos)) mistakes.add("comes off twice: " + block);
                if (!isFoam && color(site) != null) mistakes.add("something is left: " + block);
                for (ItemStack drop : drops(site)) if (!isFoam && drop.has(GTPaint.PAINT_ON_ITEM)) mistakes.add("the item is still painted: " + block);
            }
        });
        assertTrue(withoutEntity.size() >= 126, "Only " + withoutEntity.size() + " have to ask the chunk");
        assertEquals("", String.join("\n", mistakes.stream().limit(40).toList()), mistakes.size() + " mistakes");
    }

    @Test
    void cansGetEmpty(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), block("fluid_pipe/medium/bronze").defaultBlockState());
            assertEquals(FULL - 10, spray(site, can(DyeColor.RED)));
            assertEquals(FULL, spray(site, can(DyeColor.RED)), "The same colour changes nothing");
            assertEquals(RED, color(site));
            assertEquals(FULL - 10, spray(site, can(DyeColor.BLUE)));
            assertEquals(RED_AND_BLUE, color(site));
            assertEquals(FULL, spray(site, can(DyeColor.BLUE).copyWithCount(2)), "Not when stacked");

            ItemStack last = remover();
            last.set(GTBuildingBlocks.SPRAY_LEFT, 10);
            assertTrue(click(site, last, site.center(), Direction.UP).getMainHandItem().is(GTBuildingBlocks.EMPTY_CAN));
            assertNull(color(site));
            ServerPlayer creative = TestPlayers.holding(site.level, can(DyeColor.RED));
            creative.setGameMode(GameType.CREATIVE);
            creative.gameMode.useItemOn(creative, site.level, creative.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false));
            assertEquals(RED, color(site));
            assertFalse(creative.getMainHandItem().has(GTBuildingBlocks.SPRAY_LEFT));
        });
    }

    /** The colour of the material counts as well: what is painted in it already looks the same. */
    @Test
    void theColorOfTheMaterialIsNoPaint(MinecraftServer server) {
        TestSite.on(server, site -> {
            Block white = Paintables.all().stream()
                    .filter(block -> Paintables.colorOf(block) == 0xFFFFFF && block.defaultBlockState().hasBlockEntity()).findFirst().orElseThrow();
            site.level.setBlockAndUpdate(site.center(), white.defaultBlockState());
            assertEquals(FULL, spray(site, can(DyeColor.WHITE)));
            assertEquals(FULL - 10, spray(site, can(DyeColor.RED)));
            assertEquals(RED, color(site));
        });
    }

    @Test
    void otherBlocksBecomeAnotherBlock(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            Map<Block, Block> red = Map.of(Blocks.WHITE_WOOL, Blocks.RED_WOOL, Blocks.GLASS, Blocks.RED_STAINED_GLASS, Blocks.GLASS_PANE, Blocks.RED_STAINED_GLASS_PANE,
                    Blocks.TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.BLUE_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.GRAY_CONCRETE, Blocks.RED_CONCRETE,
                    GTBuildingBlocks.block(BuildingKind.CONCRETE, DyeColor.LIME).get(), GTBuildingBlocks.block(BuildingKind.CONCRETE, DyeColor.RED).get());
            red.forEach((from, to) -> {
                site.level.setBlockAndUpdate(pos, from.defaultBlockState());
                assertEquals(FULL - 10, spray(site, can(DyeColor.RED)), from.toString());
                assertTrue(site.level.getBlockState(pos).is(to), from.toString());
                assertEquals(FULL, spray(site, can(DyeColor.RED)));
            });
            BlockState slab = GTBuildingBlocks.slab(BuildingKind.ASPHALT, DyeColor.BLACK).get().defaultBlockState().setValue(ColoredSlabBlock.SIDE, Direction.EAST);
            site.level.setBlockAndUpdate(pos, slab);
            spray(site, can(DyeColor.CYAN));
            assertEquals(GTBuildingBlocks.slab(BuildingKind.ASPHALT, DyeColor.CYAN).get().defaultBlockState().setValue(ColoredSlabBlock.SIDE, Direction.EAST), site.level.getBlockState(pos));

            Map.of(Blocks.RED_STAINED_GLASS, Blocks.GLASS, Blocks.LIME_STAINED_GLASS_PANE, Blocks.GLASS_PANE, Blocks.PINK_TERRACOTTA, Blocks.TERRACOTTA,
                    Blocks.RED_WOOL, Blocks.RED_WOOL).forEach((from, to) -> {
                        site.level.setBlockAndUpdate(pos, from.defaultBlockState());
                        spray(site, remover());
                        assertTrue(site.level.getBlockState(pos).is(to), from.toString());
                    });
        });
    }

    @Test
    void grassHasSixColors(MinecraftServer server) {
        TestSite.on(server, site -> {
            int changed = 0;
            for (DyeColor color : DyeColor.values()) {
                site.level.setBlockAndUpdate(site.center(), Blocks.GRASS_BLOCK.defaultBlockState());
                if (spray(site, can(color)) == FULL) continue;
                changed++;
                assertTrue(site.level.getBlockState(site.center()).is(GTGround.GRASSES.get(color).block().get()));
                spray(site, can(DyeColor.BROWN));
                assertTrue(site.level.getBlockState(site.center()).is(GTGround.GRASSES.get(DyeColor.BROWN).block().get()));
                spray(site, remover());
                assertTrue(site.level.getBlockState(site.center()).is(Blocks.GRASS_BLOCK));
            }
            assertEquals(6, changed);
        });
    }

    @Test
    void animalsTakeFiveTimesAsMuch(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, can(DyeColor.RED));
            Sheep sheep = EntityType.SHEEP.create(site.level);
            player.interactOn(sheep, InteractionHand.MAIN_HAND);
            assertEquals(DyeColor.RED, sheep.getColor());
            assertEquals(FULL - 50, player.getMainHandItem().get(GTBuildingBlocks.SPRAY_LEFT));
            player.interactOn(sheep, InteractionHand.MAIN_HAND);
            sheep.setSheared(true);
            sheep.setColor(DyeColor.WHITE);
            player.interactOn(sheep, InteractionHand.MAIN_HAND);
            assertEquals(FULL - 50, player.getMainHandItem().get(GTBuildingBlocks.SPRAY_LEFT));
            Wolf wolf = EntityType.WOLF.create(site.level);
            player.setItemInHand(InteractionHand.MAIN_HAND, can(DyeColor.LIME));
            player.interactOn(wolf, InteractionHand.MAIN_HAND);
            assertFalse(player.getMainHandItem().has(GTBuildingBlocks.SPRAY_LEFT));
            wolf.setTame(true, false);
            player.interactOn(wolf, InteractionHand.MAIN_HAND);
            assertEquals(DyeColor.LIME, wolf.getCollarColor());
        });
    }

    /** With a block entity and without one. */
    @Test
    void placingAndBreakingKeepIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            for (Block block : List.of(block("fluid_pipe/medium/bronze"), GTMortars.all().iterator().next().get())) {
                site.level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                ItemStack painted = Painting.painted(new ItemStack(block), DyeColor.RED);
                assertFalse(ItemStack.isSameItemSameComponents(painted, new ItemStack(block)));
                click(site, painted, pos.below(), Direction.UP);
                assertTrue(site.level.getBlockState(pos).is(block), block.toString());
                assertEquals(RED, color(site), block.toString());
                BlockEntity entity = site.level.getBlockEntity(pos);
                if (entity != null) assertNull(entity.components().get(GTPaint.PAINT_ON_ITEM.get()));
                PaintEvents.afterTick(new LevelTickEvent.Post(() -> true, site.level));

                ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(Items.NETHERITE_PICKAXE));
                BlockState state = site.level.getBlockState(pos);
                assertTrue(site.level.removeBlock(pos, false));
                List<ItemStack> drops = site.itemsDroppedBy(() -> state.getBlock().playerDestroy(site.level, player, pos, state, entity, player.getMainHandItem()))
                        .stream().map(item -> item.getItem()).toList();
                assertEquals(1, drops.size(), block.toString());
                assertTrue(ItemStack.isSameItemSameComponents(Painting.painted(new ItemStack(block), DyeColor.RED), drops.getFirst()), block.toString());

                click(site, new ItemStack(block), pos.below(), Direction.UP);
                assertTrue(site.level.getBlockState(pos).is(block));
                assertNull(color(site), "Nothing is left of the last one");
                site.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        });
    }

    @Test
    void savingAndSendingKeepIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, block("fluid_pipe/medium/bronze").defaultBlockState());
            BlockEntity block = site.level.getBlockEntity(pos);
            CompoundTag plain = block.saveWithFullMetadata(site.level.registryAccess());
            assertTrue(Painting.paint(site.level, pos, DyeColor.PINK));
            Paint paint = Painting.of(block);
            CompoundTag saved = block.saveWithFullMetadata(site.level.registryAccess());
            assertEquals(paint, Painting.of(BlockEntity.loadStatic(pos, block.getBlockState(), saved, site.level.registryAccess())));
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), site.level.registryAccess());
            new Painting.SyncHandler().write(buffer, paint, true);
            assertEquals(paint, new Painting.SyncHandler().read(block, buffer, null));
            Painting.strip(site.level, pos);
            assertEquals(plain, block.saveWithFullMetadata(site.level.registryAccess()));

            ChunkPaints chunk = new ChunkPaints(Map.of(pos.asLong(), new ChunkPaints.Entry(Blocks.STONE, paint)));
            assertEquals(chunk, ChunkPaints.CODEC.parse(NbtOps.INSTANCE, ChunkPaints.CODEC.encodeStart(NbtOps.INSTANCE, chunk).getOrThrow()).getOrThrow());
        });
    }

    private static Optional<MachineRecipe> bathe(ItemStack item, String fluid, int amount) {
        return BathRecipes.BATH.find(null, new MachineInputs(List.of(item), List.of(new FluidStack(GTFluids.get(fluid), amount))));
    }

    @Test
    void bathsPaintItems(MinecraftServer server) {
        for (String path : List.of("fluid_pipe/medium/bronze", "machine/oven/bronze")) {
            Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(GregTech.id(path));
            if (block.isEmpty()) continue;
            ItemStack plain = new ItemStack(block.get(), 5);
            MachineRecipe recipe = bathe(plain, "dye.chemical.red", 18).orElseThrow();
            ItemStack red = recipe.outputs().getFirst().item();
            assertEquals(1, red.getCount());
            assertEquals(RED, Painting.colorOf(red));
            assertEquals(18, recipe.fluidInputs().getFirst().getAmount());
            assertEquals(512, recipe.duration());
            assertTrue(bathe(plain, "dye.chemical.red", 17).isEmpty());
            assertTrue(bathe(red, "dye.chemical.red", 1000).isEmpty());
            assertEquals(RED_AND_BLUE, Painting.colorOf(bathe(red, "indigo", 1000).orElseThrow().outputs().getFirst().item()));
            assertTrue(bathe(plain, "chlorine", 1000).isEmpty());
            MachineRecipe bleach = bathe(red, "chlorine", 125).orElseThrow();
            assertTrue(ItemStack.isSameItemSameComponents(plain, bleach.outputs().getFirst().item()));
            assertTrue(BathRecipes.BATH.accepts(null, plain));
        }
    }

    @Test
    void foamIsPaintAsWell(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), block("fluid_pipe/medium/bronze").defaultBlockState());
            click(site, GTBuildingBlocks.cans().get(1102).toStack(), site.center(), Direction.UP);
            assertEquals(RED, color(site), "Foam has the colour of its can");
            spray(site, can(DyeColor.BLUE));
            assertEquals(RED_AND_BLUE, color(site), "and mixes with paint");
            ItemStack drop = drops(site).getFirst();
            assertEquals(RED_AND_BLUE, Painting.colorOf(drop));
            spray(site, remover());
            assertEquals(Paintables.colorOf(site.level.getBlockState(site.center()).getBlock()), color(site), "Without paint it looks like the pipe");
            assertEquals(FULL, spray(site, remover()));
            spray(site, can(DyeColor.BLUE));
            assertEquals(BLUE, color(site), "and nothing mixes");
            assertNotNull(Painting.stripped(drop).get(GTBuildingBlocks.FOAM_ON_ITEM));
        });
    }

    /** The original has one colour for both, so foam replaces the paint below it and takes all of it away in the end. */
    @Test
    void foamReplacesPaintAndTakesItAway(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), block("fluid_pipe/medium/bronze").defaultBlockState());
            spray(site, can(DyeColor.BLUE));
            click(site, GTBuildingBlocks.cans().get(1102).toStack(), site.center(), Direction.UP);
            assertEquals(RED, color(site));
            spray(site, can(DyeColor.BLUE));
            assertEquals(RED_AND_BLUE, color(site));
            click(site, GTBuildingBlocks.cans().get(1198).toStack(), site.center(), Direction.UP);
            assertEquals(RED_AND_BLUE, color(site), "Drying changes nothing");
            click(site, GTBuildingBlocks.cans().get(1196).toStack(), site.center(), Direction.UP);
            assertNull(color(site));
            assertNull(Painting.at(site.level, site.center()));
        });
    }

    @Test
    void theRemoverGoesThroughExtenders(MinecraftServer server) {
        TestSite.on(server, site -> {
            var extender = GTExtenders.all().values().stream().map(block -> block.get())
                    .filter(block -> block.modes().relaysEverything()).findFirst().orElseThrow();
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, extender.defaultBlockState());
            for (Direction side : Direction.values()) {
                Direction target = ((ExtenderBlockEntity) site.level.getBlockEntity(pos)).targetOf(side);
                if (target == null || target == side) continue;
                site.level.setBlockAndUpdate(pos.relative(target), Blocks.RED_STAINED_GLASS.defaultBlockState());
                click(site, remover(), pos, side);
                assertTrue(site.level.getBlockState(pos.relative(target)).is(Blocks.GLASS), extender + " " + side);
                return;
            }
            throw new AssertionError("It leads nowhere");
        });
    }
}
