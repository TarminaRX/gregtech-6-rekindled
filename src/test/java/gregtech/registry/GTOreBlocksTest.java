package gregtech.registry;

import gregtech.GregTech;
import gregtech.TestLevels;
import gregtech.block.FallingOreBlock;
import gregtech.block.OreBlock;
import gregtech.block.OreKind;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs on a real Minecraft server with the mod loaded. */
@ExtendWith(EphemeralTestServerProvider.class)
class GTOreBlocksTest {
    /** Often enough to see every possible random result, for all practical purposes. */
    private static final int ATTEMPTS = 500;

    private final MaterialCatalog catalog = MaterialCatalog.get();

    @Test
    void registersEveryOreOfTheOriginal(MinecraftServer server) {
        // 618 materials in reference/oredict.json.gz for each of 23 normal, 23 small and 19 broken blocks.
        assertEquals(618 * 65, BuiltInRegistries.BLOCK.stream().filter(GTOreBlocksTest::isOre).count());
        assertEquals(65, GTOreBlocks.all().size());
        GTOreBlocks.all().forEach((type, blocks) -> {
            assertEquals(Set.copyOf(type.form().blockMaterials()),
                    Set.copyOf(blocks.keySet().stream().map(Material::name).toList()), type.path());
            blocks.values().forEach(block -> assertFalse(block.get() instanceof EntityBlock));
        });
    }

    @Test
    void blocksCarryTheNumbersOfTheirType(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Explosion explosion = new Explosion(level, null, 0, 0, 0, 1, false, Explosion.BlockInteraction.DESTROY);
        BlockState ore = ore("ore/end_stone/iron");
        assertEquals(3, ore.getDestroySpeed(level, BlockPos.ZERO));
        assertEquals(6, ore.getExplosionResistance(level, BlockPos.ZERO, explosion));
        assertEquals(SoundType.STONE, ore.getSoundType(level, BlockPos.ZERO, null));
        assertEquals(PushReaction.BLOCK, ore.getPistonPushReaction());
    }

    @Test
    void onlyLooseAndBrokenOresFall(MinecraftServer server) {
        for (String host : List.of("stone", "sandstone", "netherrack", "end_stone")) {
            assertInstanceOf(OreBlock.class, ore("ore/" + host + "/iron").getBlock());
            assertInstanceOf(FallingOreBlock.class, ore("broken_ore/" + host + "/iron").getBlock());
        }
        assertInstanceOf(OreBlock.class, ore("small_ore/marble/iron").getBlock());
        for (String host : List.of("gravel", "sand", "red_sand")) {
            assertInstanceOf(FallingOreBlock.class, ore("small_ore/" + host + "/iron").getBlock());
            assertInstanceOf(FallingOreBlock.class, ore("ore/" + host + "/iron").getBlock());
        }
    }

    @ParameterizedTest
    @CsvSource({
            "ore/stone/iron,        broken_ore/stone/iron,     ore/stone/iron",
            "ore/end_stone/iron,    broken_ore/end_stone/iron, ore/end_stone/iron",
            "ore/sand/iron,         ore/sand/iron,             ore/sand/iron",
            "broken_ore/stone/iron, broken_ore/stone/iron,     broken_ore/stone/iron",
    })
    void dropsRubbleOrItself(String ore, String plainDrop, String silkTouchDrop, MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(List.of("1 " + plainDrop), drops(level, ore, pickaxe(level)));
        assertEquals(List.of("1 " + silkTouchDrop), drops(level, ore, pickaxe(level, Enchantments.SILK_TOUCH)));
    }

    @ParameterizedTest
    @CsvSource({"ore/stone/iron", "ore/netherrack/iron", "ore/gravel/iron"})
    void fortuneGivesRawOreEvenWithSilkTouch(String ore, MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Set<String> expected = Set.of("1 ore_raw/iron", "2 ore_raw/iron", "3 ore_raw/iron", "4 ore_raw/iron");
        assertEquals(expected, repeatedDrops(level, ore, pickaxe(level, Enchantments.FORTUNE)));
        assertEquals(expected, repeatedDrops(level, ore,
                pickaxe(level, Enchantments.FORTUNE, Enchantments.SILK_TOUCH)));
    }

    @Test
    void fortuneDoesNothingToRubble(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(Set.of("1 broken_ore/stone/iron"),
                repeatedDrops(level, "broken_ore/stone/iron", pickaxe(level, Enchantments.FORTUNE)));
    }

    @Test
    void everyOreHasDrops(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        GTOreBlocks.all().forEach((type, blocks) -> blocks.values().forEach(block -> {
            List<ItemStack> drops = Block.getDrops(
                    block.get().defaultBlockState(), level, BlockPos.ZERO, null, null, pickaxe(level));
            // Small ores have a test of their own, and nothing but a drill gets anything out of bedrock.
            if (type.kind() != OreKind.SMALL) assertEquals(type.isUnbreakable() ? 0 : 1, drops.size(), block.getId().toString());
        }));
    }

    @ParameterizedTest
    @CsvSource({
            "ore/stone/iron,            0, 1",
            "ore/gravel/iron,           0, 1",
            "ore/end_stone/iron,        2, 5",
            "broken_ore/end_stone/iron, 0, 0",
            "ore/basalt/iron,           0, 1",
            "small_ore/basalt/iron,     1, 3",
    })
    void givesExperienceEvenWithSilkTouch(String ore, int lowest, int highest, MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        ItemStack tool = pickaxe(level, Enchantments.SILK_TOUCH);
        Set<Integer> seen = new TreeSet<>();
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            BlockDropsEvent event = new BlockDropsEvent(
                    level, BlockPos.ZERO, ore(ore), null, new ArrayList<>(), null, tool);
            seen.add(NeoForge.EVENT_BUS.post(event).getDroppedExperience());
        }
        Set<Integer> expected = new TreeSet<>();
        for (int amount = lowest; amount <= highest; amount++) expected.add(amount);
        assertEquals(expected, seen);
    }

    @ParameterizedTest
    @CsvSource({
            // ore,                      weakest pickaxe that works, strongest that does not
            "ore/stone/coal,             wooden_pickaxe,    air",
            "broken_ore/stone/iron,      stone_pickaxe,     golden_pickaxe",
            "ore/stone/iron,             iron_pickaxe,      stone_pickaxe",
            "ore/stone/diamond,          diamond_pickaxe,   iron_pickaxe",
            "ore/stone/iridium,          netherite_pickaxe, diamond_pickaxe",
            "broken_ore/stone/adamantium, netherite_pickaxe, diamond_pickaxe",
            "ore/stone/adamantium,       air,               netherite_pickaxe",
    })
    void rockNeedsAGoodEnoughPickaxe(String ore, String weakest, String tooWeak, MinecraftServer server) {
        BlockState state = ore(ore);
        assertTrue(state.requiresCorrectToolForDrops());
        assertFalse(vanillaStack(tooWeak).isCorrectToolForDrops(state));
        if (!weakest.equals("air")) assertTrue(vanillaStack(weakest).isCorrectToolForDrops(state));
    }

    @Test
    void looseOresNeedNoToolButAShovelIsFaster(MinecraftServer server) {
        BlockState ore = ore("ore/gravel/adamantium");
        assertFalse(ore.requiresCorrectToolForDrops());
        assertTrue(new ItemStack(Items.WOODEN_SHOVEL).getDestroySpeed(ore) > 1);
        assertEquals(1, new ItemStack(Items.DIAMOND_PICKAXE).getDestroySpeed(ore));
    }

    @Test
    void someOresWithstandMonsters(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        EnderDragon dragon = new EnderDragon(EntityType.ENDER_DRAGON, level);
        WitherBoss wither = new WitherBoss(EntityType.WITHER, level);
        assertFalse(ore("ore/end_stone/iron").canEntityDestroy(level, BlockPos.ZERO, dragon));
        assertFalse(ore("broken_ore/end_stone/iron").canEntityDestroy(level, BlockPos.ZERO, dragon));
        assertFalse(ore("ore/stone/silver").canEntityDestroy(level, BlockPos.ZERO, dragon));
        assertTrue(ore("ore/stone/iron").canEntityDestroy(level, BlockPos.ZERO, dragon));
        assertFalse(ore("ore/stone/gold").canEntityDestroy(level, BlockPos.ZERO, wither));
        assertTrue(ore("ore/end_stone/iron").canEntityDestroy(level, BlockPos.ZERO, wither));
    }

    @Test
    void blocksAndItemsHaveTheCommonTags(MinecraftServer server) {
        for (String path : List.of("ore/stone/iron", "ore/red_sand/iron", "broken_ore/netherrack/iron")) {
            BlockState state = ore(path);
            ItemStack stack = new ItemStack(state.getBlock());
            for (String tag : List.of("ores", "ores/iron")) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("c", tag);
                assertTrue(state.is(TagKey.create(Registries.BLOCK, id)), path);
                assertTrue(stack.is(TagKey.create(Registries.ITEM, id)), path);
            }
        }
        assertTrue(ore("ore/stone/iron").is(BlockTags.MINEABLE_WITH_PICKAXE));
        assertTrue(ore("ore/sand/iron").is(BlockTags.MINEABLE_WITH_SHOVEL));
    }

    @Test
    void lookupKnowsWhatOresAreMadeOf(MinecraftServer server) {
        ItemStack stack = new ItemStack(ore("broken_ore/end_stone/iron").getBlock());
        assertEquals(new MaterialItemLookup.Content(catalog.form("oreEndstone"), catalog.material("Iron")),
                MaterialItemLookup.contentOf(stack).orElseThrow());
    }

    private static boolean isOre(Block block) {
        return block instanceof OreBlock || block instanceof FallingOreBlock;
    }

    private static BlockState ore(String path) {
        return BuiltInRegistries.BLOCK.getOptional(GregTech.id(path)).orElseThrow().defaultBlockState();
    }

    private static ItemStack vanillaStack(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(path));
        return new ItemStack(item);
    }

    /** A diamond pickaxe with level 3 of each enchantment. */
    @SafeVarargs
    private static ItemStack pickaxe(ServerLevel level, ResourceKey<Enchantment>... enchantments) {
        ItemStack stack = new ItemStack(Items.DIAMOND_PICKAXE);
        for (ResourceKey<Enchantment> key : enchantments) {
            Holder<Enchantment> enchantment = level.registryAccess().holderOrThrow(key);
            stack.enchant(enchantment, 3);
        }
        return stack;
    }

    private static List<String> drops(ServerLevel level, String ore, ItemStack tool) {
        return Block.getDrops(ore(ore), level, BlockPos.ZERO, null, null, tool).stream()
                .map(stack -> stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath())
                .toList();
    }

    private static Set<String> repeatedDrops(ServerLevel level, String ore, ItemStack tool) {
        Set<String> seen = new TreeSet<>();
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) seen.addAll(drops(level, ore, tool));
        return seen;
    }
}
