package gregtech.registry;

import gregtech.GregTech;
import gregtech.food.Body;
import gregtech.food.FoodBarItem;
import gregtech.food.FoodItem;
import gregtech.food.FoodType;
import gregtech.food.sandwich.Sandwich;
import gregtech.food.sandwich.SandwichBlock;
import gregtech.food.sandwich.SandwichBlockEntity;
import gregtech.food.sandwich.SandwichItem;
import gregtech.item.DescribedItem;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialForm;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Registers food and cans, and what remembers how much of it players had. */
public final class GTFood {
    private static final int FOOD_ICON = 5012;
    private static final int CAN_ICON = 74;
    private static final int RED_APPLE_CORE = 232;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, GregTech.MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);

    /** Whoever dies starts again with a clean one. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Body>> BODY = ATTACHMENTS.register("body",
            () -> AttachmentType.builder(() -> Body.CLEAN).serialize(Body.CODEC, body -> !body.equals(Body.CLEAN)).build());

    /** Its number in the original's {@link OldItems#MACHINES}. */
    static final int SANDWICH_ID = 32_105;
    public static final DeferredBlock<SandwichBlock> SANDWICH_BLOCK = BLOCKS.register("sandwich", SandwichBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SandwichBlockEntity>> SANDWICH_ENTITY = BLOCK_ENTITIES.register("sandwich",
            () -> BlockEntityType.Builder.of(SandwichBlockEntity::new, SANDWICH_BLOCK.get()).build(null));
    /** Everything that is on one. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Sandwich>> SANDWICH = COMPONENTS.registerComponentType("sandwich",
            builder -> builder.persistent(Sandwich.CODEC).networkSynchronized(Sandwich.STREAM_CODEC).cacheEncoding());

    /** Its number in the original's {@link OldItems#SMALL_THINGS}. */
    static final int EMPTY_CAN_ID = 998;
    public static final DeferredItem<DescribedItem> EMPTY_CAN = ITEMS.register("can/empty", DescribedItem::new);

    private static final Map<FoodType, DeferredItem<Item>> BY_TYPE = registerAll();

    static {
        ITEMS.register("sandwich", () -> new SandwichItem(SANDWICH_BLOCK.get()));
    }

    private GTFood() {}

    public static void register(IEventBus modBus) {
        addTab("food", FoodType.FOOD, FOOD_ICON);
        addTab("cans", FoodType.CANS, CAN_ICON);
        ATTACHMENTS.register(modBus);
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }

    /** All of them, in the original's order. */
    public static Map<FoodType, DeferredItem<Item>> items() {
        return BY_TYPE;
    }

    /** @param meta damage value in the original's {@link FoodType#FOOD} */
    public static DeferredItem<Item> food(int meta) {
        return get(FoodType.FOOD, meta);
    }

    /** Something edible as an ingot, or empty if it is not. */
    public static Optional<Item> findBar(MaterialForm form, Material material) {
        if (!form.name().equals("ingot")) return Optional.empty();
        return BY_TYPE.entrySet().stream().filter(entry -> entry.getKey().barOf().filter(material.name()::equals).isPresent())
                .findFirst().map(entry -> entry.getValue().get());
    }

    /** What food is made of that is more than one material, such as ribs. */
    public static Map<Item, List<MaterialAmount>> contents() {
        Map<Item, List<MaterialAmount>> contents = new HashMap<>();
        BY_TYPE.forEach((type, item) -> {
            if (type.contents() != null) contents.put(item.get(), type.contents());
        });
        return contents;
    }

    /** What is left of an apple of vanilla. */
    public static ItemStack appleCore() {
        return food(RED_APPLE_CORE).toStack();
    }

    /** By name and damage value in the original. */
    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        BY_TYPE.forEach((type, item) -> items.computeIfAbsent(type.oldName(), name -> new HashMap<>()).put(type.meta(), item.get()));
        return items;
    }

    private static DeferredItem<Item> get(String oldName, int meta) {
        return BY_TYPE.entrySet().stream().filter(entry -> entry.getKey().oldName().equals(oldName) && entry.getKey().meta() == meta)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("No food " + oldName + ":" + meta)).getValue();
    }

    private static Map<FoodType, DeferredItem<Item>> registerAll() {
        Map<FoodType, DeferredItem<Item>> items = new LinkedHashMap<>();
        for (FoodType type : FoodType.readAll()) {
            items.put(type, ITEMS.register(type.path(), () -> type.barOf().isPresent() ? new FoodBarItem(type) : new FoodItem(type)));
        }
        return Collections.unmodifiableMap(items);
    }

    private static void addTab(String name, String group, int icon) {
        TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech." + name))
                .icon(() -> get(group, icon).toStack())
                .displayItems((parameters, output) -> {
                    output.accept(group.equals(FoodType.CANS) ? EMPTY_CAN : SANDWICH_BLOCK);
                    BY_TYPE.forEach((type, item) -> {
                        if (type.oldName().equals(group) && !type.isHidden()) output.accept(item);
                    });
                }).build());
    }
}
