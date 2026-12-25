package gregtech.tool.fight;

import com.mojang.serialization.MapCodec;
import gregtech.machine.reactor.Radiation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.phys.Vec3;

/** What the enchantment Radioactivity does to whoever is hit: as much as carrying one radioactive item of its level. */
public record Irradiating() implements EnchantmentEntityEffect {
    public static final MapCodec<Irradiating> CODEC = MapCodec.unit(Irradiating::new);

    @Override
    public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 origin) {
        Radiation.apply(entity, enchantmentLevel, 1);
    }

    @Override
    public MapCodec<Irradiating> codec() {
        return CODEC;
    }
}
