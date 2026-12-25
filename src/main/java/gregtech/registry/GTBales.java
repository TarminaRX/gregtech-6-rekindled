package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.plant.BaleBlock;
import gregtech.block.plant.BaleWeather;
import gregtech.block.plant.DampBaleBlock;
import gregtech.block.plant.GrassFeeding;
import gregtech.item.FuelBlockItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Grass in every state, the crops of the original, bales of both, and what is left of squeezed plants.
 * {@code import_plant_textures.py} reads the numbers and names of the loose things below.
 */
public final class GTBales {
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final String GRASS_BALES = "gregtech:gt.block.bale.grass";
    private static final String CROP_BALES = "gregtech:gt.block.bale.crop";
    /** Bales had a damage value for each direction, four apart. */
    private static final int KINDS = 4;
    private static final int VARIANTS = 16;
    private static final int PIECES = 9;
    private static final int TICKS_PER_SMELT = 200;
    /** Grass, dry grass and the four crops. */
    private static final Set<Integer> FEED = Set.of(12000, 12001, 12004, 12005, 12006, 12007);

    /** @param tooltip what the original says about it, or empty */
    public record Loose(int number, String name, String englishName, String tooltip, DeferredItem<Item> item) implements ItemLike {
        @Override
        public Item asItem() {
            return item.get();
        }
    }

    /**
     * @param kind    damage value in the original
     * @param content what nine pieces of it make up the bale
     */
    public record Bale(String oldName, int kind, String name, String englishName, String dictionaryName, Loose content,
                       DeferredBlock<? extends BaleBlock> block) implements ItemLike {
        @Override
        public Item asItem() {
            return block.asItem();
        }
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);

    public static final Loose GRASS = loose(12000, "grass", "Grass", "Make 9 of this into a Bale in order to dry it", 4);
    public static final Loose DRY_GRASS = loose(12001, "dry_grass", "Dry Grass", "Useful for making a simple Fire Starter", 2);
    public static final Loose MOLDY_GRASS = loose(12002, "moldy_grass", "Moldy Grass", "", 4);
    public static final Loose ROTTEN_GRASS = loose(12003, "rotten_grass", "Rotten Grass", "", 4);
    public static final Loose RYE = loose(12004, "crop/rye", "Rye", "", 4);
    public static final Loose OATS = loose(12005, "crop/oats", "Oats", "", 4);
    public static final Loose BARLEY = loose(12006, "crop/barley", "Barley", "", 4);
    public static final Loose RICE = loose(12007, "crop/rice", "Rice", "", 4);
    /** Those of nuts are in {@link GTWoods#NUT_REMAINS}. */
    public static final Loose PLANT_REMAINS = loose(12100, "plant_remains", "Plant Remains", "", 4);
    public static final Loose FRUIT_REMAINS = loose(12101, "fruit_remains", "Fruit Remains", "", 4);
    public static final Loose VEGETABLE_REMAINS = loose(12102, "vegetable_remains", "Vegetable Remains", "", 4);

    public static final List<Loose> CROPS = List.of(RYE, OATS, BARLEY, RICE);
    public static final List<Loose> REMAINS = List.of(PLANT_REMAINS, FRUIT_REMAINS, VEGETABLE_REMAINS);
    public static final List<Loose> LOOSE = List.of(GRASS, DRY_GRASS, MOLDY_GRASS, ROTTEN_GRASS, RYE, OATS, BARLEY, RICE,
            PLANT_REMAINS, FRUIT_REMAINS, VEGETABLE_REMAINS);

    public static final Bale GRASS_BALE = damp(0, "grass", "Grass Bale", "Grass", GRASS, MapColor.GRASS, false);
    public static final Bale DRY_BALE = bale(GRASS_BALES, 1, "dry_grass", "Dry Grass Bale", "GrassDry", DRY_GRASS, 2, () -> new BaleBlock(MapColor.COLOR_YELLOW));
    public static final Bale MOLDY_BALE = damp(2, "moldy_grass", "Moldy Grass Bale", "GrassMoldy", MOLDY_GRASS, MapColor.COLOR_GREEN, true);
    public static final Bale ROTTEN_BALE = bale(GRASS_BALES, 3, "rotten_grass", "Rotten Grass Bale", "GrassRotten", ROTTEN_GRASS, 4, () -> new BaleBlock(MapColor.COLOR_BROWN));

    public static final List<Bale> BALES = List.of(GRASS_BALE, DRY_BALE, MOLDY_BALE, ROTTEN_BALE,
            crop(0, "rye", "Rye Bale", "Rye", RYE), crop(1, "oats", "Oats Bale", "Oats", OATS),
            crop(2, "barley", "Barley Bale", "Barley", BARLEY), crop(3, "rice", "Rice Bale", "Rice", RICE));

    private GTBales() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(GTBales::addToCreativeTab);
        NeoForge.EVENT_BUS.addListener(GTBales::onTooltip);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, event -> GrassFeeding.feed(event, GTBales::isFeed));
    }

    /** By name and damage value in the original. */
    static Map<String, Map<Integer, Item>> byOriginalId() {
        Map<String, Map<Integer, Item>> items = new HashMap<>();
        LOOSE.forEach(loose -> items.computeIfAbsent(FOOD, name -> new HashMap<>()).put(loose.number, loose.asItem()));
        for (Bale bale : BALES) {
            for (int direction = 0; direction < VARIANTS; direction += KINDS) {
                items.computeIfAbsent(bale.oldName, name -> new HashMap<>()).put(direction + bale.kind, bale.asItem());
            }
        }
        return items;
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) BALES.forEach(event::accept);
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) LOOSE.forEach(event::accept);
    }

    /** Mold and rot are no food, but everything else is. */
    private static boolean isFeed(ItemStack stack) {
        return stack.getItem() instanceof LooseItem item && item.isFeed;
    }

    /** Fresh grass says what the weather would do to it here and now. */
    private static void onTooltip(ItemTooltipEvent event) {
        if (!event.getItemStack().is(GRASS_BALE.asItem())) return;
        event.getToolTip().add(1, Component.translatable("tooltip.gregtech.bale").withStyle(ChatFormatting.AQUA));
        if (event.getEntity() == null) return;
        boolean wouldRot = BaleWeather.wouldRot(event.getEntity().level(), event.getEntity().blockPosition());
        event.getToolTip().add(2, wouldRot ? Component.translatable("tooltip.gregtech.bale.rot").withStyle(ChatFormatting.GOLD)
                : Component.translatable("tooltip.gregtech.bale.dry").withStyle(ChatFormatting.YELLOW));
    }

    private static final class LooseItem extends Item {
        private final int burnTime;
        private final boolean hasTooltip;
        private final boolean isFeed;

        private LooseItem(int burnTime, boolean hasTooltip, boolean isFeed) {
            super(new Properties());
            this.isFeed = isFeed;
            this.burnTime = burnTime;
            this.hasTooltip = hasTooltip;
        }

        @Override
        public int getBurnTime(ItemStack stack, RecipeType<?> recipeType) {
            return burnTime;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            if (hasTooltip) lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
            if (isFeed) lines.add(Component.translatable("tooltip.gregtech.feed.grass").withStyle(ChatFormatting.GRAY));
        }
    }

    /** @param perSmelt how many of it a furnace burns for one item */
    private static Loose loose(int number, String name, String englishName, String tooltip, int perSmelt) {
        return new Loose(number, name, englishName, tooltip,
                ITEMS.register(name, () -> new LooseItem(TICKS_PER_SMELT / perSmelt, !tooltip.isEmpty(), FEED.contains(number))));
    }

    private static Bale damp(int kind, String name, String englishName, String dictionaryName, Loose content, MapColor color, boolean isMoldy) {
        return bale(GRASS_BALES, kind, name, englishName, dictionaryName, content, 4, () -> new DampBaleBlock(color, isMoldy, change -> switch (change) {
            case DRY -> DRY_BALE.block.get();
            case MOLD -> MOLDY_BALE.block.get();
            case ROT -> ROTTEN_BALE.block.get();
        }));
    }

    private static Bale crop(int kind, String name, String englishName, String dictionaryName, Loose content) {
        return bale(CROP_BALES, kind, name, englishName, dictionaryName, content, 4, () -> new BaleBlock(MapColor.COLOR_YELLOW));
    }

    private static Bale bale(String oldName, int kind, String name, String englishName, String dictionaryName, Loose content, int perSmelt,
                             Supplier<? extends BaleBlock> block) {
        DeferredBlock<BaleBlock> registered = BLOCKS.register("bale/" + name, block);
        ITEMS.register("bale/" + name, () -> new FuelBlockItem(registered.get(), PIECES * TICKS_PER_SMELT / perSmelt));
        return new Bale(oldName, kind, name, englishName, dictionaryName, content, registered);
    }
}
