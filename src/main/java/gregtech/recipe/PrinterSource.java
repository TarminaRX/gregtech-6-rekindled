package gregtech.recipe;

import gregtech.book.BookText;
import gregtech.item.Blueprint;
import gregtech.item.UsbData;
import gregtech.registry.GTBooks;
import gregtech.registry.GTFluids;
import gregtech.registry.GTPaper;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Prints what is on a USB stick, which stays in the machine. The ink is dye. */
final class PrinterSource implements FluidRecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    /** For a whole page. Pictures take a ninth of each colour. */
    private static final int INK = 144;
    private static final int MOST_PAGES_OF_A_SMALL_BOOK = 50;
    private static final List<String> COLORS = List.of("black", "cyan", "magenta", "yellow");
    /** All that any recipe takes. */
    private static final List<String> INKS = Stream.concat(COLORS.stream(), Stream.of("white", "blue")).toList();

    private record Job(int paper, ItemStack print, List<FluidStack> ink, long duration) {}

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        List<ItemStack> items = inputs.items();
        if (items.isEmpty() || items.getFirst().isEmpty()) return Optional.empty();
        ItemStack stick = ItemStack.EMPTY;
        ItemStack paper = ItemStack.EMPTY;
        for (ItemStack item : items) {
            if (stick.isEmpty() && UsbSticks.isStick(item)) stick = item;
            else if (!item.isEmpty()) paper = item;
        }
        Optional<UsbData> data = UsbData.of(stick);
        if (data.isEmpty() || paper.isEmpty()) return Optional.empty();
        RecipeInput keptStick = RecipeInput.kept(stick);
        ItemStack blank = paper;
        return print(level, data.get(), paper)
                .map(job -> new MachineRecipe(List.of(RecipeInput.used(blank.copyWithCount(job.paper)), keptStick),
                        List.of(RecipeOutput.certain(job.print)), job.ink, List.of(), ENERGY_PER_TICK, job.duration))
                .filter(inputs::areEnoughFor);
    }

    private static Optional<Job> print(Level level, UsbData data, ItemStack paper) {
        return switch (data.kind()) {
            case UsbData.CANVAS -> {
                boolean isBlank = GTPaper.isCanvas(paper) && UsbData.of(paper).isEmpty();
                yield isBlank ? Optional.of(new Job(1, data.writeTo(paper.copyWithCount(1)), everyColor(), 64)) : Optional.empty();
            }
            case UsbData.BLUEPRINT -> {
                if (paper.is(GTPaper.EMPTY_BLUEPRINT.asItem())) yield Optional.of(new Job(1, blueprint(level, data), List.of(ink("white", 9)), 32));
                yield paper.is(Items.PAPER) ? Optional.of(new Job(1, blueprint(level, data), List.of(ink("blue", 1)), 128)) : Optional.empty();
            }
            case UsbData.BOOK -> paper.is(Items.PAPER) ? book(level, data.content()) : Optional.empty();
            case UsbData.MATERIAL -> paper.is(Items.PAPER) ? dictionary(data.content()) : Optional.empty();
            case UsbData.MAP -> paper.is(Items.MAP) && data.content().contains(VisualScannerSource.MAP_ID)
                    ? Optional.of(new Job(1, map(data.content().getInt(VisualScannerSource.MAP_ID)), everyColor(), 64)) : Optional.empty();
            default -> Optional.empty();
        };
    }

    /** It is named after what it makes. */
    private static ItemStack blueprint(Level level, UsbData data) {
        ItemStack print = data.writeTo(new ItemStack(GTPaper.BLUEPRINT));
        if (level == null) return print;
        ItemStack made = Blueprint.read(level.registryAccess(), data.content()).map(blueprint -> resultOf(level, blueprint)).orElse(ItemStack.EMPTY);
        if (!made.isEmpty()) print.set(DataComponents.CUSTOM_NAME, made.getHoverName());
        return print;
    }

    private static ItemStack resultOf(Level level, Blueprint blueprint) {
        CraftingInput grid = CraftingInput.of(Blueprint.WIDTH, Blueprint.WIDTH, blueprint.grid());
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(recipe -> recipe.value().assemble(grid, level.registryAccess())).orElse(blueprint.result());
    }

    private static Optional<Job> book(Level level, CompoundTag content) {
        if (level == null) return Optional.empty();
        DataComponentPatch components = DataComponentPatch.CODEC.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                content.get(VisualScannerSource.COMPONENTS)).result().orElse(DataComponentPatch.EMPTY);
        Optional<BookText.Cover> cover = BookText.coverOf(components);
        if (cover.isEmpty() || cover.get().author().isEmpty()) return Optional.empty();
        return Optional.of(pages(components, BookText.originalPageCount(components) > MOST_PAGES_OF_A_SMALL_BOOK));
    }

    /** The dictionary of a material that a molecular scanner saw, if it has one. */
    private static Optional<Job> dictionary(CompoundTag content) {
        return GTBooks.dictionary(content.getString(MolecularScannerRecipes.MATERIAL)).map(book -> pages(book.getComponentsPatch(),
                book.is(GTBooks.get(GTBooks.MATERIAL_DICTIONARY + 1))));
    }

    private static Job pages(DataComponentPatch components, boolean isLarge) {
        ItemLike pages = isLarge ? GTPaper.MANY_PRINTED_PAGES : GTPaper.PRINTED_PAGES;
        ItemStack print = new ItemStack(pages);
        print.applyComponents(components);
        return isLarge ? new Job(6, print, List.of(ink("black", 1)), 1024) : new Job(3, print, List.of(ink("black", 2)), 512);
    }

    private static ItemStack map(int id) {
        ItemStack map = new ItemStack(Items.FILLED_MAP);
        map.set(DataComponents.MAP_ID, new MapId(id));
        return map;
    }

    private static List<FluidStack> everyColor() {
        return COLORS.stream().map(color -> ink(color, 9)).toList();
    }

    private static FluidStack ink(String color, int part) {
        return new FluidStack(GTFluids.get("dye.chemical." + color), INK / part);
    }

    /** As in the original, automation can bring everything. */
    @Override
    public boolean accepts(Level level, ItemStack input) {
        return true;
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return INKS.stream().anyMatch(color -> input.is(GTFluids.get("dye.chemical." + color)));
    }
}
