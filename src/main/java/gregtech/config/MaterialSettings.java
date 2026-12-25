package gregtech.config;

import com.google.gson.reflect.TypeToken;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.material.ReferenceDataLoader;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The original's {@code Materials.cfg}, {@code OreProcessing.cfg} and the stack sizes of its forms, with the same categories and keys.
 * They are applied to the export of materials and forms as it is read at startup, so everything that uses a material sees the changed
 * value: ore blocks, crushing, sifting, crucibles, tools and their recipes.
 */
public final class MaterialSettings {
    static final String FILE = "gregtech-materials.toml";
    static final String ORE_PROCESSING = "oreprocessingoutputmultiplier";
    static final String STACK_SIZES = "stacksizes";

    private static MaterialSettings instance;

    private final SettingsFile file = new SettingsFile();
    private final Map<String, Setting<?>> settings = new HashMap<>();

    private MaterialSettings(List<Material> materials, List<MaterialForm> forms) {
        file.section(ORE_PROCESSING, "How many times as much a material gives when its ores are crushed, sifted or broken by hand.");
        for (Material material : materials) {
            put(ORE_PROCESSING, material.name(), file.integer(ORE_PROCESSING, material.name(), 1, 1, 64));
        }
        file.section(STACK_SIZES, "How many items of each form fit into one slot, never fewer than the form allows (all 64 for ingots, dusts and plates).");
        for (MaterialForm form : forms) {
            put(STACK_SIZES, form.name(), file.integer(STACK_SIZES, form.name(), form.stackSize(), 1, 64));
        }
        for (Material material : materials) {
            String category = material.name();
            put(category, "MultiplierOre", file.integer(category, "MultiplierOre", material.oreMultiplier(), 0, 127,
                    "How many crushed ores one ore of " + material.displayName() + " gives."));
            put(category, "ToolQuality", file.integer(category, "ToolQuality", material.toolQuality(), 0, 127,
                    "The mining level of tools of " + material.displayName() + ", and the level needed to mine its ores and blocks."));
            if (material.toolTypes() > 0) {
                put(category, "ToolSpeed", file.decimal(category, "ToolSpeed", material.toolSpeed(), 0, Float.MAX_VALUE, "How fast its tools mine."));
                put(category, "ToolDurability", file.integer(category, "ToolDurability", (int) Math.min(Integer.MAX_VALUE, material.toolDurability()),
                        0, Integer.MAX_VALUE, "How much its tools can do before they break."));
                put(category, "ToolHandle", file.text(category, "ToolHandle", material.handleMaterial(), "The material of the handle of its tools."));
            }
        }
    }

    /** Described from the export when first needed. */
    public static synchronized MaterialSettings get() {
        if (instance == null) {
            instance = new MaterialSettings(ReferenceDataLoader.read("materials.json", new TypeToken<List<Material>>() {}),
                    ReferenceDataLoader.read("prefixes.json", new TypeToken<List<MaterialForm>>() {}));
        }
        return instance;
    }

    ModConfigSpec spec() {
        return file.spec();
    }

    /** One setting by its original category and key, or null. Tests change values through it. */
    @SuppressWarnings("unchecked")
    public <T> Setting<T> setting(String category, String key) {
        return (Setting<T>) settings.get(category + "." + key);
    }

    /** The materials as the settings want them. Called by the catalog as it reads them. */
    public static List<Material> apply(List<Material> materials) {
        MaterialSettings settings = get();
        return materials.stream().map(settings::apply).toList();
    }

    /** The forms as the settings want them. */
    public static List<MaterialForm> applyToForms(List<MaterialForm> forms) {
        MaterialSettings settings = get();
        return forms.stream().map(form -> {
            Setting<Integer> size = settings.setting(STACK_SIZES, form.name());
            if (size == null || size.get() == form.stackSize()) return form;
            return copy(form, Map.of("stackSize", Math.max(form.minimumStackSize(), Math.min(64, size.get()))));
        }).toList();
    }

    Material apply(Material material) {
        Map<String, Object> changes = new HashMap<>();
        change(changes, "oreProcessingMultiplier", material.oreProcessingMultiplier(), setting(ORE_PROCESSING, material.name()));
        change(changes, "oreMultiplier", material.oreMultiplier(), setting(material.name(), "MultiplierOre"));
        change(changes, "toolQuality", material.toolQuality(), setting(material.name(), "ToolQuality"));
        if (material.toolTypes() > 0) {
            Setting<Double> speed = setting(material.name(), "ToolSpeed");
            if (speed != null && speed.get().floatValue() != material.toolSpeed()) changes.put("toolSpeed", speed.get().floatValue());
            Setting<Integer> durability = setting(material.name(), "ToolDurability");
            if (durability != null && durability.get() != material.toolDurability()) changes.put("toolDurability", (long) durability.get());
            change(changes, "handleMaterial", material.handleMaterial(), setting(material.name(), "ToolHandle"));
        }
        return changes.isEmpty() ? material : copy(material, changes);
    }

    private static void change(Map<String, Object> changes, String component, Object current, Setting<?> setting) {
        if (setting != null && !setting.get().equals(current)) changes.put(component, setting.get());
    }

    private void put(String category, String key, Setting<?> setting) {
        settings.put(category + "." + key, setting);
    }

    /** A copy of a record with some of its components changed. */
    static <R extends Record> R copy(R record, Map<String, Object> changes) {
        try {
            RecordComponent[] components = record.getClass().getRecordComponents();
            Object[] values = new Object[components.length];
            Class<?>[] types = new Class<?>[components.length];
            for (int i = 0; i < components.length; i++) {
                types[i] = components[i].getType();
                values[i] = changes.containsKey(components[i].getName()) ? changes.get(components[i].getName())
                        : components[i].getAccessor().invoke(record);
            }
            @SuppressWarnings("unchecked")
            Constructor<R> constructor = (Constructor<R>) record.getClass().getDeclaredConstructor(types);
            return constructor.newInstance(values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot change " + changes.keySet() + " of " + record, e);
        }
    }
}
