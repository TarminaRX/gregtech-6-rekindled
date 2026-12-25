package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.BeaconPayment;
import gregtech.material.Material;
import gregtech.material.MaterialAliases;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialGroup;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCasings;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTStorageBlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Creates the item tags of all material items. Tags replace the OreDictionary of old Minecraft versions.
 *
 * <p>Every combination gets its own tag ({@code c:plates/bronze}) and every form gets one that contains all of them
 * ({@code c:plates}).
 */
public final class MaterialItemTags {
    /** Forms that other mods know under a common name. All other forms keep their tags in our own namespace. */
    private static final Map<String, String> COMMON_NAMES = Map.of(
            "ingot", "ingots",
            "nugget", "nuggets",
            "dust", "dusts",
            "gem", "gems",
            "plate", "plates",
            "stick", "rods",
            "gearGt", "gears",
            "oreRaw", "raw_materials");

    private static final Map<String, List<MaterialAliases.Alias>> ALIASES = MaterialAliases.all().stream()
            .collect(Collectors.groupingBy(MaterialAliases.Alias::material));

    private MaterialItemTags() {}

    /** The tag that contains all items of a form. */
    public static ResourceLocation tagOf(MaterialForm form) {
        String commonName = COMMON_NAMES.get(form.name());
        return commonName != null
                ? ResourceLocation.fromNamespaceAndPath("c", commonName)
                : GregTech.id(ResourceNames.toSnakeCase(form.name()));
    }

    /**
     * The tag for one material in one form.
     *
     * @param material name of the material, or of a group such as {@code AnyCopper}
     */
    public static ResourceLocation tagOf(MaterialForm form, String material) {
        return tagOf(form).withSuffix("/" + ResourceNames.toSnakeCase(material));
    }

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        GTMaterialItems.all().forEach((form, items) -> addForm(files, form, items));
        GTCasings.all().forEach((form, casings) -> addForm(files, form, casings));
        GTStorageBlocks.all().forEach((form, blocks) -> addForm(files, form, blocks));
        addBeaconPayments(files);
        return files;
    }

    static void addForm(Map<ResourceLocation, String> files, MaterialForm form,
                                Map<Material, ? extends DeferredHolder<?, ?>> items) {
        JsonArray tagsOfForm = new JsonArray();
        items.forEach((material, item) -> {
            ResourceLocation tag = tagOf(form, material.name());
            JsonArray content = new JsonArray();
            content.add(item.getId().toString());
            addTag(files, tag, content);
            tagsOfForm.add("#" + tag);
        });
        addTag(files, tagOf(form), tagsOfForm);
        for (MaterialGroup group : MaterialGroup.values()) addGroup(files, form, items, group);
        addAliases(files, form, items);
    }

    /** Whole ingots and gems of valuable materials and of iron, which only items of this kind are in the original. */
    private static void addBeaconPayments(Map<ResourceLocation, String> files) {
        JsonArray payments = new JsonArray();
        GTMaterialItems.all().forEach((form, items) -> items.forEach((material, item) -> {
            if (BeaconPayment.accepts(form, material)) payments.add(item.getId().toString());
        }));
        GeneratedPack.addToTag(files, ItemTags.BEACON_PAYMENT_ITEMS.location().withPrefix("tags/item/"), payments);
    }

    /**
     * The original's other names, such as {@code c:ingots/aluminum} for aluminium. Groups that are also a
     * {@link MaterialGroup} get the members of both. They list items and not the tags of materials, because some
     * materials are each other's other name, such as plant and bee wax, and tags must not go round in circles.
     */
    private static void addAliases(Map<ResourceLocation, String> files, MaterialForm form, Map<Material, ? extends DeferredHolder<?, ?>> items) {
        Map<ResourceLocation, JsonArray> tags = new HashMap<>();
        items.forEach((material, item) -> {
            for (MaterialAliases.Alias alias : ALIASES.getOrDefault(material.name(), List.of())) {
                if (alias.covers(form)) tags.computeIfAbsent(tagOf(form, alias.alias()), tag -> new JsonArray()).add(item.getId().toString());
            }
        });
        tags.forEach((tag, members) -> GeneratedPack.addToTag(files, tag.withPrefix("tags/item/"), members));
    }

    private static void addGroup(Map<ResourceLocation, String> files, MaterialForm form, Map<Material, ?> items, MaterialGroup group) {
        JsonArray members = new JsonArray();
        group.members().stream()
                .filter(items::containsKey)
                .forEach(material -> members.add("#" + tagOf(form, material.name())));
        if (!members.isEmpty()) addTag(files, tagOf(form, group.originalName()), members);
    }

    private static void addTag(Map<ResourceLocation, String> files, ResourceLocation tag, JsonArray values) {
        JsonObject content = new JsonObject();
        content.add("values", values);
        GeneratedPack.addJson(files, tag.withPrefix("tags/item/"), content);
    }
}
