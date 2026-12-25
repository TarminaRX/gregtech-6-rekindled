package gregtech.client;

import gregtech.GregTech;
import gregtech.machine.storage.mass.MassStorageBlock;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** The number of items on the front of a mass storage. */
final class StorageDigits {
    /** Width and height of a digit in sixteenths of a block. */
    static final int SIZE = 2;
    static final int BOTTOM = 12;
    /** How far they are in front of the block. */
    static final float GAP = 0.005F;
    private static final int BLOCK = 16;
    private static final int RED = 0xFF0000;
    private static final List<String> FULL = List.of("1", "0", "0", "percent");

    /**
     * @param x       left edge as seen from the front, in sixteenths
     * @param texture has the digit four times
     */
    record Digit(int x, ResourceLocation texture, int color) {}

    private StorageDigits() {}

    static List<Digit> of(MassStorageBlock block, int amount) {
        MassStorageBlock.Kind kind = block.kind();
        boolean isFull = amount >= block.capacity();
        List<String> characters = isFull && kind.showsPercentWhenFull() ? FULL
                : Integer.toString(amount).chars().mapToObj(digit -> String.valueOf((char) digit)).toList();
        // Boxes have an overflow of a few more than they can show.
        if (characters.size() > kind.digits()) characters = characters.subList(characters.size() - kind.digits(), characters.size());
        // Numbers end at the right edge of the field in the middle. "100%" is as wide as four digits and in the centre.
        int end = characters == FULL ? (BLOCK + FULL.size() * SIZE) / 2 : (BLOCK + kind.digits() * SIZE) / 2;
        List<Digit> digits = new ArrayList<>();
        for (int i = 0; i < characters.size(); i++) {
            digits.add(new Digit(end - (characters.size() - i) * SIZE, GregTech.id("block/mass_storage/digit_" + characters.get(i)),
                    isFull ? RED : kind.digitColor()));
        }
        return List.copyOf(digits);
    }
}
