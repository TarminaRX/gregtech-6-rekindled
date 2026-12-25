package gregtech.registry;

import com.mojang.serialization.MapCodec;
import gregtech.GregTech;
import gregtech.paint.ChunkPaints;
import gregtech.paint.Paint;
import gregtech.paint.PaintCanItem;
import gregtech.paint.PaintLoot;
import gregtech.paint.Painting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Registers cans of paint, the can that removes it, and what paint on a block needs to be saved. An entry point of its own. */
@Mod(GregTech.MOD_ID)
public final class GTPaint {
    private static final int FIRST_CAN = 1000;
    private static final int REMOVER_ID = 1096;
    private static final int COLORS = 16;

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, GregTech.MOD_ID);

    /** Only {@link Painting} changes these two. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Paint>> PAINT = ATTACHMENTS.register("paint", () ->
            AttachmentType.<Paint>builder(() -> {
                throw new IllegalStateException("Paint has to be sprayed on");
            }).serialize(new Painting.Serializer()).sync(new Painting.SyncHandler()).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ChunkPaints>> CHUNK_PAINTS = ATTACHMENTS.register("chunk_paints", () ->
            AttachmentType.<ChunkPaints>builder(() -> {
                throw new IllegalStateException("Paint has to be sprayed on");
            }).serialize(ChunkPaints.CODEC).sync(new ChunkPaints.SyncHandler()).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Paint>> PAINT_ON_ITEM =
            COMPONENTS.registerComponentType("paint", builder -> builder.persistent(Paint.CODEC).networkSynchronized(Paint.STREAM_CODEC));

    public static final DeferredItem<PaintCanItem> REMOVER = ITEMS.register("spray_can/paint_remover", () -> new PaintCanItem(null));
    private static final Map<Integer, DeferredItem<PaintCanItem>> CANS = new LinkedHashMap<>();

    static {
        // Used cans had the odd numbers.
        for (int meta = 0; meta < COLORS; meta++) {
            DyeColor color = DyeColor.byId(COLORS - 1 - meta);
            CANS.put(FIRST_CAN + 2 * meta, ITEMS.register("spray_can/paint/" + color.getName(), () -> new PaintCanItem(color)));
        }
        CANS.put(REMOVER_ID, REMOVER);
        LOOT_MODIFIERS.register("paint", () -> PaintLoot.CODEC);
    }

    public GTPaint(IEventBus modBus) {
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        COMPONENTS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        modBus.addListener(GTPaint::addToCreativeTab);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("building_blocks"))) CANS.values().forEach(event::accept);
    }

    /** By their numbers in the original. */
    public static Map<Integer, DeferredItem<PaintCanItem>> cans() {
        return Collections.unmodifiableMap(CANS);
    }

    /** The can of a colour. */
    public static Item can(DyeColor color) {
        return CANS.get(FIRST_CAN + 2 * (COLORS - 1 - color.getId())).get();
    }
}
