package gregtech.machine.multiblock.special;

import gregtech.block.OreKind;
import gregtech.material.Material;
import gregtech.registry.GTOreBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a bedrock drill can stand on: bedrock, and the ores in it.
 *
 * <p>There are no ores in bedrock yet. As soon as {@link gregtech.block.OreBlockTypes} has some with the host
 * {@value #BEDROCK}, they count.
 */
final class BedrockFloor {
    static final String BEDROCK = "bedrock";

    /** What each ore adds to the list of the drill. */
    private final Map<Block, List<Material>> ores = new HashMap<>();

    /** @param host the ground whose ores count. Only tests use another one than {@link #BEDROCK} */
    BedrockFloor(String host) {
        GTOreBlocks.all().forEach((type, blocks) -> {
            if (!type.host().equals(host) || type.kind() == OreKind.BROKEN) return;
            blocks.forEach((material, block) ->
                    ores.put(block.get(), type.kind() == OreKind.SMALL ? List.of(material) : List.of(material, material)));
        });
    }

    /** What a block adds to the list, which is nothing for plain bedrock. Empty if a drill cannot stand on it. */
    Optional<List<Material>> oresIn(BlockState state) {
        if (state.is(Blocks.BEDROCK)) return Optional.of(List.of());
        return Optional.ofNullable(ores.get(state.getBlock()));
    }
}
