package gregtech.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.function.Supplier;

/**
 * One setting of the original, under its original name. Gives its default until the file it lives in is loaded, so that code which runs
 * before that, and tests without a game, still work. Tests change it with {@link #set}.
 */
public final class Setting<T> implements Supplier<T> {
    private final String name;
    private final T defaultValue;
    private ModConfigSpec spec;
    private ModConfigSpec.ConfigValue<T> value;
    private volatile T override;

    Setting(String name, T defaultValue) {
        this.name = name;
        this.defaultValue = defaultValue;
    }

    void bind(ModConfigSpec spec, ModConfigSpec.ConfigValue<T> value) {
        this.spec = spec;
        this.value = value;
    }

    /** The original's category and key, such as {@code general.ItemDespawnTime}. */
    public String name() {
        return name;
    }

    public T defaultValue() {
        return defaultValue;
    }

    @Override
    public T get() {
        T forced = override;
        if (forced != null) return forced;
        if (spec == null || !spec.isLoaded()) return defaultValue;
        return value.get();
    }

    /** Only for tests: uses another value until the result is closed. */
    public Restore set(T forced) {
        T before = override;
        override = forced;
        return () -> override = before;
    }

    /** Puts a setting back as it was. */
    public interface Restore extends AutoCloseable {
        @Override
        void close();
    }
}
