package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.SmallOreLoot;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Kinds of entries for loot tables. */
public final class GTLoot {
    private static final DeferredRegister<LootPoolEntryType> ENTRIES =
            DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, GregTech.MOD_ID);

    public static final DeferredHolder<LootPoolEntryType, LootPoolEntryType> SMALL_ORE =
            ENTRIES.register("small_ore", () -> new LootPoolEntryType(SmallOreLoot.CODEC));

    private GTLoot() {}

    public static void register(IEventBus modBus) {
        ENTRIES.register(modBus);
    }
}
