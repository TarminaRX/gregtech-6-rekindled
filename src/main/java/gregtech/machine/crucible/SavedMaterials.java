package gregtech.machine.crucible;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Writes materials into saved worlds by their name. Names that no longer exist are skipped with a message. */
final class SavedMaterials {
    private static final String MATERIAL = "material";
    private static final String AMOUNT = "amount";

    private SavedMaterials() {}

    static ListTag save(List<MaterialAmount> amounts) {
        ListTag list = new ListTag();
        for (MaterialAmount part : amounts) {
            CompoundTag tag = new CompoundTag();
            tag.putString(MATERIAL, part.material());
            tag.putLong(AMOUNT, part.amount());
            list.add(tag);
        }
        return list;
    }

    static List<MaterialAmount> load(ListTag list) {
        List<MaterialAmount> amounts = new ArrayList<>();
        for (Tag entry : list) {
            CompoundTag tag = (CompoundTag) entry;
            Material material = find(tag.getString(MATERIAL));
            if (material != null) amounts.add(new MaterialAmount(material.name(), tag.getLong(AMOUNT)));
        }
        return amounts;
    }

    /** The material of a name, or null for an empty or unknown one. */
    static @Nullable Material find(String name) {
        if (name.isEmpty()) return null;
        try {
            return MaterialCatalog.get().material(name);
        } catch (IllegalArgumentException e) {
            GregTech.LOGGER.warn("Lost the content of a crucible or mold: {}", e.getMessage());
            return null;
        }
    }

    static String nameOf(@Nullable Material material) {
        return material == null ? "" : material.name();
    }
}
