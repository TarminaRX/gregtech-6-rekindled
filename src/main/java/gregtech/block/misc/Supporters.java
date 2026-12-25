package gregtech.block.misc;

import net.minecraft.util.StringRepresentable;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Those who have supported the original mod, as its own lists say. Nobody has been added for years. */
public final class Supporters {
    public enum Rank implements StringRepresentable {
        NONE, SILVER, GOLD;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final Set<String> GOLD = read("gold");
    private static final Set<String> SILVER = read("silver");

    private Supporters() {}

    private static Set<String> read(String name) {
        try (InputStream file = Supporters.class.getResourceAsStream("/gregtech_supporters/" + name + ".txt")) {
            if (file == null) throw new IllegalStateException("The list of supporters is missing: " + name);
            return new String(file.readAllBytes(), StandardCharsets.UTF_8).lines().map(Supporters::key).filter(line -> !line.isEmpty()).collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    /** @param name of a player, or their unique id */
    public static Rank rankOf(String name) {
        String key = key(name);
        return GOLD.contains(key) ? Rank.GOLD : SILVER.contains(key) ? Rank.SILVER : Rank.NONE;
    }
}
