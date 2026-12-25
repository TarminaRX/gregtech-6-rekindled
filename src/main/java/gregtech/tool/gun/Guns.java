package gregtech.tool.gun;

import gregtech.GregTech;
import gregtech.tool.MaterialToolItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The pistol, carbine and rifle. */
public final class Guns {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final Map<GunType, DeferredItem<GunItem>> ALL = new EnumMap<>(GunType.class);

    static {
        for (GunType type : GunType.values()) ALL.put(type, ITEMS.register(type.path(), () -> new GunItem(type)));
    }

    public static final DeferredItem<GunItem> PISTOL = ALL.get(GunType.PISTOL);
    public static final DeferredItem<GunItem> CARBINE = ALL.get(GunType.CARBINE);
    public static final DeferredItem<GunItem> RIFLE = ALL.get(GunType.RIFLE);

    /** The bullets in a gun. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ChargedProjectiles>> AMMO = COMPONENTS.register("ammo",
            () -> DataComponentType.<ChargedProjectiles>builder().persistent(ChargedProjectiles.CODEC).networkSynchronized(ChargedProjectiles.STREAM_CODEC)
                    .cacheEncoding().build());

    private Guns() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Guns::addToCreativeTab);
    }

    /** In the original's order. */
    public static List<DeferredItem<GunItem>> all() {
        return Arrays.stream(GunType.values()).map(ALL::get).toList();
    }

    /** The same, as tools of any kind. */
    public static List<DeferredItem<? extends MaterialToolItem>> tools() {
        return Arrays.stream(GunType.values()).<DeferredItem<? extends MaterialToolItem>>map(ALL::get).toList();
    }

    public static DeferredItem<GunItem> of(GunType type) {
        return ALL.get(type);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(GregTech.id("tools"))) return;
        all().forEach(gun -> event.accept(gun, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
    }
}
