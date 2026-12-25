package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.plant.Berry;
import gregtech.block.plant.BerryBushBlock;
import gregtech.block.plant.BerryBushBlockEntity;
import gregtech.block.plant.BerryBushItem;
import gregtech.block.plant.PlantPotBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;

/** Registers the bush that bears any kind of berry, and the pot that any plant grows on. */
public final class GTBushes {
    private static final int BUSH_NUMBER = 32_759;
    private static final int PLANT_POT_NUMBER = 32_065;

    /** The original's {@code plantableGreens}: soil that bushes also appear on by themselves. */
    public static final TagKey<Block> PLANTABLE_GREENS = TagKey.create(Registries.BLOCK, GregTech.id("plantable_greens"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);

    /** What a bush in an inventory bears. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Item>> BERRY = COMPONENTS.registerComponentType("berry",
            builder -> builder.persistent(BuiltInRegistries.ITEM.byNameCodec()).networkSynchronized(ByteBufCodecs.registry(Registries.ITEM)));

    public static final DeferredBlock<BerryBushBlock> BUSH =
            BLOCKS.register("bush", () -> new BerryBushBlock(definition(BUSH_NUMBER).parameters().getFloat("gt.hardness")));
    public static final DeferredItem<BerryBushItem> BUSH_ITEM = ITEMS.register("bush", () -> new BerryBushItem(BUSH.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BerryBushBlockEntity>> BUSH_ENTITY = BLOCK_ENTITIES.register("bush",
            () -> BlockEntityType.Builder.of(BerryBushBlockEntity::new, BUSH.get()).build(null));

    public static final DeferredBlock<PlantPotBlock> PLANT_POT = BLOCKS.register("plant_pot", () -> new PlantPotBlock(definition(PLANT_POT_NUMBER)));
    public static final DeferredItem<BlockItem> PLANT_POT_ITEM = ITEMS.register("plant_pot",
            () -> new BlockItem(PLANT_POT.get(), new Item.Properties().stacksTo(definition(PLANT_POT_NUMBER).stackSize())));

    private GTBushes() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(GTBushes::addToCreativeTab);
    }

    /** By their number in the original. */
    static Map<Integer, Item> byMachineId() {
        return Map.of(BUSH_NUMBER, BUSH.asItem(), PLANT_POT_NUMBER, PLANT_POT.asItem());
    }

    public static ItemStack bushWith(Item berry) {
        ItemStack bush = new ItemStack(BUSH.get());
        bush.set(BERRY, berry);
        return bush;
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(BUSH);
            Berry.wild().forEach(berry -> event.accept(bushWith(berry.item())));
        }
        if (event.getTabKey().location().equals(GregTech.id("misc_tool_blocks"))) event.accept(PLANT_POT);
    }

    private static MachineDefinition definition(int number) {
        return MachineDefinitions.matching(definition -> definition.id() == number).getFirst();
    }
}
