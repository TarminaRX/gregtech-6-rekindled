package gregtech.integration.jei;

import gregtech.GregTech;
import gregtech.material.ResourceNames;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeOutput;
import gregtech.recipe.viewer.IndexedRecipe;
import gregtech.recipe.viewer.NeiLayout;
import gregtech.recipe.viewer.NeiText;
import gregtech.recipe.viewer.ShownRecipe;
import gregtech.recipe.viewer.ViewedMap;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * One recipe map as NEI showed it: the frame of NEI, the top of the machine's own screen with the items where the machine
 * has its slots, and lines of text about energy and time below.
 *
 * <p>NEI drew from 5 pixels left of the screen and 16 above it, and began the screen at its fourth row. All positions here
 * are those of the screen, moved by that.
 */
final class MapCategory implements IRecipeCategory<IndexedRecipe> {
    static final int WIDTH = 176;
    static final int HEIGHT = 150;
    /** Rows of the machine's screen that NEI left out at the top, and how far down it drew the rest. */
    private static final int SCREEN_SKIPPED = 3;
    private static final int SCREEN_TOP = 8;
    private static final int SCREEN_HEIGHT = 79;
    /** A position on the machine's screen is this far down in the category. */
    private static final int SHIFT_Y = SCREEN_TOP - SCREEN_SKIPPED;
    private static final int TEXT_X = NeiText.X + 5;
    private static final int TEXT_Y = NeiText.FIRST_LINE_Y + 16;
    private static final int TEXT_COLOR = 0xFF000000;
    private static final int FLUID_SIZE = 16;
    private static final String SCREENS = "gregtech:textures/gui/machines/";
    private static final ResourceLocation FRAME = GregTech.id("textures/gui/machine/nei.png");

    private final ViewedMap map;
    private final RecipeType<IndexedRecipe> type;
    private final IDrawableStatic frame;
    private final IDrawableStatic screen;
    private final IDrawable icon;

    MapCategory(ViewedMap map, IGuiHelper gui) {
        this.map = map;
        this.type = typeOf(map);
        this.frame = gui.createDrawable(FRAME, 0, 0, WIDTH, HEIGHT);
        this.screen = gui.createDrawable(screenOf(map), 0, SCREEN_SKIPPED, WIDTH, SCREEN_HEIGHT);
        List<ItemStack> catalysts = map.catalysts().get();
        this.icon = gui.createDrawableItemStack(catalysts.isEmpty() ? new ItemStack(Items.FURNACE) : catalysts.getFirst());
    }

    static RecipeType<IndexedRecipe> typeOf(ViewedMap map) {
        return RecipeType.create(GregTech.MOD_ID, map.path(), IndexedRecipe.class);
    }

    /** The machine's screen, under the name that the importer gives it. */
    static ResourceLocation screenOf(ViewedMap map) {
        String gui = map.settings().gui();
        String file = gui.startsWith(SCREENS) ? gui.substring(SCREENS.length()) : "Default.png";
        return GregTech.id("textures/gui/machine/" + ResourceNames.toSnakeCase(file));
    }

    ViewedMap map() {
        return map;
    }

    @Override
    public RecipeType<IndexedRecipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.literal(map.settings().displayName());
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, IndexedRecipe recipe, IFocusGroup focuses) {
        ShownRecipe shown = recipe.shown();
        List<NeiLayout.Position> inputs = NeiLayout.itemInputs(map.settings());
        for (int i = 0; i < shown.recipe().inputs().size(); i++) {
            int place = map.slotOf().applyAsInt(i);
            if (place >= inputs.size()) break;
            RecipeInput input = shown.recipe().inputs().get(i);
            IRecipeSlotBuilder slot = slot(builder, RecipeIngredientRole.INPUT, inputs.get(place)).addItemStacks(shown.choices().get(i));
            if (input.isKept()) slot.addRichTooltipCallback((view, tooltip) ->
                    tooltip.add(Component.literal("Does not get consumed in the process").withStyle(ChatFormatting.AQUA)));
        }
        List<NeiLayout.Position> outputs = NeiLayout.itemOutputs(map.settings());
        for (int i = 0; i < Math.min(outputs.size(), shown.recipe().outputs().size()); i++) {
            RecipeOutput output = shown.recipe().outputs().get(i);
            IRecipeSlotBuilder slot = slot(builder, RecipeIngredientRole.OUTPUT, outputs.get(i)).addItemStack(output.item());
            if (!output.isCertain()) {
                String text = "Chance: " + chance(output.chance()) + (output.item().getCount() > 1 ? " each" : "");
                slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.literal(text).withStyle(ChatFormatting.AQUA)));
            }
        }
        fluids(builder, RecipeIngredientRole.INPUT, NeiLayout.fluidInputs(map.settings()), shown.recipe().fluidInputs());
        fluids(builder, RecipeIngredientRole.OUTPUT, NeiLayout.fluidOutputs(map.settings()), shown.recipe().fluidOutputs());
        List<ItemStack> catalysts = map.catalysts().get();
        if (!catalysts.isEmpty()) slot(builder, RecipeIngredientRole.CATALYST, NeiLayout.CATALYST).addIngredients(VanillaTypes.ITEM_STACK, catalysts);
    }

    private static void fluids(IRecipeLayoutBuilder builder, RecipeIngredientRole role, List<NeiLayout.Position> places, List<FluidStack> fluids) {
        for (int i = 0; i < Math.min(places.size(), fluids.size()); i++) {
            FluidStack fluid = fluids.get(i);
            slot(builder, role, places.get(i)).setFluidRenderer(Math.max(1, fluid.getAmount()), false, FLUID_SIZE, FLUID_SIZE)
                    .addIngredient(NeoForgeTypes.FLUID_STACK, fluid);
        }
    }

    private static IRecipeSlotBuilder slot(IRecipeLayoutBuilder builder, RecipeIngredientRole role, NeiLayout.Position place) {
        return builder.addSlot(role, place.x(), place.y() + SHIFT_Y);
    }

    /** As the original wrote it, with two decimals. */
    static String chance(int chance) {
        return chance / 100 + "." + (chance % 100 < 10 ? "0" : "") + chance % 100 + "%";
    }

    @Override
    public void draw(IndexedRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        ShownRecipe shown = recipe.shown();
        frame.draw(graphics);
        screen.draw(graphics, 0, SCREEN_TOP);
        var font = Minecraft.getInstance().font;
        for (NeiText.Line line : NeiText.of(shown)) {
            graphics.drawString(font, line.text(), TEXT_X, TEXT_Y + line.row() * NeiText.LINE_HEIGHT, TEXT_COLOR, false);
        }
    }
}
