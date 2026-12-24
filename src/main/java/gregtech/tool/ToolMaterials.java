package gregtech.tool;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a tool is made of.
 *
 * <p>Saved with the names from the {@link MaterialCatalog}, so those must not change.
 */
public record ToolMaterials(Material head, Material handle) {
    private static final Codec<Material> MATERIAL_CODEC = Codec.STRING.comapFlatMap(ToolMaterials::parse, Material::name);
    private static final StreamCodec<ByteBuf, Material> MATERIAL_STREAM_CODEC =
            ByteBufCodecs.STRING_UTF8.map(name -> MaterialCatalog.get().material(name), Material::name);

    public static final Codec<ToolMaterials> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MATERIAL_CODEC.fieldOf("head").forGetter(ToolMaterials::head),
            MATERIAL_CODEC.fieldOf("handle").forGetter(ToolMaterials::handle)
    ).apply(instance, ToolMaterials::new));

    public static final StreamCodec<ByteBuf, ToolMaterials> STREAM_CODEC = StreamCodec.composite(
            MATERIAL_STREAM_CODEC, ToolMaterials::head,
            MATERIAL_STREAM_CODEC, ToolMaterials::handle,
            ToolMaterials::new);

    public static ToolMaterials of(String head, String handle) {
        MaterialCatalog catalog = MaterialCatalog.get();
        return new ToolMaterials(catalog.material(head), catalog.material(handle));
    }

    /** Lets the game drop an unknown material with a log message instead of failing to load the chunk. */
    private static DataResult<Material> parse(String name) {
        try {
            return DataResult.success(MaterialCatalog.get().material(name));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }
}
