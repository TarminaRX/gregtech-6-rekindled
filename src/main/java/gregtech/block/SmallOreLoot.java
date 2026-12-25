package gregtech.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTLoot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Makes {@link SmallOreDrops} usable in loot tables, so that data packs can still replace them. */
public final class SmallOreLoot extends LootPoolSingletonContainer {
    private static final Codec<Material> MATERIAL =
            Codec.STRING.xmap(name -> MaterialCatalog.get().material(name), Material::name);

    public static final MapCodec<SmallOreLoot> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    MATERIAL.fieldOf("material").forGetter(loot -> loot.material),
                    MATERIAL.optionalFieldOf("ground").forGetter(loot -> Optional.ofNullable(loot.ground)))
            .and(singletonFields(instance))
            .apply(instance, SmallOreLoot::new));

    private final Material material;
    private final @Nullable Material ground;

    private SmallOreLoot(Material material, Optional<Material> ground, int weight, int quality,
                         List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
        this.material = material;
        this.ground = ground.orElse(null);
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> output, LootContext context) {
        BlockPos pos = BlockPos.containing(context.getParam(LootContextParams.ORIGIN));
        List<ItemStack> drops = SmallOreDrops.create(material, ground, pos.getX(), pos.getY(), pos.getZ(),
                toolEnchantment(context, Enchantments.FORTUNE), toolEnchantment(context, Enchantments.SILK_TOUCH) > 0);
        for (ItemStack drop : drops) {
            if (survivesExplosion(context)) output.accept(drop);
        }
    }

    /** Explosions destroy each drop on its own, so this cannot be a condition for all of them together. */
    private static boolean survivesExplosion(LootContext context) {
        Float radius = context.getParamOrNull(LootContextParams.EXPLOSION_RADIUS);
        return radius == null || context.getRandom().nextFloat() <= 1 / radius;
    }

    private static int toolEnchantment(LootContext context, ResourceKey<Enchantment> key) {
        ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
        if (tool == null) return 0;
        Holder<Enchantment> enchantment =
                context.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        return tool.getEnchantmentLevel(enchantment);
    }

    @Override
    public LootPoolEntryType getType() {
        return GTLoot.SMALL_ORE.get();
    }
}
