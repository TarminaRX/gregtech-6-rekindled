package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A resource or data pack that exists only in memory.
 *
 * <p>GregTech has tens of thousands of near-identical models, names and tags. Creating them from the material catalog at
 * startup keeps those files out of the repository.
 */
final class GeneratedPack implements PackResources {
    private final PackLocationInfo location;
    private final PackType type;
    private final Map<ResourceLocation, String> files;

    /** @param files contents by location, such as {@code gregtech:models/item/plate/iron.json} */
    GeneratedPack(PackLocationInfo location, PackType type, Map<ResourceLocation, String> files) {
        this.location = location;
        this.type = type;
        this.files = files;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType requestedType, ResourceLocation file) {
        String content = requestedType == type ? files.get(file) : null;
        return content == null ? null : open(content);
    }

    @Override
    public void listResources(PackType requestedType, String namespace, String folder, ResourceOutput output) {
        if (requestedType != type) return;
        String prefix = folder + "/";
        files.forEach((file, content) -> {
            if (file.getNamespace().equals(namespace) && file.getPath().startsWith(prefix)) {
                output.accept(file, open(content));
            }
        });
    }

    @Override
    public Set<String> getNamespaces(PackType requestedType) {
        if (requestedType != type) return Set.of();
        return files.keySet().stream().map(ResourceLocation::getNamespace).collect(Collectors.toUnmodifiableSet());
    }

    /** There is no {@code pack.mcmeta}; {@link GeneratedPacks} supplies that information directly. */
    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... path) {
        return null;
    }

    @Override
    public <T> @Nullable T getMetadataSection(MetadataSectionSerializer<T> serializer) {
        return null;
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public void close() {}

    /** Collects a JSON file for a pack. */
    static void addJson(Map<ResourceLocation, String> files, ResourceLocation file, JsonObject content) {
        files.put(file.withSuffix(".json"), content.toString());
    }

    /** The model of an item that is just a picture. */
    static JsonObject flatItemModel(ResourceLocation texture) {
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", texture.toString());
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        model.add("textures", textures);
        return model;
    }

    /** Adds entries to a tag that may already be there. */
    static void addToTag(Map<ResourceLocation, String> files, ResourceLocation file, JsonArray entries) {
        String existing = files.get(file.withSuffix(".json"));
        JsonArray values = existing == null ? new JsonArray()
                : JsonParser.parseString(existing).getAsJsonObject().getAsJsonArray("values");
        values.addAll(entries);
        JsonObject content = new JsonObject();
        content.add("values", values);
        addJson(files, file, content);
    }

    /** Adds names to the English language file, of which the pack can only have one. */
    static void addEnglishNames(Map<ResourceLocation, String> files, JsonObject names) {
        files.merge(GregTech.id("lang/en_us.json"), names.toString(), (existing, added) -> {
            JsonObject all = JsonParser.parseString(existing).getAsJsonObject();
            all.asMap().putAll(names.asMap());
            return all.toString();
        });
    }

    private static IoSupplier<InputStream> open(String content) {
        return () -> new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }
}
