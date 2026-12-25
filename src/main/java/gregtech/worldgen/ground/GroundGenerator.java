package gregtech.worldgen.ground;

import gregtech.worldgen.NewChunk;

/** Something of the original that shapes the ground of a new chunk. May write to the eight chunks around it as well. */
public interface GroundGenerator {
    void generate(NewChunk chunk);
}
