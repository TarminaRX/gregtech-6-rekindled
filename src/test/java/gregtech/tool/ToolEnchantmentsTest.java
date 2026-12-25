package gregtech.tool;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialEnchantments;
import gregtech.material.MaterialEnchantments.Leveled;
import gregtech.material.MaterialEnchantments.Use;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTTools;
import gregtech.tool.gun.Guns;
import gregtech.tool.electric.ElectricToolItem;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the enchantments of every tool of every material with what the original's tools really carried. */
@ExtendWith(EphemeralTestServerProvider.class)
class ToolEnchantmentsTest {
    private static final long CAPACITY = 1_000_000;
    /** The original's tools that the port has, by their damage value. */
    private static final Map<Integer, DeferredItem<? extends MaterialToolItem>> SIMPLE = Map.ofEntries(
            Map.entry(0, GTTools.SWORD), Map.entry(2, GTTools.PICKAXE), Map.entry(4, GTTools.SHOVEL), Map.entry(6, GTTools.AXE),
            Map.entry(8, GTTools.HOE), Map.entry(10, GTTools.SAW), Map.entry(12, GTTools.HARD_HAMMER), Map.entry(14, GTTools.SOFT_HAMMER),
            Map.entry(16, GTTools.WRENCH), Map.entry(18, GTTools.FILE), Map.entry(20, GTTools.CROWBAR), Map.entry(22, GTTools.SCREWDRIVER),
            Map.entry(26, GTTools.WIRE_CUTTER), Map.entry(30, GTElectricTools.BRANCH_CUTTER), Map.entry(34, GTTools.KNIFE),
            Map.entry(44, GTTools.PLUNGER), Map.entry(46, GTTools.ROLLING_PIN), Map.entry(48, GTTools.CHISEL), Map.entry(52, GTTools.MONKEY_WRENCH),
            Map.entry(54, GTTools.BENDING_CYLINDER), Map.entry(62, GTTools.MAGNIFYING_GLASS), Map.entry(64, GTTools.SCISSORS),
            Map.entry(66, GTTools.PINCERS), Map.entry(72, GTTools.HAND_DRILL));

    @Test
    void everyToolOfEveryMaterialAsInTheOriginal(MinecraftServer server) throws IOException {
        JsonObject file = read();
        Map<Integer, MaterialToolItem> tools = portTools();
        Map<String, List<Leveled>> expected = new HashMap<>();
        for (JsonElement element : file.getAsJsonArray("samples")) {
            JsonObject sample = element.getAsJsonObject();
            List<Leveled> enchantments = new ArrayList<>();
            for (JsonElement entry : sample.getAsJsonArray("enchantments")) {
                JsonObject enchantment = entry.getAsJsonObject();
                enchantments.add(new Leveled(MaterialEnchantments.idOf(enchantment.get("enchantment").getAsString()), enchantment.get("level").getAsInt()));
            }
            expected.put(sample.get("tool").getAsInt() + " " + sample.get("material").getAsString(), enchantments);
        }
        int compared = 0, enchanted = 0;
        for (JsonElement element : file.getAsJsonArray("tools")) {
            JsonObject exported = element.getAsJsonObject();
            int id = exported.get("id").getAsInt();
            MaterialToolItem tool = tools.get(id);
            if (tool == null) continue;
            Set<Use> uses = EnumSet.noneOf(Use.class);
            if (exported.get("mining").getAsBoolean()) uses.add(Use.TOOL);
            if (exported.get("weapon").getAsBoolean()) uses.add(Use.WEAPON);
            if (exported.get("ranged").getAsBoolean()) uses.add(Use.RANGED);
            assertEquals(uses, Set.copyOf(tool.properties().enchantedAs()), exported.get("stats").getAsString());
            for (Material material : MaterialCatalog.get().materials()) {
                // The original stored the number of a material on its tools, and two hidden elements share one.
                if (material.name().equals("Unpentoctium")) continue;
                List<Leveled> want = expected.getOrDefault(id + " " + material.name(), List.of());
                assertEquals(want, tool.materialEnchantments(make(tool, material)), exported.get("stats").getAsString() + " of " + material.name());
                compared++;
                if (!want.isEmpty()) enchanted++;
            }
        }
        assertTrue(tools.size() >= 60, "Only " + tools.size());
        assertTrue(enchanted > 7000, "Only " + enchanted + " of " + compared);
    }

    @Test
    void theGameSeesThem(MinecraftServer server) {
        var lookup = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> sharpness = lookup.getOrThrow(Enchantments.SHARPNESS);
        ItemStack hammer = GTTools.HARD_HAMMER.get().create(ToolMaterials.of("Steel", "Wood"));
        // The PARITY note: a steel hammer has Sharpness II.
        assertEquals(2, hammer.getEnchantmentLevel(sharpness));
        ItemEnchantments all = hammer.getAllEnchantments(lookup);
        assertEquals(1, all.size());
        assertFalse(hammer.isEnchanted(), "Nothing is stored");
        // What a bath or an anvil stores wins.
        hammer.enchant(sharpness, 4);
        assertEquals(4, hammer.getEnchantmentLevel(sharpness));
        for (String id : List.of("werebane", "disjunction", "dissolving", "radioactivity")) {
            assertTrue(lookup.get(net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath("gregtech", id))).isPresent(), id);
        }
        // Empty electric tools have none, as in the original.
        ElectricToolItem chainsaw = GTElectricTools.get("chainsaw_lv");
        assertEquals(3, chainsaw.create(ToolMaterials.of("Steel", "Orange"), CAPACITY, CAPACITY).getEnchantmentLevel(sharpness) + 1);
        assertEquals(0, chainsaw.create(ToolMaterials.of("Steel", "Orange"), CAPACITY, 0).getEnchantmentLevel(sharpness));
    }

    @Test
    void tooltipsListThemLast(MinecraftServer server) {
        ItemStack hammer = GTTools.HARD_HAMMER.get().create(ToolMaterials.of("Steel", "Wood"));
        List<Component> lines = new ArrayList<>();
        hammer.getItem().appendHoverText(hammer, Item.TooltipContext.of(server.registryAccess()), lines, TooltipFlag.NORMAL);
        assertEquals(List.of("tooltip.gregtech.tool.durability_line", "tooltip.gregtech.tool.level", "tooltip.gregtech.tool.melee_line",
                "tooltip.gregtech.tool.mining_speed", "tooltip.gregtech.tool.crafting_uses", "enchantment.minecraft.sharpness"), keys(lines));
        assertEquals("51_200 / 51_200", argument(line(lines, "durability_line"), 0));
        assertEquals("+7.0 (= 4.0 Hearts)", argument(line(lines, "melee_line"), 0).replace("tooltip.gregtech.tool.hearts", " (= 4.0 Hearts)"));
        assertEquals("Sharpness II", lines.getLast().getString());
        List<Component> bare = new ArrayList<>();
        GTTools.HARD_HAMMER.get().appendHoverText(GTTools.HARD_HAMMER.toStack(), Item.TooltipContext.EMPTY, bare, TooltipFlag.NORMAL);
        assertEquals(List.of("tooltip.gregtech.tool.durability_multiplier", "tooltip.gregtech.tool.base_level", "tooltip.gregtech.tool.melee_base_line",
                "tooltip.gregtech.tool.speed_multiplier"), keys(bare));
        assertEquals("0.75", argument(line(bare, "speed_multiplier"), 0));
        assertEquals("12", MaterialToolItem.number(12));
        assertEquals("1_234_567", MaterialToolItem.number(1_234_567));
        assertEquals("9999", MaterialToolItem.number(9999));
    }

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(Component::getContents).filter(contents -> contents instanceof TranslatableContents)
                .map(contents -> ((TranslatableContents) contents).getKey()).filter(key -> !key.endsWith(".tooltip")).toList();
    }

    private static Component line(List<Component> lines, String key) {
        return lines.stream().filter(line -> line.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("tooltip.gregtech.tool." + key)).findFirst().orElseThrow();
    }

    private static String argument(Component line, int index) {
        Object argument = ((TranslatableContents) line.getContents()).getArgs()[index];
        return argument instanceof Component component ? component.getString() : String.valueOf(argument);
    }

    @Test
    void disjunctionWeakensEndermen(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.SWORD.get().create(ToolMaterials.of("Silver", "Wood")));
            EnderMan enderman = EntityType.ENDERMAN.create(site.level);
            enderman.setPos(Vec3.atBottomCenterOf(site.center()));
            site.level.addFreshEntity(enderman);
            Zombie zombie = EntityType.ZOMBIE.create(site.level);
            zombie.setPos(Vec3.atBottomCenterOf(site.center().east(3)));
            site.level.addFreshEntity(zombie);
            player.attack(enderman);
            player.resetAttackStrengthTicker();
            player.attack(zombie);
            // Silver gives Disjunction IV: 40 seconds of Weakness and Poison III.
            assertEquals(800, enderman.getEffect(MobEffects.WEAKNESS).getDuration(), 1);
            assertEquals(2, enderman.getEffect(MobEffects.POISON).getAmplifier());
            assertFalse(zombie.hasEffect(MobEffects.WEAKNESS));
            enderman.discard();
            zombie.discard();
        });
    }

    private static ItemStack make(MaterialToolItem tool, Material material) {
        ToolMaterials materials = new ToolMaterials(material, material);
        return tool instanceof ElectricToolItem electric ? electric.create(materials, CAPACITY, CAPACITY) : tool.create(materials);
    }

    private static Map<Integer, MaterialToolItem> portTools() {
        Map<Integer, MaterialToolItem> tools = new HashMap<>();
        SIMPLE.forEach((id, tool) -> tools.put(id, tool.get()));
        GTMoreTools.entries().forEach(entry -> tools.put(entry.originalId(), entry.item().get()));
        GTElectricTools.electric().forEach(tool -> tools.put(tool.get().type().originalId(), tool.get()));
        Guns.all().forEach(gun -> tools.put(gun.get().type().originalId(), gun.get()));
        return tools;
    }

    private static JsonObject read() throws IOException {
        try (Reader reader = Files.newBufferedReader(Path.of(System.getProperty("gregtech.projectDir"), "reference/enchantments.json"))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
