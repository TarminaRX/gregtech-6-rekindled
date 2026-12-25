package gregtech;

import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;

/** An overworld with real terrain. The one of the test server is flat, so that it loads quickly. */
public final class TerrainLevel {
    private TerrainLevel() {}

    /** Creates a new one. Only call this on the server thread, and close it when done. */
    public static ServerLevel create(MinecraftServer server, String name) {
        TestLevels.overworld(server);
        HolderLookup.Provider registries = server.registryAccess();
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(
                MultiNoiseBiomeSource.createFromPreset(registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                        .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
                registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD));
        LevelStem stem = new LevelStem(
                registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(BuiltinDimensionTypes.OVERWORLD), generator);
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, GregTech.id(name));
        DerivedLevelData data = new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData());
        return new ServerLevel(server, Util.backgroundExecutor(), storageOf(server), data, key, stem,
                LoggerChunkProgressListener.create(0), false, 0, List.of(), false, null);
    }

    public static void close(ServerLevel level) {
        // New villages tell the server about their beds and bells later. In a closed level that would wait forever.
        while (level.getServer().pollTask()) Thread.onSpinWait();
        try {
            level.close();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot close the level", e);
        }
    }

    private static LevelStorageSource.LevelStorageAccess storageOf(MinecraftServer server) {
        try {
            Field storage = MinecraftServer.class.getDeclaredField("storageSource");
            storage.setAccessible(true);
            return (LevelStorageSource.LevelStorageAccess) storage.get(server);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot find where the server saves", e);
        }
    }
}
