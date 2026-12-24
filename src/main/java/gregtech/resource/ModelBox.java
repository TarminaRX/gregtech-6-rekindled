package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.Direction;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;

/**
 * A box in a block model, in sixteenths of a block.
 *
 * @param sides the sides that can be seen
 */
record ModelBox(int fromX, int fromY, int fromZ, int toX, int toY, int toZ, Set<Direction> sides) {
    static final Set<Direction> ALL = EnumSet.allOf(Direction.class);

    private static final int FULL_BRIGHTNESS = 15;
    private static final int BLOCK = 16;

    /**
     * The box as an element of a model.
     *
     * @param textureOf  the texture variable for each side, such as {@code #all}
     * @param isTinted   whether it takes the colour of the material
     */
    JsonObject element(Function<Direction, String> textureOf, boolean isTinted, boolean glows) {
        JsonObject faces = new JsonObject();
        for (Direction side : sides) {
            JsonObject face = new JsonObject();
            face.addProperty("texture", textureOf.apply(side));
            if (isTinted) face.addProperty("tintindex", 0);
            if (touchesNeighbour(side)) face.addProperty("cullface", side.getName());
            faces.add(side.getName(), face);
        }
        JsonObject element = new JsonObject();
        element.add("from", array(fromX, fromY, fromZ));
        element.add("to", array(toX, toY, toZ));
        element.add("faces", faces);
        if (glows) {
            JsonObject light = new JsonObject();
            light.addProperty("block_light", FULL_BRIGHTNESS);
            light.addProperty("sky_light", FULL_BRIGHTNESS);
            element.add("neoforge_data", light);
        }
        return element;
    }

    /** Whether a side is hidden as soon as there is a solid block next to it. */
    private boolean touchesNeighbour(Direction side) {
        return switch (side) {
            case DOWN -> fromY == 0;
            case UP -> toY == BLOCK;
            case NORTH -> fromZ == 0;
            case SOUTH -> toZ == BLOCK;
            case WEST -> fromX == 0;
            case EAST -> toX == BLOCK;
        };
    }

    private static JsonArray array(int... values) {
        JsonArray array = new JsonArray();
        for (int value : values) array.add(value);
        return array;
    }
}
