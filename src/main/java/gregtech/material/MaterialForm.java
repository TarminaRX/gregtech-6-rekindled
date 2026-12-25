package gregtech.material;

import java.util.List;
import java.util.Set;

/**
 * A shape that materials come in: ingot, plate, dust, gear. The original mod calls this an "OreDict prefix".
 *
 * <p>Instances are read from {@code reference/prefixes.json}, which was exported from the original mod. The component
 * names match the JSON keys.
 *
 * @param name           unique internal name, such as {@code plateDouble}
 * @param category       title of the creative tab
 * @param materialPre    text in front of the material in item names
 * @param materialPost   text behind the material in item names
 * @param amount         how much material one piece contains, in {@link MaterialUnits}; -1 if it varies
 * @param weight         like {@code amount}, but used for weight and including ore rock
 * @param state          index of the {@link MatterState} whose colour the item shows
 * @param textureSet     file name of the texture inside each material texture set
 * @param registersAs    the form that replaced this one, or null when it stands for itself
 * @param tags           the original mod's flags, such as {@code PREFIX.INGOT_BASED}
 * @param byproducts     extra material in every piece
 * @param familiar       related forms, such as the small and tiny dust for the normal one
 * @param itemId         registry name of the item in the original mod, or null
 * @param itemMaterials  names of the materials that have an item in this form
 * @param blockMaterials names of the materials that have a block in this form
 */
public record MaterialForm(
        String name, String displayName, String category, String materialPre, String materialPost,
        long amount, long weight, int stackSize, int minimumStackSize, int state, String textureSet, String registersAs,
        Set<String> tags, List<MaterialAmount> byproducts, List<String> familiar,
        boolean hasItem, boolean hasBlock, String itemId,
        List<String> itemMaterials, List<String> blockMaterials) {

    public MaterialForm {
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        byproducts = copyOrEmpty(byproducts);
        familiar = copyOrEmpty(familiar);
        // The original has several numeric ids for a few materials, so those appear more than once in the export.
        itemMaterials = copyOrEmpty(itemMaterials).stream().distinct().toList();
        blockMaterials = copyOrEmpty(blockMaterials).stream().distinct().toList();
    }

    /** There is only one of each name. Looking at everything else as well would make every search for an item slow. */
    @Override
    public boolean equals(Object other) {
        return other instanceof MaterialForm form && form.name.equals(name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    public MatterState matterState() {
        return MatterState.byIndex(state);
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    private static <T> List<T> copyOrEmpty(List<T> list) {
        return list == null ? List.of() : List.copyOf(list);
    }
}
