package gregtech.recipe.viewer;

import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import gregtech.block.OreBlockTypes;
import gregtech.block.OreKind;
import gregtech.item.FluidDisplayItem;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.Composition;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.ProcessingStep;
import gregtech.material.ReferenceDataLoader;
import gregtech.recipe.BedrockOres;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeExamples;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeOutput;
import gregtech.registry.GTFluids;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Stream;

import static gregtech.material.MaterialUnits.UNIT;

/**
 * The pages that NEI only used to tell players something, worked out from what the port knows: alloys and what melts in a
 * crucible, what ores give on the side, what bedrock drills bring up, and tool heads on rods.
 */
public final class OriginalLists {
    private static final String MELTING = "PROCESSING.MELTING";
    private static final int CRUCIBLE_ENERGY = 0;
    private static final int LITRES_PER_BUCKET = 1000;
    private static final int LUBRICANT = 100;
    private static final int BEDROCK_DUST_CHANCE = 10;
    private static final int STONE_CHANCE = 9990;
    private static final String VARIOUS_STONE = "Various Cobblestone Types";
    private static final String BEDROCK_ORES = "gregapi.worldgen.WorldgenOresBedrock";
    private static final String HEXORIUM = "Hexorium";
    private static final List<String> HEXORIUMS = List.of("HexoriumWhite", "HexoriumBlack", "HexoriumRed", "HexoriumGreen", "HexoriumBlue");
    private static final List<String> REFINED = List.of("oreRaw", "rockGt", "crushed", "crushedPurified", "crushedCentrifuged");

    private OriginalLists() {}

    // Crucible alloying, from GT6_Main: each mixture as dusts, as ingots, and with coal and limestone where it has carbon or calcite.

    /** Every mixture that melts into an alloy, with the temperature at which the second to last part melts. */
    public static Stream<MachineRecipe> alloys() {
        List<MachineRecipe> recipes = new ArrayList<>();
        for (Material alloy : MaterialCatalog.get().materials()) {
            for (Composition mixture : new LinkedHashSet<>(alloy.alloyRecipes())) recipes.addAll(alloysOf(alloy, mixture));
        }
        return recipes.stream();
    }

    /** The special values of {@link #alloys}, which the recipes cannot carry. */
    public static long alloyTemperature(MachineRecipe recipe) {
        return ALLOY_TEMPERATURES.getOrDefault(recipe, 0L);
    }

    /** Recipes have no place for it. They are forgotten with the recipes, which only the index holds while it is built. */
    private static final Map<MachineRecipe, Long> ALLOY_TEMPERATURES = Collections.synchronizedMap(new WeakHashMap<>());

    private static List<MachineRecipe> alloysOf(Material alloy, Composition mixture) {
        MaterialCatalog catalog = MaterialCatalog.get();
        List<RecipeInput> dusts = new ArrayList<>();
        List<RecipeInput> ingots = new ArrayList<>();
        List<RecipeInput> special = new ArrayList<>();
        List<Long> meltingPoints = new ArrayList<>();
        boolean hasSpecial = false;
        for (MaterialAmount part : mixture.parts()) {
            Material material = catalog.material(part.material());
            if (material.hidden()) return List.of();
            if (material.name().equals("Air")) {
                RecipeInput air = RecipeInput.used(FluidDisplayItem.of(new FluidStack(GTFluids.get("air"),
                        (int) MaterialUnits.convert(part.amount(), UNIT, LITRES_PER_BUCKET, MaterialUnits.Rounding.UP))));
                dusts.add(air);
                ingots.add(air);
                special.add(air);
                continue;
            }
            ItemStack replacement = switch (material.name()) {
                case "C" -> OriginalStacks.dustOrIngot(catalog.material("Coal"), part.amount() * 2);
                case "CaCO3" -> OriginalStacks.dustOrIngot(catalog.material("Limestone"), part.amount() * 2);
                default -> ItemStack.EMPTY;
            };
            meltingPoints.add(material.meltingPoint());
            ItemStack dust = OriginalStacks.dustOrIngot(material, part.amount());
            if (dust.isEmpty()) return List.of();
            dusts.add(RecipeInput.used(dust));
            ItemStack ingot = OriginalStacks.ingotOrDust(material, part.amount());
            if (!ingot.isEmpty()) ingots.add(RecipeInput.used(ingot));
            if (!replacement.isEmpty()) {
                special.add(RecipeInput.used(replacement));
                hasSpecial = true;
            } else {
                special.add(RecipeInput.used(dust));
            }
        }
        ItemStack result = OriginalStacks.ingotOrDust(alloy, mixture.divider() * UNIT);
        if (result.isEmpty()) return List.of();
        meltingPoints.sort(null);
        long temperature = meltingPoints.size() > 1 ? Math.max(meltingPoints.get(meltingPoints.size() - 2), alloy.meltingPoint()) : alloy.meltingPoint();
        List<MachineRecipe> recipes = new ArrayList<>();
        for (List<RecipeInput> inputs : hasSpecial ? List.of(dusts, ingots, special) : List.of(dusts, ingots)) {
            MachineRecipe recipe = new MachineRecipe(inputs, List.of(RecipeOutput.certain(result)), List.of(), List.of(), CRUCIBLE_ENERGY, 0);
            ALLOY_TEMPERATURES.put(recipe, temperature);
            recipes.add(recipe);
        }
        return recipes;
    }

    // Crucible smelting, from RecipeMapCrucible: what an item becomes when it melts, at the melting point of its material.

    /** Every item that melts into something, by what the port's crucible knows about it. */
    public static Stream<MachineRecipe> melting() {
        return RecipeExamples.allItems().flatMap(stack -> melting(stack.copyWithCount(1)).stream());
    }

    public static Optional<MachineRecipe> melting(ItemStack stack) {
        Optional<List<MaterialAmount>> contents = ItemContents.of(stack);
        if (contents.isEmpty()) return Optional.empty();
        MaterialCatalog catalog = MaterialCatalog.get();
        Map<Material, Long> molten = new LinkedHashMap<>();
        for (MaterialAmount part : contents.get()) {
            Material material = catalog.material(part.material());
            MaterialAmount target = material.resultOf(ProcessingStep.SMELTING);
            if (target.amount() <= 0 || !material.tags().contains(MELTING)) continue;
            molten.merge(catalog.material(target.material()), MaterialUnits.convert(part.amount(), UNIT, target.amount(), MaterialUnits.Rounding.DOWN), Long::sum);
        }
        List<RecipeOutput> outputs = new ArrayList<>();
        molten.forEach((material, amount) -> {
            ItemStack output = OriginalStacks.ingotOrDust(material, amount);
            if (!output.isEmpty()) outputs.add(RecipeOutput.certain(output));
        });
        if (outputs.isEmpty()) return Optional.empty();
        return Optional.of(new MachineRecipe(List.of(RecipeInput.used(stack)), outputs, List.of(), List.of(), CRUCIBLE_ENERGY, 0));
    }

    /** The melting point of the material that the item is made of. */
    public static long meltingTemperature(MachineRecipe recipe) {
        ItemStack stack = recipe.inputs().getFirst().item();
        MaterialCatalog catalog = MaterialCatalog.get();
        return ItemContents.formOf(stack).map(content -> content.material())
                .or(() -> ItemContents.of(stack).flatMap(parts -> parts.stream().findFirst()).map(part -> catalog.material(part.material())))
                .map(Material::meltingPoint).orElse(0L);
    }

    // Ore byproducts, from Loader_OreProcessing: once for every material that ore is crushed into.

    public static Stream<MachineRecipe> byproducts() {
        MaterialCatalog catalog = MaterialCatalog.get();
        Map<Material, DeferredBlock<Block>> stoneOres = GTOreBlocks.all().get(OreBlockTypes.get("stone", OreKind.NORMAL));
        Set<Material> listed = new HashSet<>();
        List<MachineRecipe> recipes = new ArrayList<>();
        for (Material ore : catalog.materials()) {
            DeferredBlock<Block> block = stoneOres.get(ore);
            if (block == null) continue;
            Material crushed = catalog.material(ore.resultOf(ProcessingStep.CRUSHING).material());
            List<RecipeOutput> outputs = crushed.byproducts().stream().map(catalog::material)
                    .map(byproduct -> OriginalStacks.dustOrIngot(byproduct, UNIT)).filter(stack -> !stack.isEmpty())
                    .map(RecipeOutput::certain).toList();
            if (outputs.isEmpty() || !listed.add(crushed)) continue;
            List<RecipeInput> inputs = new ArrayList<>();
            DeferredBlock<Block> own = stoneOres.get(crushed);
            inputs.add(RecipeInput.used(new ItemStack(own != null ? own : block)));
            for (String form : REFINED) {
                ItemStack stack = MaterialItemLookup.stack(form, crushed, 1);
                if (!stack.isEmpty()) inputs.add(RecipeInput.used(stack));
            }
            recipes.add(new MachineRecipe(inputs, outputs, List.of(), List.of(), 0, 0));
        }
        return recipes.stream();
    }

    // Bedrock ores, from WorldgenOresBedrock and GT6_Main.

    private record Generator(String name, @SerializedName("class") String className, String material) {}

    private record Generators(List<Generator> generators) {}

    /** Every ore that the original puts into bedrock, and bedrock itself. */
    public static Stream<MachineRecipe> bedrockOres() {
        MaterialCatalog catalog = MaterialCatalog.get();
        Map<Material, DeferredBlock<Block>> inBedrock = GTOreBlocks.all().get(OreBlockTypes.get("bedrock", OreKind.NORMAL));
        Map<Material, DeferredBlock<Block>> broken = GTOreBlocks.all().get(OreBlockTypes.get("stone", OreKind.BROKEN));
        FluidStack lubricant = new FluidStack(GTFluids.get("lubricant"), LUBRICANT);
        ItemStack stone = new ItemStack(Items.COBBLESTONE);
        stone.set(DataComponents.CUSTOM_NAME, Component.literal(VARIOUS_STONE));
        ItemStack bedrockDust = MaterialItemLookup.stack("dust", catalog.material("Bedrock"), 1);
        List<MachineRecipe> recipes = new ArrayList<>();
        recipes.add(new MachineRecipe(List.of(RecipeInput.used(new ItemStack(Items.BEDROCK))),
                List.of(new RecipeOutput(stone, STONE_CHANCE), new RecipeOutput(bedrockDust, BEDROCK_DUST_CHANCE)), List.of(lubricant), List.of(), 0, 0));
        Set<String> seen = new LinkedHashSet<>();
        for (Generator generator : ReferenceDataLoader.read("worldgen.json", new TypeToken<Generators>() {}).generators()) {
            // The original lists them whether they are switched on or not, as it does so when it reads its settings.
            if (!generator.className().equals(BEDROCK_ORES) || !seen.add(generator.material())) continue;
            List<String> ores = generator.material().equals(HEXORIUM) ? HEXORIUMS : List.of(generator.material());
            for (String name : ores) {
                Material ore = catalog.material(name);
                DeferredBlock<Block> block = inBedrock.get(ore);
                if (block == null) continue;
                List<RecipeOutput> outputs = new ArrayList<>();
                for (BedrockOres.Yield yield : BedrockOres.yields(ore)) {
                    DeferredBlock<Block> found = broken.get(yield.material());
                    if (found != null) outputs.add(new RecipeOutput(new ItemStack(found), yield.chance()));
                }
                outputs.add(new RecipeOutput(bedrockDust, BEDROCK_DUST_CHANCE));
                outputs.add(RecipeOutput.certain(stone));
                recipes.add(new MachineRecipe(List.of(RecipeInput.used(new ItemStack(block))), outputs, List.of(lubricant), List.of(), 0, 0));
            }
        }
        return recipes.stream();
    }

    // Tool heads, from the original's list of tools: every head of every material on each rod its material asks for.

    public static Stream<MachineRecipe> toolHeads() {
        // The empty head of a gem pickaxe is what gems are pressed into, not a material of its own.
        return ToolAssemblyExamples.all().filter(example -> MaterialItemLookup.contentOf(example.head())
                .filter(content -> content.material().name().equals("Empty")).isEmpty()).flatMap(example -> {
                    MaterialToolItem tool = (MaterialToolItem) example.tool().getItem();
                    Material head = MaterialItemLookup.contentOf(example.head()).orElseThrow().material();
                    List<Item> rods = BuiltInRegistries.ITEM.getTag(example.rods()).stream().flatMap(tag -> tag.stream()).map(Holder::value).toList();
                    // Any wood or plastic is shown as a plain stick, every other group with each of its rods.
                    if (rods.contains(Items.STICK)) rods = List.of(Items.STICK);
                    return rods.stream()
                            .flatMap(rod -> MaterialItemLookup.contentOf(new ItemStack(rod)).stream().map(content -> new MachineRecipe(
                                    List.of(RecipeInput.used(example.head()), RecipeInput.used(new ItemStack(rod))),
                                    List.of(RecipeOutput.certain(tool.create(new ToolMaterials(head, content.material())))), List.of(), List.of(), 0, 0)));
                });
    }
}
