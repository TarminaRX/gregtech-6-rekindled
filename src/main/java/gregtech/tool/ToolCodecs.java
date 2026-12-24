package gregtech.tool;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Reads and writes which tool a recipe makes. */
final class ToolCodecs {
    static final Codec<MaterialToolItem> TOOL = BuiltInRegistries.ITEM.byNameCodec().comapFlatMap(
            item -> item instanceof MaterialToolItem tool
                    ? DataResult.success(tool)
                    : DataResult.error(() -> item + " is not a tool made of materials"),
            tool -> tool);

    static final StreamCodec<RegistryFriendlyByteBuf, MaterialToolItem> TOOL_STREAM =
            ByteBufCodecs.registry(Registries.ITEM).map(item -> (MaterialToolItem) item, tool -> tool);

    private ToolCodecs() {}
}
