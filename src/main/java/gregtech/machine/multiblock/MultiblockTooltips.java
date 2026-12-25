package gregtech.machine.multiblock;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import gregtech.machine.MachineDefinition;
import gregtech.material.ResourceNames;
import gregtech.registry.GTMultiblocks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What the original tells about building large machines. import_multiblock_textures.py collects it from the source. */
public final class MultiblockTooltips {
    private static final String CLASS_PREFIX = "MultiTileEntity";
    private static final Map<String, List<String>> BY_CLASS = read();

    private MultiblockTooltips() {}

    private static Map<String, List<String>> read() {
        try (Reader file = new InputStreamReader(
                MultiblockTooltips.class.getResourceAsStream("/gregtech/multiblock_tooltips.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(file, new TypeToken<TreeMap<String, List<String>>>() {}.getType());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** All lines in English by their translation key. */
    public static Map<String, String> english() {
        Map<String, String> names = new TreeMap<>();
        BY_CLASS.forEach((name, lines) -> {
            // Such a line goes on with the name of the wall that the machine is built of.
            for (int i = 0; i < lines.size(); i++) names.put(key(name, i), lines.get(i).endsWith(" ") ? lines.get(i) + "%s" : lines.get(i));
        });
        return names;
    }

    private static String key(String className, int line) {
        return "tooltip.gregtech.multiblock." + ResourceNames.toSnakeCase(className.substring(CLASS_PREFIX.length())) + "." + (line + 1);
    }

    /** Adds the instructions for a main block. */
    public static void addStructure(MachineDefinition definition, List<Component> lines) {
        String className = definition.originalClass().substring(definition.originalClass().lastIndexOf('.') + 1);
        // Tanks of wood and of metal share theirs.
        BY_CLASS.keySet().stream().filter(className::startsWith).findFirst().ifPresent(name -> {
            lines.add(line("structure", ChatFormatting.AQUA));
            int wall = definition.parameters().getInt("gt.design");
            Component wallName = wall == 0 ? Component.empty() : GTMultiblocks.part(wall).getName();
            for (int i = 0; i < BY_CLASS.get(name).size(); i++) {
                lines.add(Component.translatable(key(name, i), wallName).withStyle(ChatFormatting.WHITE));
            }
        });
    }

    /** The lines that main blocks and parts have in common. */
    public static void addTools(List<Component> lines) {
        lines.add(line("build", ChatFormatting.DARK_GRAY));
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
    }

    /** @param key below {@code tooltip.gregtech.multiblock.}, see MultiblockAssets */
    public static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.multiblock." + key, values).withStyle(color);
    }
}
