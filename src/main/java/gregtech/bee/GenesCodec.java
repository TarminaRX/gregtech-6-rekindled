package gregtech.bee;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** How genes are saved on a bee and sent to clients. The names end up in saved worlds. */
public final class GenesCodec {
    public static final Codec<Genes> SAVED = RecordCodecBuilder.create(genes -> genes.group(
            Codec.FLOAT.fieldOf("humidity_min").forGetter(Genes::humidityMin),
            Codec.FLOAT.fieldOf("humidity_max").forGetter(Genes::humidityMax),
            Codec.LONG.fieldOf("temperature_min").forGetter(Genes::temperatureMin),
            Codec.LONG.fieldOf("temperature_max").forGetter(Genes::temperatureMax),
            Codec.INT.fieldOf("offspring").forGetter(Genes::offspring),
            Codec.INT.fieldOf("aggressiveness").forGetter(Genes::aggressiveness),
            Codec.INT.fieldOf("work_force").forGetter(Genes::workForce),
            Codec.INT.fieldOf("life_span").forGetter(Genes::lifeSpan),
            Codec.BOOL.fieldOf("rainproof").forGetter(Genes::rainproof),
            Codec.BOOL.fieldOf("stormproof").forGetter(Genes::stormproof),
            Codec.BOOL.fieldOf("day_active").forGetter(Genes::dayActive),
            Codec.BOOL.fieldOf("night_active").forGetter(Genes::nightActive),
            Codec.BOOL.fieldOf("outside_active").forGetter(Genes::outsideActive),
            Codec.BOOL.fieldOf("inside_active").forGetter(Genes::insideActive)).apply(genes, Genes::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Genes> SENT = StreamCodec.of((buffer, genes) -> {
        buffer.writeFloat(genes.humidityMin()).writeFloat(genes.humidityMax());
        buffer.writeVarLong(genes.temperatureMin()).writeVarLong(genes.temperatureMax());
        buffer.writeVarInt(genes.offspring()).writeVarInt(genes.aggressiveness()).writeVarInt(genes.workForce()).writeVarInt(genes.lifeSpan());
        for (boolean value : new boolean[] {genes.rainproof(), genes.stormproof(), genes.dayActive(), genes.nightActive(), genes.outsideActive(), genes.insideActive()}) {
            buffer.writeBoolean(value);
        }
    }, buffer -> new Genes(buffer.readFloat(), buffer.readFloat(), buffer.readVarLong(), buffer.readVarLong(), buffer.readVarInt(), buffer.readVarInt(),
            buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(),
            buffer.readBoolean(), buffer.readBoolean()));

    private GenesCodec() {}
}
