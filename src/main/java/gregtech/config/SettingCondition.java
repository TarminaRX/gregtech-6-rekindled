package gregtech.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.GregTech;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A condition for data pack files: true if a startup setting has the given value. Files of this mod that replace vanilla's, such as a
 * recipe the original took away, use it to be there only as long as the setting wants it.
 *
 * <pre>{@code "neoforge:conditions": [{ "type": "gregtech:setting", "setting": "disabledrecipes.enderchest", "value": false }]}</pre>
 */
public record SettingCondition(String setting, boolean value) implements ICondition {
    public static final MapCodec<SettingCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("setting").forGetter(SettingCondition::setting),
            Codec.BOOL.fieldOf("value").forGetter(SettingCondition::value)).apply(instance, SettingCondition::new));

    @Override
    public boolean test(IContext context) {
        return GTConfig.Startup.flag(setting).get() == value;
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }

    @EventBusSubscriber(modid = GregTech.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void register(RegisterEvent event) {
            event.register(NeoForgeRegistries.Keys.CONDITION_CODECS, GregTech.id("setting"), () -> CODEC);
        }
    }
}
