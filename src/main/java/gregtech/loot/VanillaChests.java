package gregtech.loot;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import gregtech.GregTech;
import gregtech.machine.storage.DungeonLoot;
import gregtech.resource.LootData;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Puts vanilla's ten kinds of chests as the original left them in the place of today's, as they load. Other mods add to
 * them afterwards, so what they add stays, and so does what loot modifiers do.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class VanillaChests {
    private static final Map<ResourceLocation, String> OLD_NAMES = DungeonLoot.VANILLA.stream()
            .collect(Collectors.toUnmodifiableMap(kind -> kind.table().location(), DungeonLoot.Kind::oldName));
    private static final Map<String, JsonObject> TABLES = new ConcurrentHashMap<>();

    private VanillaChests() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void replace(LootTableLoadEvent event) {
        String oldName = OLD_NAMES.get(event.getName());
        if (oldName == null) return;
        JsonObject json = TABLES.computeIfAbsent(oldName, name -> LootData.table(OldChests.named(name).orElseThrow(), new int[1]));
        LootTable table = LootTable.DIRECT_CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, event.getRegistries()), json).getOrThrow();
        table.setLootTableId(event.getName());
        event.setTable(table);
    }
}
