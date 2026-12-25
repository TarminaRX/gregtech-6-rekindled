package gregtech.integration.jei;

import gregtech.GregTech;
import gregtech.client.BasicMachineScreen;
import gregtech.machine.storage.table.CraftingTableMenu;
import gregtech.recipe.viewer.HiddenItems;
import gregtech.recipe.viewer.IndexedRecipe;
import gregtech.recipe.viewer.RecipeViewerLinks;
import gregtech.recipe.viewer.ShownRecipes;
import gregtech.recipe.viewer.ViewedMap;
import gregtech.recipe.viewer.ViewedMaps;
import gregtech.registry.GTStorage;
import gregtech.tool.RockToolRecipe;
import gregtech.tool.electric.ElectricToolRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Shows GregTech's recipes in JEI, and through JEI in EMI and REI. JEI finds this class by itself and only loads it if JEI
 * is there.
 *
 * <p>No recipe is registered with JEI. Each page asks {@link gregtech.recipe.viewer.RecipeIndex} for the item somebody
 * looks at, as NEI asked the original's recipe maps.
 */
@JeiPlugin
public final class GregTechJeiPlugin implements IModPlugin {
    private static final ResourceLocation ID = GregTech.id("recipes");
    /** Where NEI took a click on the arrow of a machine's screen. */
    private static final int ARROW_X = 70;
    private static final int ARROW_Y = 24;
    private static final int ARROW_WIDTH = 36;
    private static final int ARROW_HEIGHT = 18;
    private static final int GRID = 22;
    private static final int GRID_SIZE = 9;
    private static final int PLAYER_INVENTORY = 36;
    private static final int PLAYER_INVENTORY_SIZE = 36;

    private static final Map<String, RecipeType<IndexedRecipe>> TYPES = new HashMap<>();
    private static volatile IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        for (ViewedMap map : ViewedMaps.all()) {
            MapCategory category = new MapCategory(map, registration.getJeiHelpers().getGuiHelper());
            TYPES.put(map.name(), category.getRecipeType());
            registration.addRecipeCategories(category);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (ViewedMap map : ViewedMaps.all()) {
            List<ItemStack> catalysts = map.catalysts().get();
            if (!catalysts.isEmpty()) registration.addRecipeCatalysts(TYPES.get(map.name()), catalysts.toArray(ItemStack[]::new));
        }
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        for (ViewedMap map : ViewedMaps.all()) registration.addTypedRecipeManagerPlugin(TYPES.get(map.name()), new MapLookup(map));
        registration.addTypedRecipeManagerPlugin(RecipeTypes.CRAFTING, new CraftingLookup());
    }

    /** Tools from rocks and electric tools are shaped, but the game only knows that from their own classes. */
    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        registration.getCraftingCategory().addExtension(RockToolRecipe.class, new ShapedExtension<>(RockToolRecipe::pattern));
        registration.getCraftingCategory().addExtension(ElectricToolRecipe.class, new ShapedExtension<>(ElectricToolRecipe::pattern));
    }

    private record ShapedExtension<R extends CraftingRecipe>(Function<R, ShapedRecipePattern> pattern) implements ICraftingCategoryExtension<R> {
        @Override
        public int getWidth(RecipeHolder<R> recipe) {
            return pattern.apply(recipe.value()).width();
        }

        @Override
        public int getHeight(RecipeHolder<R> recipe) {
            return pattern.apply(recipe.value()).height();
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(BasicMachineScreen.class, new IGuiContainerHandler<>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(BasicMachineScreen screen, double mouseX, double mouseY) {
                return typeOf(screen.getMenu().machineBlock().type().recipes().settings().name())
                        .map(type -> List.of(IGuiClickableArea.createBasic(ARROW_X, ARROW_Y, ARROW_WIDTH, ARROW_HEIGHT, type)))
                        .orElse(List.of());
            }
        });
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(CraftingTableMenu.class, GTStorage.CRAFTING_TABLE_MENU.get(), RecipeTypes.CRAFTING,
                GRID, GRID_SIZE, PLAYER_INVENTORY, PLAYER_INVENTORY_SIZE);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        RecipeViewerLinks.useOpener(GregTechJeiPlugin::show);
        List<ItemStack> hidden = HiddenItems.all();
        if (!hidden.isEmpty()) jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hidden);
        var level = Minecraft.getInstance().level;
        if (level != null) ShownRecipes.start(level);
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        RecipeViewerLinks.useOpener(map -> false);
        ShownRecipes.stop();
    }

    /** @param map full name in the original */
    static Optional<RecipeType<IndexedRecipe>> typeOf(String map) {
        return Optional.ofNullable(TYPES.get(map));
    }

    /** Opens the page of a recipe map, as clicking on the anvil's foot or the mortar's rim did in the original. */
    public static boolean show(String map) {
        IJeiRuntime current = runtime;
        Optional<RecipeType<IndexedRecipe>> type = typeOf(map);
        if (current == null || type.isEmpty()) return false;
        current.getRecipesGui().showTypes(List.of(type.get()));
        return true;
    }
}
