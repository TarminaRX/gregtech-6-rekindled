package gregtech.machine.extender;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/**
 * What a filter for forms is set to.
 *
 * @param formName such as {@code plate}, or empty if nobody has set it
 * @param inverted whether it lets everything else through instead
 */
public record FormFilterSettings(String formName, boolean inverted) {
    public static final FormFilterSettings EMPTY = new FormFilterSettings("", false);

    public static final Codec<FormFilterSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("form", "").forGetter(FormFilterSettings::formName),
            Codec.BOOL.optionalFieldOf("inverted", false).forGetter(FormFilterSettings::inverted)
    ).apply(instance, FormFilterSettings::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FormFilterSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, FormFilterSettings::formName,
            ByteBufCodecs.BOOL, FormFilterSettings::inverted,
            FormFilterSettings::new);

    @Nullable MaterialForm form() {
        return MaterialCatalog.get().forms().stream().filter(form -> form.name().equals(formName)).findFirst().orElse(null);
    }
}
