package gregtech.recipe;

import gregtech.item.CanvasPicture;
import gregtech.item.UsbData;
import gregtech.registry.GTPaper;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Writes what is on a piece of paper, or how a block looks, on a USB stick. Nothing is used up. */
final class VisualScannerSource implements RecipeSource {
    /** Where the components of a book are in the content. */
    static final String COMPONENTS = "components";
    /** Where the number of a map is in the content. */
    static final String MAP_ID = "map_id";
    private static final long ENERGY_PER_TICK = 16;
    private static final long PAPER = 64;
    private static final long BOOK_OR_BLOCK = 512;

    private record Scan(UsbData data, long duration) {
        static Scan of(String kind, CompoundTag content, long duration) {
            return new Scan(new UsbData(UsbSticks.TIER, kind, content), duration);
        }
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        if (inputs.size() < 2 || inputs.get(0).isEmpty() || inputs.get(1).isEmpty()) return Optional.empty();
        // If both are sticks, the second one is looked at. No scanner can see what is on it.
        int stickSlot = UsbSticks.isStick(inputs.get(0)) ? 0 : 1;
        ItemStack stick = inputs.get(stickSlot).copyWithCount(1);
        ItemStack scanned = inputs.get(1 - stickSlot).copyWithCount(1);
        if (!UsbSticks.isStick(stick)) return Optional.empty();
        return scan(level, scanned).map(scan -> new MachineRecipe(List.of(scanned, stick), List.of(scan.data.writeTo(stick), scanned), ENERGY_PER_TICK, scan.duration));
    }

    private static Optional<Scan> scan(Level level, ItemStack scanned) {
        if (scanned.is(GTPaper.BLUEPRINT.asItem())) {
            return UsbData.of(scanned, UsbData.BLUEPRINT).map(content -> Scan.of(UsbData.BLUEPRINT, content, PAPER));
        }
        if (GTPaper.isCanvas(scanned)) return UsbData.of(scanned, UsbData.CANVAS).map(content -> Scan.of(UsbData.CANVAS, content, PAPER));
        if (isBook(scanned) && hasTitle(scanned.get(DataComponents.WRITTEN_BOOK_CONTENT))) {
            return saveBook(level, scanned).map(content -> Scan.of(UsbData.BOOK, content, BOOK_OR_BLOCK));
        }
        if (scanned.is(Items.FILLED_MAP)) {
            return Optional.ofNullable(scanned.get(DataComponents.MAP_ID)).map(map -> {
                CompoundTag content = new CompoundTag();
                content.putInt(MAP_ID, map.id());
                return Scan.of(UsbData.MAP, content, PAPER);
            });
        }
        return ScannedBlocks.of(scanned).map(state -> Scan.of(UsbData.CANVAS, CanvasPicture.write(state), BOOK_OR_BLOCK));
    }

    private static boolean isBook(ItemStack stack) {
        return stack.is(Items.WRITTEN_BOOK) || stack.is(GTPaper.PRINTED_PAGES.asItem()) || stack.is(GTPaper.MANY_PRINTED_PAGES.asItem());
    }

    private static boolean hasTitle(WrittenBookContent book) {
        return book != null && !book.title().raw().isEmpty();
    }

    /** Everything that makes this book different from others, also a name from an anvil. */
    private static Optional<CompoundTag> saveBook(Level level, ItemStack book) {
        if (level == null) return Optional.empty();
        Optional<Tag> components = DataComponentPatch.CODEC.encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), book.getComponentsPatch()).result();
        return components.map(saved -> {
            CompoundTag content = new CompoundTag();
            content.put(COMPONENTS, saved);
            return content;
        });
    }

    /** As in the original, automation can bring everything. */
    @Override
    public boolean accepts(Level level, ItemStack input) {
        return true;
    }
}
