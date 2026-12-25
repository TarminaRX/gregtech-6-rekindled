package gregtech.integration.jei;

import gregtech.GregTech;
import gregtech.TestLevels;
import gregtech.recipe.pieces.PieceRules;
import gregtech.recipe.viewer.IndexedRecipe;
import gregtech.recipe.viewer.RecipeIndex;
import gregtech.recipe.viewer.ShownRecipe;
import gregtech.recipe.viewer.ShownRecipes;
import gregtech.recipe.viewer.ViewedMap;
import gregtech.recipe.viewer.ViewedMaps;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The JEI plugin, with JEI's interfaces but without JEI and without a screen. What JEI would draw is recorded instead.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class GregTechJeiPluginTest {
    private static final int SAMPLES_PER_MAP = 20;

    /** A slot as the category places it. */
    private record Slot(RecipeIngredientRole role, int x, int y, List<Object> ingredients) {}

    @Test
    void everyPageHasItsOwnTypeAndPlacesEverySlot(MinecraftServer server) {
        RecipeIndex index = index(server);
        Set<ResourceLocation> types = new HashSet<>();
        List<String> wrong = new ArrayList<>();
        int drawn = 0;
        for (ViewedMap map : ViewedMaps.all()) {
            MapCategory category = new MapCategory(map, fakeGui());
            assertTrue(types.add(category.getRecipeType().getUid()), "Two pages are " + category.getRecipeType().getUid());
            for (IndexedRecipe recipe : sample(index.allUnread(map))) {
                ShownRecipe shown = recipe.shown();
                List<Slot> slots = layout(category, recipe);
                drawn++;
                long inputs = count(slots, RecipeIngredientRole.INPUT);
                long outputs = count(slots, RecipeIngredientRole.OUTPUT);
                int expectedInputs = shown.recipe().inputs().size() + shown.recipe().fluidInputs().size();
                int expectedOutputs = shown.recipe().outputs().size() + shown.recipe().fluidOutputs().size();
                if (inputs != expectedInputs || outputs != expectedOutputs) {
                    wrong.add(map.name() + " shows " + inputs + " of " + expectedInputs + " inputs and " + outputs + " of " + expectedOutputs + " outputs");
                }
                Set<String> places = new HashSet<>();
                for (Slot slot : slots) {
                    if (slot.ingredients().isEmpty()) wrong.add(map.name() + " has an empty slot at " + slot.x() + ", " + slot.y());
                    boolean isInside = slot.x() >= 0 && slot.y() >= 0 && slot.x() + 16 <= MapCategory.WIDTH && slot.y() + 16 <= MapCategory.HEIGHT;
                    if (!isInside) wrong.add(map.name() + " has a slot outside at " + slot.x() + ", " + slot.y());
                    if (!places.add(slot.x() + "," + slot.y())) wrong.add(map.name() + " has two slots at " + slot.x() + ", " + slot.y());
                }
            }
        }
        GregTech.LOGGER.info("Laid out {} recipes on {} pages", drawn, types.size());
        assertEquals(List.of(), wrong.stream().distinct().limit(30).toList());
    }

    @Test
    void pagesAnswerForItemsBothWays(MinecraftServer server) {
        RecipeIndex index = index(server);
        List<String> wrong = new ArrayList<>();
        for (ViewedMap map : ViewedMaps.all()) {
            MapLookup lookup = new MapLookup(map);
            for (IndexedRecipe recipe : sample(index.allUnread(map))) {
                ShownRecipe shown = recipe.shown();
                for (var output : shown.recipe().outputs()) {
                    ITypedIngredient<ItemStack> item = typed(output.item());
                    if (!lookup.isHandledOutput(item) || lookup.getRecipesForOutput(item).isEmpty()) wrong.add(map.name() + " makes no " + output.item());
                }
                for (var input : shown.recipe().inputs()) {
                    ITypedIngredient<ItemStack> item = typed(input.item());
                    if (!lookup.isHandledInput(item) || lookup.getRecipesForInput(item).isEmpty()) wrong.add(map.name() + " uses no " + input.item());
                }
            }
            assertEquals(index.count(map), lookup.getAllRecipes().size());
        }
        assertEquals(List.of(), wrong.stream().limit(30).toList());
    }

    /** JEI keeps a whole page in a list when somebody opens it, as by the arrow of a machine. That has to stay small. */
    @Test
    void theLargestPageIsCheapToOpen(MinecraftServer server) {
        index(server);
        MapLookup extruder = new MapLookup(ViewedMaps.named("gt.recipe.extruder").orElseThrow());
        Runtime runtime = Runtime.getRuntime();
        System.gc();
        long before = runtime.totalMemory() - runtime.freeMemory();
        long start = System.nanoTime();
        // What JEI does with the recipes of a plugin.
        List<IndexedRecipe> page = extruder.getAllRecipes().stream().distinct().toList();
        long milliseconds = (System.nanoTime() - start) / 1_000_000;
        System.gc();
        long bytes = runtime.totalMemory() - runtime.freeMemory() - before;
        GregTech.LOGGER.info("Opening all {} recipes of the extruder takes {} ms and {} MB", page.size(), milliseconds, bytes >> 20);
        assertTrue(page.size() > 300_000);
        assertTrue(bytes < 64L << 20, bytes + " bytes");
        assertTrue(milliseconds < 5000, milliseconds + " ms");
    }

    @Test
    void piecesAndToolsBecomeCraftingRecipes(MinecraftServer server) {
        index(server);
        CraftingLookup lookup = new CraftingLookup();
        PieceRules.Example nuggets = PieceRules.examples().filter(example -> example.input().getCount() == 9).findFirst().orElseThrow();
        List<RecipeHolder<CraftingRecipe>> joining = lookup.getRecipesForOutput(typed(nuggets.output()));
        assertTrue(joining.stream().anyMatch(recipe -> ItemStack.matches(recipe.value().getResultItem(server.registryAccess()), nuggets.output())
                && recipe.value().getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).count() == 9), joining.toString());
        PieceRules.Example placed = PieceRules.examples().filter(example -> example.slotsBefore() > 0).findFirst().orElseThrow();
        assertTrue(lookup.getRecipesForInput(typed(placed.input())).stream().anyMatch(recipe -> recipe.value().getIngredients().size() > placed.slotsBefore()
                && recipe.value().getIngredients().get(placed.slotsBefore()).test(placed.input())), "No recipe with the piece in slot " + placed.slotsBefore());
    }

    private static RecipeIndex index(MinecraftServer server) {
        if (ShownRecipes.get().isEmpty()) ShownRecipes.start(TestLevels.overworld(server));
        return ShownRecipes.get().orElseThrow();
    }

    private static long count(List<Slot> slots, RecipeIngredientRole role) {
        return slots.stream().filter(slot -> slot.role() == role).count();
    }

    private static List<IndexedRecipe> sample(List<IndexedRecipe> all) {
        if (all.size() <= SAMPLES_PER_MAP) return List.copyOf(all);
        List<IndexedRecipe> sample = new ArrayList<>();
        for (int i = 0; i < SAMPLES_PER_MAP; i++) sample.add(all.get((int) ((long) i * (all.size() - 1) / (SAMPLES_PER_MAP - 1))));
        return sample;
    }

    private static List<Slot> layout(MapCategory category, IndexedRecipe shown) {
        List<Slot> slots = new ArrayList<>();
        IRecipeLayoutBuilder builder = proxy(IRecipeLayoutBuilder.class, (method, args) -> {
            if (method.equals("addSlot") && args.length == 3) {
                Slot slot = new Slot((RecipeIngredientRole) args[0], (int) args[1], (int) args[2], new ArrayList<>());
                slots.add(slot);
                return slotBuilder(slot);
            }
            return null;
        });
        category.setRecipe(builder, shown, null);
        return slots;
    }

    private static IRecipeSlotBuilder slotBuilder(Slot slot) {
        IRecipeSlotBuilder[] self = new IRecipeSlotBuilder[1];
        self[0] = proxy(IRecipeSlotBuilder.class, (method, args) -> {
            switch (method) {
                case "addItemStack" -> slot.ingredients().add(args[0]);
                case "addItemStacks" -> slot.ingredients().addAll((List<?>) args[0]);
                case "addIngredient" -> slot.ingredients().add(args[1]);
                case "addIngredients" -> slot.ingredients().addAll((List<?>) args[1]);
                default -> { }
            }
            return self[0];
        });
        return self[0];
    }

    private static IGuiHelper fakeGui() {
        return proxy(IGuiHelper.class, (method, args) -> switch (method) {
            case "createDrawable" -> proxy(IDrawableStatic.class, (m, a) -> 16);
            case "createDrawableItemStack" -> proxy(IDrawable.class, (m, a) -> 16);
            default -> null;
        });
    }

    private static ITypedIngredient<ItemStack> typed(ItemStack stack) {
        return new ITypedIngredient<>() {
            @Override
            public IIngredientType<ItemStack> getType() {
                return VanillaTypes.ITEM_STACK;
            }

            @Override
            public ItemStack getIngredient() {
                return stack;
            }

            @Override
            public ITypedIngredient<ItemStack> normalize(mezz.jei.api.ingredients.IIngredientHelper<ItemStack> helper) {
                return this;
            }

            @Override
            public Optional<ItemStack> getItemStack() {
                return Optional.of(stack);
            }
        };
    }

    private interface Handler {
        Object handle(String method, Object[] args);
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Handler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> handler.handle(method.getName(), args == null ? new Object[0] : args));
    }
}
