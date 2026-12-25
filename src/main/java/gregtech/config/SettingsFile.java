package gregtech.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * One file of settings. Paths follow the original's categories: dots in a category name are nested sections, as they were in its files.
 */
final class SettingsFile {
    private final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
    private final List<Consumer<ModConfigSpec>> bindings = new ArrayList<>();
    private ModConfigSpec spec;

    Setting<Boolean> bool(String category, String key, boolean defaultValue, String... comment) {
        return add(category, key, defaultValue, comment, path -> builder.define(path, defaultValue));
    }

    Setting<Integer> integer(String category, String key, int defaultValue, int min, int max, String... comment) {
        checkRange(key, defaultValue, min, max);
        return add(category, key, defaultValue, comment, path -> builder.defineInRange(path, defaultValue, min, max));
    }

    Setting<Double> decimal(String category, String key, double defaultValue, double min, double max, String... comment) {
        checkRange(key, defaultValue, min, max);
        return add(category, key, defaultValue, comment, path -> builder.defineInRange(path, defaultValue, min, max));
    }

    Setting<String> text(String category, String key, String defaultValue, String... comment) {
        return add(category, key, defaultValue, comment, path -> builder.define(path, defaultValue));
    }

    /** A comment above a whole section. */
    void section(String category, String... comment) {
        builder.comment(comment).push(path(category, null));
        builder.pop(path(category, null).size());
    }

    ModConfigSpec spec() {
        if (spec == null) {
            spec = builder.build();
            bindings.forEach(binding -> binding.accept(spec));
        }
        return spec;
    }

    private <T> Setting<T> add(String category, String key, T defaultValue, String[] comment,
                               java.util.function.Function<List<String>, ModConfigSpec.ConfigValue<T>> define) {
        if (spec != null) throw new IllegalStateException("The file is finished, " + category + "." + key + " comes too late");
        Setting<T> setting = new Setting<>(category + "." + key, defaultValue);
        if (comment.length > 0) builder.comment(comment);
        ModConfigSpec.ConfigValue<T> value = define.apply(path(category, key));
        bindings.add(finished -> setting.bind(finished, value));
        return setting;
    }

    private static List<String> path(String category, String key) {
        List<String> path = new ArrayList<>(Arrays.asList(category.split("\\.")));
        if (key != null) path.add(key);
        return path;
    }

    /** Otherwise the game would quietly put the default back into the range, and the defaults must change nothing. */
    private static void checkRange(String key, double defaultValue, double min, double max) {
        if (defaultValue < min || defaultValue > max) throw new IllegalArgumentException(key + ": " + defaultValue + " is not from " + min + " to " + max);
    }
}
