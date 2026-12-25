package gregtech.registry;

import com.mojang.serialization.MapCodec;
import gregtech.GregTech;
import gregtech.cover.Cover;
import gregtech.cover.CoverLoot;
import gregtech.cover.Covers;
import gregtech.cover.Plates;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which items are covers, and what covers need to be saved.
 *
 * <p>An entry point of its own, like the one of the client. Nothing else has to know about covers.
 */
@Mod(GregTech.MOD_ID)
public final class GTCovers {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, GregTech.MOD_ID);

    /** Only {@link Covers} adds and removes it. To look at the covers of a block there is {@link Covers#of}. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Covers>> COVERS = ATTACHMENTS.register("covers", () ->
            AttachmentType.<Covers>builder(holder -> {
                throw new IllegalStateException("Covers have to be installed one by one");
            }).serialize(new Covers.Serializer()).sync(new Covers.SyncHandler()).build());

    /** The covers on the item of a block that was broken. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> COVERS_ON_ITEM =
            COMPONENTS.registerComponentType("covers", builder -> builder.persistent(CustomData.CODEC));

    /** What filters are set to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Item>> FILTERED_ITEM =
            COMPONENTS.registerComponentType("filtered_item", builder ->
                    builder.persistent(BuiltInRegistries.ITEM.byNameCodec()).networkSynchronized(ByteBufCodecs.registry(Registries.ITEM)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Fluid>> FILTERED_FLUID =
            COMPONENTS.registerComponentType("filtered_fluid", builder ->
                    builder.persistent(BuiltInRegistries.FLUID.byNameCodec()).networkSynchronized(ByteBufCodecs.registry(Registries.FLUID)));

    /** Filled one by one, because there are thousands of plates. */
    private static final Map<Item, Optional<Cover>> BY_ITEM = new ConcurrentHashMap<>();

    public GTCovers(IEventBus modBus) {
        LOOT_MODIFIERS.register("covers", () -> CoverLoot.CODEC);
        ATTACHMENTS.register(modBus);
        COMPONENTS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
    }

    /** What an item does as a cover, or null if it is none. */
    public static @Nullable Cover find(ItemStack stack) {
        if (stack.isEmpty()) return null;
        return BY_ITEM.computeIfAbsent(stack.getItem(), item -> {
            Cover special = Special.COVERS.get(item);
            return Optional.ofNullable(special == null ? Plates.find(new ItemStack(item)) : special);
        }).orElse(null);
    }

    /** Everything but plates. The items only exist after registration, so this has to wait until somebody asks. */
    private static final class Special {
        private static final Map<Item, Cover> COVERS = create();

        private static Map<Item, Cover> create() {
            Map<Item, Cover> covers = new HashMap<>();
            CoverItems.addTo(covers);
            GTLogistics.addCoversTo(covers);
            return covers;
        }
    }
}
