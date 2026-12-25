package gregtech.registry;

import gregtech.item.MaterialItem;
import gregtech.item.MaterialBlockItem;
import gregtech.machine.electric.BatteryItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Translates between items and what they are made of, including the vanilla items that stand in for a GregTech one.
 *
 * <p>Always use this instead of {@link GTMaterialItems} when a recipe needs "an ingot of X", because the iron ingot is
 * the vanilla one.
 */
public final class MaterialItemLookup {
    /** What an item is made of. */
    public record Content(MaterialForm form, Material material) {}

    private static final Map<Item, Content> VANILLA_CONTENTS = new HashMap<>();
    private static final Map<Content, Item> VANILLA_ITEMS = new HashMap<>();

    static {
        // What basins make of glass, lava and molten stone.
        addVanilla("blockSolid", "Glass", Items.GLASS);
        addVanilla("blockSolid", "Obsidian", Items.OBSIDIAN);
        addVanilla("blockSolid", "Stone", Items.SMOOTH_STONE);
        addVanilla("blockSolid", "Endstone", Items.END_STONE);
        addVanilla("blockSolid", "Netherrack", Items.NETHERRACK);
        addVanilla("blockSolid", "Sand", Items.SANDSTONE);
        addVanilla("blockDust", "RedSand", Items.RED_SAND);
        addVanilla("blockDust", "Redstone", Items.REDSTONE_BLOCK);
        addVanilla("blockDust", "Sand", Items.SAND);
        addVanilla("blockDust", "Soulsand", Items.SOUL_SAND);
        addVanilla("blockDust", "Stone", Items.GRAVEL);
        addVanilla("blockGem", "Coal", Items.COAL_BLOCK);
        addVanilla("blockGem", "Diamond", Items.DIAMOND_BLOCK);
        addVanilla("blockGem", "Emerald", Items.EMERALD_BLOCK);
        addVanilla("blockGem", "Lapis", Items.LAPIS_BLOCK);
        addVanilla("blockIngot", "Gold", Items.GOLD_BLOCK);
        addVanilla("blockIngot", "Iron", Items.IRON_BLOCK);
        addVanilla("dust", "Bone", Items.BONE_MEAL);
        addVanilla("dust", "Glowstone", Items.GLOWSTONE_DUST);
        addVanilla("dust", "Gunpowder", Items.GUNPOWDER);
        addVanilla("dust", "Redstone", Items.REDSTONE);
        addVanilla("dust", "Sugar", Items.SUGAR);
        addVanilla("dustTiny", "Blaze", Items.BLAZE_POWDER);
        addVanilla("gem", "Charcoal", Items.CHARCOAL);
        addVanilla("gem", "Coal", Items.COAL);
        addVanilla("gem", "Diamond", Items.DIAMOND);
        addVanilla("gem", "Emerald", Items.EMERALD);
        addVanilla("gem", "EnderEye", Items.ENDER_EYE);
        addVanilla("gem", "EnderPearl", Items.ENDER_PEARL);
        addVanilla("gem", "Lapis", Items.LAPIS_LAZULI);
        addVanilla("gem", "NetherQuartz", Items.QUARTZ);
        addVanilla("gem", "NetherStar", Items.NETHER_STAR);
        addVanilla("ingot", "ClayBrick", Items.BRICK);
        addVanilla("ingot", "Gold", Items.GOLD_INGOT);
        addVanilla("ingot", "Iron", Items.IRON_INGOT);
        addVanilla("ingot", "NetherBrick", Items.NETHER_BRICK);
        addVanilla("nugget", "Gold", Items.GOLD_NUGGET);
        addVanilla("plate", "Glass", Items.GLASS_PANE);
        addVanilla("plate", "Paper", Items.PAPER);
        // The gem plate that a machine cuts out of glass. It counts as an ordinary plate everywhere else.
        VANILLA_ITEMS.put(new Content(MaterialCatalog.get().form("plateGem"), MaterialCatalog.get().material("Glass")), Items.GLASS_PANE);
        addVanilla("stick", "Blaze", Items.BLAZE_ROD);
        addVanilla("stick", "Wood", Items.STICK);
        addVanillaOre("oreVanillastone", "Coal", Items.COAL_ORE);
        addVanillaOre("oreVanillastone", "Diamond", Items.DIAMOND_ORE);
        addVanillaOre("oreVanillastone", "Emerald", Items.EMERALD_ORE);
        addVanillaOre("oreVanillastone", "Gold", Items.GOLD_ORE);
        addVanillaOre("oreVanillastone", "Iron", Items.IRON_ORE);
        addVanillaOre("oreVanillastone", "Lapis", Items.LAPIS_ORE);
        addVanillaOre("oreVanillastone", "Redstone", Items.REDSTONE_ORE);
        addVanillaOre("oreNetherrack", "NetherQuartz", Items.NETHER_QUARTZ_ORE);
    }

    private MaterialItemLookup() {}

    /** Whether an item of vanilla stands in for a combination, so that this mod needs none. */
    static boolean isVanilla(MaterialForm form, Material material) {
        return VANILLA_ITEMS.containsKey(new Content(form, material));
    }

    /** The item for a combination, or empty if there is none. */
    public static Optional<Item> find(MaterialForm form, Material material) {
        Item vanilla = VANILLA_ITEMS.get(new Content(form, material));
        if (vanilla != null) return Optional.of(vanilla);
        return GTMaterialItems.find(form, material).<Item>map(DeferredHolder::get)
                .or(() -> GTCasings.find(form, material).map(DeferredBlock::asItem))
                .or(() -> GTStorageBlocks.find(form, material).map(DeferredBlock::asItem))
                .or(() -> GTGround.find(form, material))
                .or(() -> GTFood.findBar(form, material))
                .or(() -> GTCells.find(form, material).map(DeferredBlock::asItem))
                .or(() -> GTRocks.find(form, material))
                .or(() -> GTPipes.find(form, material).map(DeferredBlock::asItem))
                .or(() -> GTItemPipes.find(form, material).map(DeferredBlock::asItem))
                .or(() -> GTWires.find(form, material).map(DeferredBlock::asItem))
                .or(() -> GTRedstoneWires.find(form, material).map(DeferredBlock::asItem))
                .or(() -> Optional.ofNullable(GTElectric.crystals().get(new Content(form, material))).map(DeferredHolder::get));
    }

    /** A stack of a combination, or an empty stack if there is no such item. */
    public static ItemStack stack(String form, Material material, int count) {
        return find(MaterialCatalog.get().form(form), material)
                .map(item -> new ItemStack(item, count))
                .orElse(ItemStack.EMPTY);
    }

    /** What a stack is made of, or empty if it is not a material item. */
    public static Optional<Content> contentOf(ItemStack stack) {
        if (stack.getItem() instanceof MaterialItem item) return Optional.of(new Content(item.form(), item.material()));
        if (stack.getItem() instanceof MaterialBlockItem block) return Optional.of(new Content(block.form(), block.material()));
        if (stack.getItem() instanceof BatteryItem battery) {
            return GTElectric.crystals().entrySet().stream().filter(crystal -> crystal.getValue().get() == battery).map(Map.Entry::getKey).findFirst();
        }
        return Optional.ofNullable(VANILLA_CONTENTS.get(stack.getItem()));
    }

    /** Like {@link #contentOf}, but with everything that an item of vanilla stands for. A glass pane is two kinds of plate. */
    public static List<Content> contentsOf(ItemStack stack) {
        Optional<Content> main = contentOf(stack);
        if (main.isEmpty() || !VANILLA_CONTENTS.containsKey(stack.getItem())) return main.stream().toList();
        return Stream.concat(main.stream(), VANILLA_ITEMS.entrySet().stream()
                .filter(entry -> entry.getValue() == stack.getItem()).map(Map.Entry::getKey)).distinct().toList();
    }

    /** Machines treat these like our own ores, but never give them. Those in deepslate are newer than the original. */
    private static void addVanillaOre(String form, String material, Item item) {
        MaterialCatalog catalog = MaterialCatalog.get();
        VANILLA_CONTENTS.put(item, new Content(catalog.form(form), catalog.material(material)));
    }

    private static void addVanilla(String form, String material, Item item) {
        MaterialCatalog catalog = MaterialCatalog.get();
        Content content = new Content(catalog.form(form), catalog.material(material));
        VANILLA_CONTENTS.put(item, content);
        VANILLA_ITEMS.put(content, item);
    }
}
