package gregtech.tooltip;

import gregtech.block.MachineCasing;
import gregtech.block.OreBlockType;
import gregtech.block.StorageBlock;
import gregtech.block.StorageBlockType;
import gregtech.item.MaterialBlockItem;
import gregtech.item.MaterialItem;
import gregtech.material.Material;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Finds out what a stack's tooltip is about. */
public final class Subjects {
    private static Map<Block, OreBlockType> oreTypes;

    private Subjects() {}

    /**
     * Material items, ores, storage blocks and casings of this mod, and the items of vanilla that stand for a material.
     * Other blocks of a material, such as pipes and cells, describe themselves.
     */
    public static Optional<MaterialTooltip.Subject> of(ItemStack stack) {
        Optional<MaterialItemLookup.Content> found = MaterialItemLookup.contentOf(stack);
        if (found.isEmpty()) return Optional.empty();
        MaterialItemLookup.Content content = found.get();
        boolean own = stack.getItem() instanceof MaterialItem;
        BlockFacts block = null;
        if (stack.getItem() instanceof MaterialBlockItem item) {
            block = blockFacts(item, content.material());
            if (block == null) return Optional.empty();
            own = true;
        }
        return Optional.of(new MaterialTooltip.Subject(content.form(), content.material(), own, block,
                stack.getBurnTime(null), stack.is(ItemTags.BEACON_PAYMENT_ITEMS)));
    }

    static @Nullable BlockFacts blockFacts(MaterialBlockItem item, Material material) {
        Block block = item.getBlock();
        if (block instanceof StorageBlock storage) return storage(storage.type(), material);
        OreBlockType ore = oreTypes().get(block);
        if (ore != null) return ore(ore, material);
        for (MachineCasing casing : MachineCasing.ALL) if (casing.isHull() && casing.formName().equals(item.form().name())) return casing(casing, material);
        return null;
    }

    public static BlockFacts storage(StorageBlockType type, Material material) {
        return new BlockFacts(true, type.body().falls(), type.baseResistance() * (1 + type.toolLevel(material)), type != StorageBlockType.SOLID);
    }

    public static BlockFacts ore(OreBlockType type, Material material) {
        if (type.isUnbreakable()) return new BlockFacts(true, false, BlockFacts.UNBREAKABLE, false);
        return new BlockFacts(false, type.falls(), type.baseResistance() * (1 + type.toolLevel(material)), false);
    }

    public static BlockFacts casing(MachineCasing casing, Material material) {
        return new BlockFacts(true, false, casing.baseResistance() * (1 + material.toolQuality()), false);
    }

    private static synchronized Map<Block, OreBlockType> oreTypes() {
        if (oreTypes == null) {
            Map<Block, OreBlockType> types = new HashMap<>();
            GTOreBlocks.all().forEach((type, blocks) -> blocks.values().forEach(block -> types.put(block.get(), type)));
            oreTypes = types;
        }
        return oreTypes;
    }
}
