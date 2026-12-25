package gregtech.block.litter;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;

/** What rocks consist of if nothing else is known about them. */
final class RockMaterials {
    private RockMaterials() {}

    static Material ofDimension(LevelReader level) {
        var dimension = level instanceof Level known ? known.dimension() : Level.OVERWORLD;
        String name = dimension == Level.NETHER ? "Netherrack" : dimension == Level.END ? "Endstone" : "Stone";
        return MaterialCatalog.get().material(name);
    }
}
