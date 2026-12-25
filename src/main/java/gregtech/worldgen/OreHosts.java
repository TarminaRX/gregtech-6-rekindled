package gregtech.worldgen;

import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.block.RockShape;
import gregtech.block.RockTypes;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTGround;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTRocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Knows which ore block belongs into which ground, and puts it there. */
final class OreHosts {
    private final Map<Block, String> hosts = new IdentityHashMap<>();

    OreHosts() {
        hosts.put(Blocks.STONE, "stone");
        hosts.put(Blocks.SANDSTONE, "sandstone");
        hosts.put(Blocks.NETHERRACK, "netherrack");
        hosts.put(Blocks.END_STONE, "end_stone");
        hosts.put(Blocks.GRAVEL, "gravel");
        hosts.put(Blocks.SAND, "sand");
        hosts.put(Blocks.RED_SAND, "red_sand");
        hosts.put(GTGround.MUD.block().get(), "mud");
        RockTypes.all().forEach(rock -> hosts.put(GTRocks.rocks().get(rock).get(RockShape.STONE).get(), rock.path()));
    }

    /** Every ground that has ores of its own. */
    Set<Block> grounds() {
        return Collections.unmodifiableSet(hosts.keySet());
    }

    /** The blocks of one ore in every ground. */
    Ore ore(String materialName, OreKind kind) {
        Material material = MaterialCatalog.get().material(materialName);
        Map<Block, BlockState> states = new IdentityHashMap<>();
        hosts.forEach((ground, host) -> {
            DeferredBlock<Block> block = GTOreBlocks.all().get(OreBlockTypes.get(host, kind)).get(material);
            if (block == null) throw new IllegalStateException("World generation needs " + materialName + " ore in " + host);
            states.put(ground, block.get().defaultBlockState());
        });
        return new Ore(states);
    }

    record Ore(Map<Block, BlockState> states) {
        /** The ore block for a ground, or null if there is none. */
        BlockState in(Block ground) {
            return states.get(ground);
        }

        /** Replaces a block if this ore exists in it. */
        void place(ChunkBlocks blocks, int x, int y, int z) {
            BlockState ore = states.get(blocks.get(x, y, z).getBlock());
            if (ore != null) blocks.set(x, y, z, ore);
        }
    }
}
