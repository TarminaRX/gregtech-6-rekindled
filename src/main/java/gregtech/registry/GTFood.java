package gregtech.registry;

import gregtech.GregTech;
import gregtech.food.Body;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Registers food, and what remembers how much of it players had. */
public final class GTFood {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, GregTech.MOD_ID);

    /** Whoever dies starts again with a clean one. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Body>> BODY = ATTACHMENTS.register("body",
            () -> AttachmentType.builder(() -> Body.CLEAN).serialize(Body.CODEC, body -> !body.equals(Body.CLEAN)).build());

    private GTFood() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
