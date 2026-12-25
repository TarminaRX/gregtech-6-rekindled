package gregtech.cover;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.machine.CustomNames;
import gregtech.registry.GTCovers;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Keeps covers when a block is broken, and the name it was given in an anvil. As in the original they stay on its item, and come back when it is placed.
 *
 * <p>If the block drops something else instead of itself, they drop as well.
 */
@EventBusSubscriber(modid = "gregtech")
public final class CoverLoot extends LootModifier {
    public static final MapCodec<CoverLoot> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, CoverLoot::new));

    public CoverLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> drops, LootContext context) {
        BlockEntity block = context.getParamOrNull(LootContextParams.BLOCK_ENTITY);
        CustomNames.keep(drops, block);
        Covers covers = Covers.of(block);
        if (covers == null || drops.isEmpty()) return drops;
        Item own = block.getBlockState().getBlock().asItem();
        for (ItemStack drop : drops) {
            if (!drop.is(own)) continue;
            drop.set(GTCovers.COVERS_ON_ITEM, CustomData.of(covers.write(context.getLevel().registryAccess())));
            return drops;
        }
        covers.stacks().forEach(drops::add);
        return drops;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    /** A block entity keeps whatever it does not know from its item. */
    @SubscribeEvent
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel().isClientSide() || !CoverHosts.isHost(event.getLevel().getBlockEntity(event.getPos()))) return;
        BlockEntity block = event.getLevel().getBlockEntity(event.getPos());
        CustomData covers = block.components().get(GTCovers.COVERS_ON_ITEM.get());
        if (covers == null) return;
        block.setComponents(block.components().filter(type -> type != GTCovers.COVERS_ON_ITEM.get()));
        Covers.restore(block, covers.copyTag());
    }
}
