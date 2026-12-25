package gregtech.worldgen.dungeon;

import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.block.RockShape;
import gregtech.block.RockTypes;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTGround;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTRocks;
import gregtech.worldgen.SeededGenerator;
import gregtech.worldgen.bedrock.BedrockOreGenerator;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ore in bedrock below a mining room comes from the port's own generator, at the bottom of today's world, with trails up to
 * the sea as everywhere else. It has numbers of its own, so the room above is the same whatever ground is there.
 */
final class PortBedrockVein implements BedrockVein {
    static final PortBedrockVein INSTANCE = new PortBedrockVein();
    private static final long VEIN = 0x7665696EL;
    private static final Map<String, BedrockOreGenerator> GENERATORS = new ConcurrentHashMap<>();

    private PortBedrockVein() {}

    @Override
    public boolean generate(DungeonRoom room, String material) {
        if (!(room.canvas instanceof LevelCanvas canvas)) return true;
        SeededGenerator.Site site = new SeededGenerator.Site(canvas.level(), new ChunkPos(room.x >> 4, room.z >> 4), 0,
                new Random(room.seed ^ VEIN), Set.of());
        return GENERATORS.computeIfAbsent(material, PortBedrockVein::generator).generateOre(site);
    }

    private static BedrockOreGenerator generator(String materialName) {
        return new BedrockOreGenerator("dungeon", 1, materialName, false, null, 0, ores(materialName, OreKind.NORMAL)::get,
                ores(materialName, OreKind.SMALL)::get);
    }

    /** As the port's own ores: in stone, the original's rocks and the grounds that it has ores in. */
    private static Map<Block, BlockState> ores(String materialName, OreKind kind) {
        Material material = MaterialCatalog.get().material(materialName);
        Map<Block, String> hosts = new IdentityHashMap<>();
        hosts.put(Blocks.STONE, "stone");
        hosts.put(Blocks.GRAVEL, "gravel");
        hosts.put(GTGround.MUD.block().get(), "mud");
        RockTypes.all().forEach(rock -> hosts.put(GTRocks.rocks().get(rock).get(RockShape.STONE).get(), rock.path()));
        Map<Block, BlockState> states = new IdentityHashMap<>();
        hosts.forEach((ground, host) -> {
            var block = GTOreBlocks.all().get(OreBlockTypes.get(host, kind)).get(material);
            if (block != null) states.put(ground, block.get().defaultBlockState());
        });
        return states;
    }
}
