package gregtech.worldgen;

import gregtech.registry.GTOreBlocks;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Which blocks are ores of this mod, and which are the grounds they lie in. Needs all blocks to be registered. */
public final class OreGrounds {
    private static Set<Block> grounds;
    private static Set<Block> ores;

    private OreGrounds() {}

    public static synchronized boolean isGround(Block block) {
        if (grounds == null) grounds = new OreHosts().grounds();
        return grounds.contains(block);
    }

    public static synchronized boolean isOre(Block block) {
        if (ores == null) {
            Map<Block, Boolean> all = new IdentityHashMap<>();
            GTOreBlocks.all().values().forEach(byMaterial -> byMaterial.values().stream().map(DeferredBlock::get).forEach(ore -> all.put(ore, true)));
            ores = Collections.unmodifiableSet(all.keySet());
        }
        return ores.contains(block);
    }
}
