package gregtech.block;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the drops with those of the original's own code, which the exporter wrote down. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class SmallOreDropsTest {
    record Drop(String prefix, String material, int count) {}

    record Sample(String material, int x, int y, int z, int fortune, boolean silkTouch, List<Drop> drops) {}

    @Test
    void everyDropIsTheSameAsInTheOriginal(MinecraftServer server) throws IOException {
        ServerLevel level = TestLevels.overworld(server);
        List<Sample> samples = readSamples();
        assertTrue(samples.size() > 2000);
        List<String> differences = new ArrayList<>();
        for (Sample sample : samples) {
            Block ore = GTOreBlocks.all().get(OreBlockTypes.get("stone", OreKind.SMALL))
                    .get(MaterialCatalog.get().material(sample.material())).get();
            BlockPos pos = new BlockPos(sample.x(), sample.y(), sample.z());
            List<Drop> drops = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, tool(level, sample)).stream()
                    .map(SmallOreDropsTest::describe).toList();
            if (!drops.equals(sample.drops())) differences.add(sample + " became " + drops);
        }
        assertEquals(List.of(), differences.stream().limit(10).toList(), differences.size() + " differences");
    }

    private static Drop describe(ItemStack stack) {
        MaterialItemLookup.Content content = MaterialItemLookup.contentOf(stack).orElseThrow();
        return new Drop(content.form().name(), content.material().name(), stack.getCount());
    }

    private static ItemStack tool(ServerLevel level, Sample sample) {
        ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
        if (sample.fortune() > 0) enchant(level, tool, Enchantments.FORTUNE, sample.fortune());
        if (sample.silkTouch()) enchant(level, tool, Enchantments.SILK_TOUCH, 1);
        return tool;
    }

    private static void enchant(ServerLevel level, ItemStack tool, ResourceKey<Enchantment> key, int enchantmentLevel) {
        tool.enchant(level.registryAccess().holderOrThrow(key), enchantmentLevel);
    }

    private static List<Sample> readSamples() throws IOException {
        Path file = Path.of(System.getProperty("gregtech.projectDir"), "reference/small-ore-drops.json.gz");
        try (Reader reader = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, new TypeToken<List<Sample>>() {}.getType());
        }
    }
}
