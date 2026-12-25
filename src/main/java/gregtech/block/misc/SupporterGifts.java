package gregtech.block.misc;

import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashSet;
import java.util.Set;

/** Gives every supporter a certificate once in each world, when they first click on something. */
@EventBusSubscriber(modid = "gregtech")
public final class SupporterGifts extends SavedData {
    private static final String FILE = "gregtech_certificates";
    private static final String NAMES = "names";

    private final Set<String> received = new HashSet<>();

    static SupporterGifts of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(SupporterGifts::new, SupporterGifts::load), FILE);
    }

    private static SupporterGifts load(CompoundTag tag, HolderLookup.Provider registries) {
        SupporterGifts gifts = new SupporterGifts();
        tag.getList(NAMES, Tag.TAG_STRING).forEach(name -> gifts.received.add(name.getAsString()));
        return gifts;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag names = new ListTag();
        received.stream().sorted().forEach(name -> names.add(StringTag.valueOf(name)));
        tag.put(NAMES, names);
        return tag;
    }

    /** @return whether that name is new */
    boolean remember(String name) {
        if (!received.add(Supporters.key(name))) return false;
        setDirty();
        return true;
    }

    @SubscribeEvent
    static void onClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player) thank(player);
    }

    static void thank(ServerPlayer player) {
        String name = player.getGameProfile().getName();
        if (Supporters.rankOf(name) == Supporters.Rank.NONE && Supporters.rankOf(player.getUUID().toString()) == Supporters.Rank.NONE) return;
        SupporterGifts gifts = of(player.server);
        if (gifts.received.contains(Supporters.key(name))) return;
        ItemStack certificate = GTMiscBlocks.CERTIFICATE.toStack();
        certificate.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        if (!player.getInventory().add(certificate)) return;
        gifts.remember(name);
        player.displayClientMessage(Component.translatable("message.gregtech.certificate.thanks", name), false);
    }
}
