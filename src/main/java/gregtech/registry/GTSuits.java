package gregtech.registry;

import gregtech.GregTech;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.suit.SuitItem;
import gregtech.suit.SuitKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Registers the suits against insects, cold, heat, chemicals and all of that together. The one against radiation is in {@link GTReactors}. */
public final class GTSuits {
    public static final List<ArmorItem.Type> PIECES = List.of(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS);

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, GregTech.MOD_ID);
    private static final Map<SuitKind, Map<ArmorItem.Type, DeferredItem<SuitItem>>> SUITS = registerAll();

    private GTSuits() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        MATERIALS.register(modBus);
        modBus.addListener(GTSuits::addToCreativeTab);
    }

    public static Map<ArmorItem.Type, DeferredItem<SuitItem>> suit(SuitKind kind) {
        return SUITS.get(kind);
    }

    private static Map<SuitKind, Map<ArmorItem.Type, DeferredItem<SuitItem>>> registerAll() {
        Map<SuitKind, Map<ArmorItem.Type, DeferredItem<SuitItem>>> suits = new EnumMap<>(SuitKind.class);
        for (SuitKind kind : SuitKind.values()) {
            DeferredHolder<ArmorMaterial, ArmorMaterial> material = MATERIALS.register(kind.path(), () -> new ArmorMaterial(
                    Map.of(ArmorItem.Type.HELMET, 1, ArmorItem.Type.CHESTPLATE, 1, ArmorItem.Type.LEGGINGS, 1, ArmorItem.Type.BOOTS, 1), 0,
                    SoundEvents.ARMOR_EQUIP_GENERIC, () -> Ingredient.EMPTY, List.of(new ArmorMaterial.Layer(GregTech.id(kind.path()))), 0, 0));
            Map<ArmorItem.Type, DeferredItem<SuitItem>> pieces = new EnumMap<>(ArmorItem.Type.class);
            for (ArmorItem.Type piece : PIECES) {
                pieces.put(piece, ITEMS.register(kind.path() + "/" + piece.getName(), () -> new SuitItem(kind, material, piece)));
            }
            suits.put(kind, Collections.unmodifiableMap(pieces));
        }
        return Collections.unmodifiableMap(suits);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) SUITS.values().forEach(suit -> suit.values().forEach(event::accept));
    }

    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        SUITS.forEach((kind, suit) -> suit.forEach((piece, item) -> items.put(kind.originalId(piece), Map.of(0, item.get()))));
        return items;
    }

    // What is in them

    /**
     * What the pieces melt into when they are new.
     *
     * @param known the contents of other items that are part of a piece
     */
    public static Map<Item, List<MaterialAmount>> contents(Function<Item, List<MaterialAmount>> known) {
        Map<Item, List<MaterialAmount>> contents = new HashMap<>();
        for (ArmorItem.Type piece : PIECES) {
            List<MaterialAmount> glass = piece == ArmorItem.Type.HELMET ? known.apply(Items.GLASS_PANE) : List.of();
            List<MaterialAmount> all = new ArrayList<>();
            SUITS.forEach((kind, suit) -> {
                if (kind == SuitKind.UNIVERSAL) return;
                List<MaterialAmount> parts = new ArrayList<>(List.of(partsOf(kind, piece)));
                parts.addAll(glass);
                contents.put(suit.get(piece).get(), List.copyOf(parts));
                all.addAll(parts);
            });
            all.addAll(known.apply(GTReactors.radiationSuit().get(piece).get()));
            all.addAll(known.apply(chainmail(piece)));
            contents.put(SUITS.get(SuitKind.UNIVERSAL).get(piece).get(), sum(all));
        }
        return contents;
    }

    /** The chainmail that holds the universal suit together. */
    public static Item chainmail(ArmorItem.Type piece) {
        return switch (piece) {
            case HELMET -> Items.CHAINMAIL_HELMET;
            case CHESTPLATE -> Items.CHAINMAIL_CHESTPLATE;
            case LEGGINGS -> Items.CHAINMAIL_LEGGINGS;
            default -> Items.CHAINMAIL_BOOTS;
        };
    }

    /** What a suit is made of, as form and material. */
    public static List<String> partOf(SuitKind kind) {
        return switch (kind) {
            case INSECT -> List.of("foil", "AnyRubber");
            case FROST -> List.of("plate", "Asbestos");
            case HEAT -> List.of("foil", "Aluminium");
            case GAS -> List.of("plate", "AnyRubber");
            case UNIVERSAL -> throw new IllegalArgumentException("Made of the other suits");
        };
    }

    private static MaterialAmount partsOf(SuitKind kind, ArmorItem.Type piece) {
        int count = switch (piece) {
            case HELMET -> 5;
            case CHESTPLATE -> 8;
            case LEGGINGS -> 7;
            default -> 4;
        };
        List<String> part = partOf(kind);
        return new MaterialAmount(part.getLast(), count * MaterialCatalog.get().form(part.getFirst()).amount());
    }

    private static List<MaterialAmount> sum(List<MaterialAmount> parts) {
        Map<String, Long> sums = new LinkedHashMap<>();
        parts.forEach(part -> sums.merge(part.material(), part.amount(), Long::sum));
        return sums.entrySet().stream().map(entry -> new MaterialAmount(entry.getKey(), entry.getValue())).toList();
    }
}
