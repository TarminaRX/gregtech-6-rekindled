package gregtech.paint;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.registry.GTPaint;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/** Keeps the paint on a block that is broken. If it drops something else instead of itself, the paint is gone. */
public final class PaintLoot extends LootModifier {
    public static final MapCodec<PaintLoot> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, PaintLoot::new));

    public PaintLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> drops, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || drops.isEmpty()) return drops;
        BlockEntity block = context.getParamOrNull(LootContextParams.BLOCK_ENTITY);
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        Paint paint = block != null ? Painting.of(block)
                : origin == null ? null : PaintEvents.paintOfDrop(context.getLevel(), BlockPos.containing(origin), state.getBlock());
        if (paint == null) return drops;
        Item own = state.getBlock().asItem();
        for (ItemStack drop : drops) if (drop.is(own)) drop.set(GTPaint.PAINT_ON_ITEM, paint);
        return drops;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
