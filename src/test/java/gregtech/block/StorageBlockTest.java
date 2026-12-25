package gregtech.block;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTStorageBlocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class StorageBlockTest {
    @Test
    void everyCombinationOfTheOriginalExists(MinecraftServer server) {
        assertEquals(6 + 2 * 6, GTStorageBlocks.all().size());
        Set<String> twins = new TreeSet<>();
        GTStorageBlocks.all().forEach((form, blocks) -> {
            List<Material> ofVanilla = MaterialCatalog.get().materialsWithBlock(form).filter(material -> !blocks.containsKey(material)).toList();
            ofVanilla.forEach(material -> twins.add(form.name() + " " + material.name()));
            assertEquals(MaterialCatalog.get().materialsWithBlock(form).count(), blocks.size() + ofVanilla.size());
            blocks.forEach((material, block) -> {
                ItemStack stack = block.toStack();
                assertEquals(Optional.of(new Content(form, material)), MaterialItemLookup.contentOf(stack));
                assertEquals(form.stackSize(), stack.getMaxStackSize());
                assertEquals(1, block.get().getStateDefinition().getPossibleStates().size());
            });
        });
        assertEquals(Set.of("blockIngot Iron", "blockIngot Gold", "blockGem Diamond", "blockGem Emerald", "blockGem Lapis", "blockGem Coal",
                "blockDust Redstone", "blockDust Soulsand"), twins);
        assertEquals("storage/plate_gem/diamond", id(block("blockPlateGem", "Diamond")));
        assertEquals("crate/ingot/bronze", id(block("crateGtIngot", "Bronze")));
        assertEquals("crate_64/plate_gem/diamond", id(block("crateGt64PlateGem", "Diamond")));
    }

    @Test
    void vanillaBlocksStandForTheOriginals(MinecraftServer server) {
        assertTrue(MaterialItemLookup.stack("blockIngot", material("Iron"), 1).is(Items.IRON_BLOCK));
        assertTrue(MaterialItemLookup.stack("blockGem", material("Diamond"), 1).is(Items.DIAMOND_BLOCK));
        assertTrue(MaterialItemLookup.stack("blockDust", material("Redstone"), 1).is(Items.REDSTONE_BLOCK));
    }

    @Test
    void hardnessFollowsTheMaterialButNotForCrates(MinecraftServer server) {
        // Steel has a quality of 2, tungsten carbide one of 4.
        check("blockRaw", "Steel", 1.5F * 3, 4.5F * 3, SoundType.GRAVEL);
        check("blockIngot", "Steel", 3, 9, SoundType.METAL);
        check("blockDust", "Steel", 1, 4.5F, SoundType.SAND);
        check("blockDust", "TungstenCarbide", 0.5F * 3, 4.5F * 3, SoundType.SAND);
        check("crateGt64Ingot", "TungstenCarbide", 1, 0.2F, SoundType.WOOD);
        check("blockDust", "Coal", 1, 0, SoundType.SAND);
        check("blockGem", "Lignite", 1.5F, 4.5F, SoundType.STONE);
    }

    private static void check(String form, String material, float hardness, float resistance, SoundType sound) {
        BlockState state = block(form, material).defaultBlockState();
        assertEquals(hardness, state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), form + material);
        assertEquals(resistance, state.getBlock().getExplosionResistance(), form + material);
        assertEquals(sound, state.getSoundType(null, BlockPos.ZERO, null));
    }

    @Test
    void toolsAndBeacons(MinecraftServer server) {
        BlockState ingots = block("blockIngot", "Steel").defaultBlockState();
        assertTrue(ingots.is(BlockTags.MINEABLE_WITH_PICKAXE) && ingots.is(BlockTags.NEEDS_IRON_TOOL) && ingots.is(BlockTags.BEACON_BASE_BLOCKS));
        assertTrue(ingots.requiresCorrectToolForDrops());
        BlockState dust = block("blockDust", "Steel").defaultBlockState();
        assertTrue(dust.is(BlockTags.MINEABLE_WITH_SHOVEL) && !dust.requiresCorrectToolForDrops() && !dust.is(BlockTags.BEACON_BASE_BLOCKS));
        BlockState crate = block("crateGtIngot", "Adamantium").defaultBlockState();
        assertTrue(crate.is(BlockTags.MINEABLE_WITH_AXE) && !crate.requiresCorrectToolForDrops() && !crate.is(BlockTags.WITHER_IMMUNE));
        assertFalse(block("blockRaw", "Iron").defaultBlockState().is(BlockTags.BEACON_BASE_BLOCKS));
        assertTrue(block("blockIngot", "Bedrockium").defaultBlockState().is(BlockTags.WITHER_IMMUNE));
        // Nothing of vanilla is good enough for level 5 and above.
        BlockState infinity = block("blockIngot", "Infinity").defaultBlockState();
        assertFalse(new ItemStack(Items.NETHERITE_PICKAXE).isCorrectToolForDrops(infinity));
    }

    @Test
    void theyDropThemselves(MinecraftServer server) {
        TestSite.on(server, site -> {
            StorageBlock block = block("blockIngot", "Bronze");
            site.level.setBlockAndUpdate(site.center(), block.defaultBlockState());
            List<ItemStack> drops = Block.getDrops(site.level.getBlockState(site.center()), site.level, site.center(), null);
            assertEquals(1, drops.size());
            assertTrue(drops.getFirst().is(block.asItem()));
        });
    }

    @Test
    void looseOnesFall(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (String form : List.of("blockDust", "crateGtIngot", "blockIngot")) {
                BlockPos pos = site.center().above(2);
                StorageBlock block = block(form, "Bronze");
                site.level.setBlockAndUpdate(pos, block.defaultBlockState());
                block.tick(block.defaultBlockState(), site.level, pos, site.level.random);
                List<FallingBlockEntity> falling = site.level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(pos).inflate(1));
                assertEquals(form.equals("blockIngot") ? 0 : 1, falling.size(), form);
                assertEquals(!falling.isEmpty(), site.level.isEmptyBlock(pos));
                falling.forEach(entity -> {
                    CompoundTag saved = entity.saveWithoutId(new CompoundTag());
                    assertEquals(2, saved.getFloat("FallHurtAmount"));
                    assertEquals(40, saved.getInt("FallHurtMax"));
                    entity.discard();
                });
                site.level.removeBlock(pos, false);
            }
        });
    }

    @Test
    void alkaliMetalsExplodeInWaterAndCoalDustNextToFire(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertTrue(explodes(site, "blockIngot", "Sodium", Blocks.WATER.defaultBlockState()));
            assertFalse(explodes(site, "blockIngot", "Bronze", Blocks.WATER.defaultBlockState()));
            BlockState fire = Blocks.FIRE.defaultBlockState();
            assertTrue(explodes(site, "blockDust", "Coal", fire));
            assertFalse(explodes(site, "blockGem", "Lignite", fire));
            assertFalse(explodes(site, "crateGtDust", "Coal", fire));
        });
    }

    private static boolean explodes(TestSite site, String form, String material, BlockState neighbour) {
        BlockPos pos = site.center();
        StorageBlock block = block(form, material);
        site.level.setBlock(pos.below(), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        site.level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        site.level.setBlock(pos.east(), neighbour, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        block.tick(block.defaultBlockState(), site.level, pos, site.level.random);
        boolean isGone = !site.level.getBlockState(pos).is(block);
        site.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        site.level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return isGone;
    }

    @Test
    void burnsLikeItsMaterialAndCratesLikeWood(MinecraftServer server) {
        assertEquals(100, flammability("crateGtIngot", "Bronze"));
        assertEquals(100, flammability("blockDust", "Coal"));
        assertEquals(0, flammability("blockIngot", "Bronze"));
    }

    private static int flammability(String form, String material) {
        StorageBlock block = block(form, material);
        return block.getFlammability(block.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP);
    }

    @Test
    void whatWouldMeltCannotBePlaced(MinecraftServer server) {
        TestSite.on(server, site -> {
            assertTrue(places(site, "blockIngot", "Bronze").isEmpty());
            assertEquals(1, places(site, "blockIngot", "Mercury").size());
            assertTrue(places(site, "crateGtIngot", "Mercury").isEmpty());
        });
    }

    /** What the player is told. */
    private static List<String> places(TestSite site, String form, String material) {
        StorageBlock block = block(form, material);
        List<String> messages = new ArrayList<>();
        site.level.setBlockAndUpdate(site.center().below(), Blocks.BEDROCK.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(block), messages::add);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center().below(), false);
        InteractionResult result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        assertEquals(messages.isEmpty(), result.consumesAction());
        assertEquals(messages.isEmpty(), site.level.getBlockState(site.center()).is(block));
        site.level.removeBlock(site.center(), false);
        return messages;
    }

    private static Material material(String name) {
        return MaterialCatalog.get().material(name);
    }

    private static StorageBlock block(String form, String material) {
        return GTStorageBlocks.find(MaterialCatalog.get().form(form), material(material)).orElseThrow().get();
    }

    private static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }
}
