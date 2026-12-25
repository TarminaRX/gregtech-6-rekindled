package gregtech.registry;

import gregtech.GregTech;
import gregtech.tool.BranchCutterItem;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.electric.ElectricToolItem;
import gregtech.tool.electric.ElectricToolRecipe;
import gregtech.tool.electric.ElectricToolTypes;
import gregtech.tool.electric.ToolPower;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Tools with a battery, and the branch cutter, whose work the trimmer does with power. */
public final class GTElectricTools {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENT_TYPES =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, GregTech.MOD_ID);

    public static final DeferredItem<BranchCutterItem> BRANCH_CUTTER = ITEMS.register("branch_cutter", BranchCutterItem::new);
    private static final Map<String, DeferredItem<ElectricToolItem>> ELECTRIC = registerElectric();

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ToolPower>> POWER = COMPONENT_TYPES.registerComponentType(
            "tool_power", builder -> builder.persistent(ToolPower.CODEC).networkSynchronized(ToolPower.STREAM_CODEC));
    /** What a tool was made of. Nothing uses it yet; the original keeps it for a machine that it never got. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> COMPONENTS =
            COMPONENT_TYPES.registerComponentType("tool_components", builder ->
                    builder.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, ElectricToolRecipe.Serializer> RECIPE_SERIALIZER =
            SERIALIZERS.register("electric_tool", ElectricToolRecipe.Serializer::new);

    private GTElectricTools() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENT_TYPES.register(modBus);
        SERIALIZERS.register(modBus);
        NeoForge.EVENT_BUS.addListener(GTElectricTools::playCraftingSound);
    }

    /** All tools of this class. {@link GTTools#all()} has those that are made of a head and a handle or in one piece. */
    public static List<DeferredItem<? extends MaterialToolItem>> all() {
        return Stream.concat(Stream.of(BRANCH_CUTTER), ELECTRIC.values().stream()).<DeferredItem<? extends MaterialToolItem>>map(tool -> tool).toList();
    }

    public static Stream<DeferredItem<ElectricToolItem>> electric() {
        return ELECTRIC.values().stream();
    }

    /** @param path such as {@code mining_drill_lv} */
    public static ElectricToolItem get(String path) {
        return ELECTRIC.get(path).get();
    }

    private static Map<String, DeferredItem<ElectricToolItem>> registerElectric() {
        Map<String, DeferredItem<ElectricToolItem>> tools = new LinkedHashMap<>();
        ElectricToolTypes.all().forEach(type -> tools.put(type.path(), ITEMS.register(type.path(), () -> new ElectricToolItem(type))));
        return tools;
    }

    private static void playCraftingSound(PlayerEvent.ItemCraftedEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        for (int slot = 0; slot < event.getInventory().getContainerSize(); slot++) {
            if (!(event.getInventory().getItem(slot).getItem() instanceof ElectricToolItem tool)) continue;
            var sound = tool.properties().sounds().crafting().get();
            if (sound != SoundEvents.EMPTY) player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1, 1);
        }
    }
}
