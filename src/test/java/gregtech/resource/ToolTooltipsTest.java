package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.OriginalToolStats;
import gregtech.tool.ToolIds;
import gregtech.tool.gun.Guns;
import gregtech.tool.ToolMaterials;
import gregtech.tool.electric.ElectricToolItem;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compares the tooltips of tools with the original's, colours included. The game of 1.7.10 drew every line but the name grey
 * unless it said otherwise; today such lines are white.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class ToolTooltipsTest {
    private static final long CAPACITY = 1_000_000;

    @Test
    void sameLinesAndColours(MinecraftServer server) {
        Language before = Language.getInstance();
        Language.inject(withGeneratedNames(before));
        try {
            List<String> differences = new ArrayList<>();
            int compared = 0;
            for (Item item : tools()) {
                var id = ToolIds.of(item);
                if (id.isEmpty() || !OriginalToolStats.all().containsKey(id.getAsInt())) continue;
                OriginalToolStats.Stats original = OriginalToolStats.all().get(id.getAsInt());
                for (Map.Entry<String, List<String>> sample : original.tooltips.entrySet()) {
                    ToolMaterials materials = new ToolMaterials(MaterialCatalog.get().material(sample.getKey()), MaterialCatalog.get().material("Spruce"));
                    ItemStack tool = item instanceof ElectricToolItem electric ? electric.create(materials, CAPACITY, CAPACITY) : ((MaterialToolItem) item).create(materials);
                    compared++;
                    compare(item, sample.getKey(), sample.getValue(), tool, differences);
                }
                if (!(item instanceof ElectricToolItem)) compare(item, "nothing", original.bareTooltip, new ItemStack(item), differences);
            }
            assertTrue(compared > 150, "Only " + compared);
            assertEquals(List.of(), differences);
        } finally {
            Language.inject(before);
        }
    }

    private static void compare(Item item, String material, List<String> original, ItemStack tool, List<String> differences) {
        List<Component> lines = new ArrayList<>();
        item.appendHoverText(tool, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
        List<String> expected = original.stream().map(line -> normalize("§7" + line)).toList();
        List<String> actual = lines.stream().map(ToolTooltipsTest::legacy).map(ToolTooltipsTest::normalize).toList();
        if (!expected.equals(actual)) differences.add(item + " of " + material + ":\n  " + expected + "\n  " + actual);
    }

    /** A line in the old colour codes, white where nothing is said. */
    private static String legacy(Component line) {
        StringBuilder text = new StringBuilder();
        line.visit((style, part) -> {
            text.append('§').append(code(style));
            text.append(part);
            return Optional.empty();
        }, Style.EMPTY);
        return text.toString();
    }

    private static char code(Style style) {
        if (style.getColor() == null) return 'f';
        for (net.minecraft.ChatFormatting format : net.minecraft.ChatFormatting.values()) {
            if (format.isColor() && format.getColor() != null && format.getColor() == style.getColor().getValue()) return format.getChar();
        }
        return '?';
    }

    /** Pieces of the same colour in one, empty pieces left out. */
    private static String normalize(String line) {
        StringBuilder result = new StringBuilder();
        char current = 0;
        char colour = 'f';
        StringBuilder piece = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) == '§' && i + 1 < line.length()) {
                char next = line.charAt(++i);
                if (piece.length() > 0) {
                    if (colour != current) result.append('§').append(colour);
                    current = colour;
                    result.append(piece);
                    piece.setLength(0);
                }
                colour = next;
            } else {
                piece.append(line.charAt(i));
            }
        }
        if (piece.length() > 0) {
            if (colour != current) result.append('§').append(colour);
            result.append(piece);
        }
        return result.toString();
    }

    private static List<Item> tools() {
        return Stream.of(GTTools.all().stream(), GTMoreTools.all().stream(), GTElectricTools.all().stream(), Guns.all().stream())
                .flatMap(stream -> stream).<Item>map(tool -> tool.get()).toList();
    }

    /** The names that are made at startup and only reach clients. */
    private static Language withGeneratedNames(Language fallback) {
        Map<ResourceLocation, String> files = new HashMap<>();
        ToolAssets.addNamesTo(files);
        FightAssets.addTo(files);
        JsonObject json = JsonParser.parseString(files.get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        Map<String, String> names = new HashMap<>();
        json.entrySet().forEach(entry -> names.put(entry.getKey(), entry.getValue().getAsString()));
        return new Language() {
            @Override
            public String getOrDefault(String key, String defaultValue) {
                return names.getOrDefault(key, fallback.getOrDefault(key, defaultValue));
            }

            @Override
            public boolean has(String key) {
                return names.containsKey(key) || fallback.has(key);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(FormattedText text) {
                return fallback.getVisualOrder(text);
            }
        };
    }
}
