package gregtech.registry;

import gregtech.GregTech;
import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The numbers were worked out by hand from {@code Loader_Rocks} and {@code BlockRockOres}. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class GTRocksTest {

    @ParameterizedTest
    @CsvSource({
            // block,                         hardness, resistance, weakest pickaxe, too weak
            "stone/granite_black,             4.5,      36,         diamond_pickaxe, iron_pickaxe",
            "cobblestone/granite_red,         4.5,      36,         diamond_pickaxe, iron_pickaxe",
            "stone/basalt,                    3,        18,         iron_pickaxe,    stone_pickaxe",
            "stone/granite,                   1.5,      12,         stone_pickaxe,   wooden_pickaxe",
            "mossy_cobblestone/limestone,     0.75,     4.5,        wooden_pickaxe,  air",
            "rock_ore/coal,                   0.75,     6,          wooden_pickaxe,  air",
            "rock_ore/bauxite,                3,        6,          iron_pickaxe,    stone_pickaxe",
    })
    void rocksHaveTheirNumbers(String path, float hardness, float resistance, String weakest, String tooWeak, MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Explosion explosion = new Explosion(level, null, 0, 0, 0, 1, false, Explosion.BlockInteraction.DESTROY);
        BlockState state = block(path).defaultBlockState();
        assertEquals(hardness, state.getDestroySpeed(level, BlockPos.ZERO), 1e-5F);
        assertEquals(resistance, state.getExplosionResistance(level, BlockPos.ZERO, explosion), 1e-5F);
        assertTrue(vanilla(weakest).isCorrectToolForDrops(state));
        assertFalse(vanilla(tooWeak).isCorrectToolForDrops(state));
    }

    @Test
    void stoneCrumblesUnlessSilkTouched(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(Set.of("1 cobblestone/marble"), drops(level, "stone/marble", null, 0));
        assertEquals(Set.of("1 stone/marble"), drops(level, "stone/marble", Enchantments.SILK_TOUCH, 1));
        assertEquals(Set.of("1 mossy_cobblestone/marble"), drops(level, "mossy_cobblestone/marble", null, 0));
    }

    @Test
    void rockOresGiveTwoOrMorePieces(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(Set.of("2 ore_raw/coal"), drops(level, "rock_ore/coal", null, 0));
        assertEquals(Set.of("2 ore_raw/coal", "3 ore_raw/coal", "4 ore_raw/coal", "5 ore_raw/coal"),
                drops(level, "rock_ore/coal", Enchantments.FORTUNE, 1));
        assertEquals(8, drops(level, "rock_ore/coal", Enchantments.FORTUNE, 3).size());
        assertEquals(Set.of("1 rock_ore/coal"), drops(level, "rock_ore/coal", Enchantments.SILK_TOUCH, 1));
    }

    @Test
    void someRockOresBurn(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(30, block("rock_ore/oil_shale").defaultBlockState().getFlammability(level, BlockPos.ZERO, Direction.UP));
        assertEquals(0, block("rock_ore/salt").defaultBlockState().getFlammability(level, BlockPos.ZERO, Direction.UP));
    }

    @Test
    void theGameTreatsThemLikeStone(MinecraftServer server) {
        assertTrue(block("stone/shale").defaultBlockState().is(BlockTags.BASE_STONE_OVERWORLD));
        assertTrue(new ItemStack(block("cobblestone/shale")).is(ItemTags.STONE_CRAFTING_MATERIALS));
        assertTrue(new ItemStack(block("cobblestone/shale")).is(ItemTags.STONE_TOOL_MATERIALS));
        assertTrue(block("stone/granite_red").defaultBlockState().is(BlockTags.WITHER_IMMUNE));
        assertFalse(block("stone/basalt").defaultBlockState().is(BlockTags.WITHER_IMMUNE));
    }

    private static Set<String> drops(ServerLevel level, String path, ResourceKey<Enchantment> enchantment, int enchantmentLevel) {
        ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
        if (enchantment != null) tool.enchant(level.registryAccess().holderOrThrow(enchantment), enchantmentLevel);
        Set<String> seen = new TreeSet<>();
        for (int attempt = 0; attempt < 500; attempt++) {
            Block.getDrops(block(path).defaultBlockState(), level, BlockPos.ZERO, null, null, tool)
                    .forEach(stack -> seen.add(stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()));
        }
        return seen;
    }

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.getOptional(GregTech.id(path)).orElseThrow();
    }

    private static ItemStack vanilla(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(path)));
    }
}
