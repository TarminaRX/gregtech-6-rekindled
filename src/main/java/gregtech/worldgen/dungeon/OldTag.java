package gregtech.worldgen.dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The data that the original placed a machine with, in its own words: names such as "gt.facing" and values as the original typed
 * them. Values are numbers, strings, other tags, lists, {@link OldStack}s and {@link KeyNumber}s. It is turned into today's data
 * only when the machine is built.
 */
public final class OldTag {
    private final Map<String, Object> values = new LinkedHashMap<>();

    /** One of the five keys of a dungeon, which get their real numbers from the dungeon. */
    public record KeyNumber(int index) {}

    /**
     * Like the original's {@code UT.NBT.make}: pairs of names and values. Booleans become bytes, and null values are left out.
     */
    public static OldTag make(Object... pairs) {
        OldTag tag = new OldTag();
        for (int i = 1; i < pairs.length; i += 2) tag.put(pairs[i - 1].toString(), pairs[i]);
        return tag;
    }

    public OldTag put(String name, Object value) {
        if (value == null) return this;
        if (value instanceof Boolean flag) value = (byte) (flag ? 1 : 0);
        values.put(name, value);
        return this;
    }

    public Map<String, Object> values() {
        return Collections.unmodifiableMap(values);
    }

    public Object get(String name) {
        return values.get(name);
    }

    public boolean has(String name) {
        return values.containsKey(name);
    }

    public int getInt(String name) {
        return values.get(name) instanceof Number number ? number.intValue() : 0;
    }

    public String getString(String name) {
        return values.get(name) instanceof String text ? text : null;
    }

    @SuppressWarnings("unchecked")
    public List<Object> getList(String name) {
        return values.get(name) instanceof List<?> list ? (List<Object>) list : List.of();
    }

    public OldTag copy() {
        OldTag copy = new OldTag();
        values.forEach((name, value) -> copy.values.put(name, value instanceof OldTag tag ? tag.copy() : value instanceof List<?> list ? new ArrayList<>(list) : value));
        return copy;
    }

    /** Like the original's {@code UT.NBT.makeInv}: one entry for every stack that is there, with its slot. */
    public static List<Object> inventory(OldStack... stacks) {
        List<Object> inventory = new ArrayList<>();
        for (int slot = 0; slot < stacks.length; slot++) if (stacks[slot] != null) inventory.add(stacks[slot].inSlot(slot));
        return inventory;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof OldTag tag && tag.values.equals(values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }

    @Override
    public String toString() {
        return values.toString();
    }
}
