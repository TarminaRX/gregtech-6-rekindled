package gregtech.block;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.List;

/**
 * Blocks that are a form of a material: the hulls that machines are built from, and what basins cast.
 *
 * @param formName       the original's name for the form
 * @param baseHardness   hardness for a material that any tool can mine; each mining level adds as much again
 * @param baseResistance the same for resistance to explosions
 * @param isHull         whether it is for machines, which a wrench takes down
 */
public record MachineCasing(String formName, float baseHardness, float baseResistance, boolean isHull) {
    public static final List<MachineCasing> ALL = List.of(
            new MachineCasing("casingMachine", 1, 3, true),
            new MachineCasing("casingMachineDouble", 2, 6, true),
            new MachineCasing("casingMachineQuadruple", 4, 12, true),
            new MachineCasing("casingMachineDense", 9, 18, true),
            new MachineCasing(StorageBlockType.SOLID.formName(), StorageBlockType.SOLID.baseHardness(), StorageBlockType.SOLID.baseResistance(), false));

    public MaterialForm form() {
        return MaterialCatalog.get().form(formName);
    }

    public Block createBlock(Material material) {
        if (!isHull) return StorageBlockType.SOLID.createBlock(material);
        int levels = 1 + material.toolQuality();
        return new Block(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .sound(SoundType.METAL)
                .strength(baseHardness * levels, baseResistance * levels)
                .requiresCorrectToolForDrops()
                .isValidSpawn((state, level, pos, type) -> false)
                // The original had block entities, which pistons cannot move.
                .pushReaction(PushReaction.BLOCK));
    }
}
