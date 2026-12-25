package gregtech.recipe.viewer;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.GTDataComponents;
import gregtech.registry.MaterialItemLookup;
import gregtech.resource.MaterialItemTags;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A tool head on a rod, as {@code ToolAssemblyRecipe} puts them together in a crafting grid. The game has a single recipe
 * for each kind of tool, which works out the materials, so a viewer has to be given the examples.
 */
public final class ToolAssemblyExamples {
    private static final String ROD = "stick";

    /**
     * @param head  the head
     * @param rods  every rod that fits, as the material of the head asks for a certain kind
     * @param tool  what comes out with the first of those rods
     */
    public record Example(ItemStack head, TagKey<Item> rods, ItemStack tool) {}

    private ToolAssemblyExamples() {}

    /** What a head becomes on a rod, for every tool that is made from such a head. */
    public static List<Example> using(ItemStack head) {
        return MaterialItemLookup.contentOf(head).stream().flatMap(content -> tools()
                .filter(tool -> tool.properties().headForm().equals(Optional.of(content.form())))
                .flatMap(tool -> example(tool, content.material()).stream())).toList();
    }

    /** Every head of every material on its rod, tool by tool, as the original's page of tool heads lists them. */
    public static Stream<Example> all() {
        return tools().flatMap(tool -> MaterialCatalog.get().materials().stream().flatMap(material -> example(tool, material).stream()));
    }

    /** How a tool of these materials is put together. */
    public static List<Example> producing(ItemStack stack) {
        if (!(stack.getItem() instanceof MaterialToolItem tool) || tool.properties().headForm().isEmpty()) return List.of();
        ToolMaterials materials = stack.get(GTDataComponents.TOOL_MATERIALS);
        return materials == null ? List.of() : example(tool, materials.head()).stream().toList();
    }

    private static Optional<Example> example(MaterialToolItem tool, Material material) {
        if (!tool.properties().allowsHead().test(material)) return Optional.empty();
        MaterialForm form = tool.properties().headForm().orElseThrow();
        ItemStack head = MaterialItemLookup.stack(form.name(), material, 1);
        TagKey<Item> rods = TagKey.create(Registries.ITEM, MaterialItemTags.tagOf(MaterialCatalog.get().form(ROD), material.handleMaterial()));
        Optional<Material> handle = BuiltInRegistries.ITEM.getTag(rods).stream().flatMap(set -> set.stream()).map(Holder::value)
                .flatMap(rod -> MaterialItemLookup.contentOf(new ItemStack(rod)).stream()).map(content -> content.material()).findFirst();
        if (head.isEmpty() || handle.isEmpty()) return Optional.empty();
        return Optional.of(new Example(head, rods, tool.create(new ToolMaterials(material, handle.get()))));
    }

    private static Stream<MaterialToolItem> tools() {
        return BuiltInRegistries.ITEM.stream().filter(item -> item instanceof MaterialToolItem tool && tool.properties().headForm().isPresent())
                .map(item -> (MaterialToolItem) item);
    }
}
