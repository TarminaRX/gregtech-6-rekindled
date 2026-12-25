package gregtech.registry;

import gregtech.GregTech;
import gregtech.block.litter.LayingDown;
import gregtech.block.litter.LitterBlock;
import gregtech.block.litter.RockBlock;
import gregtech.block.litter.RockBlockEntity;
import gregtech.block.litter.StickBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Registers the rocks and sticks on the ground. They have no items of their own, because they are made of others. */
public final class GTPlacedRocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GregTech.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, GregTech.MOD_ID);

    /** Those that nature put there. */
    public static final DeferredBlock<RockBlock> ROCK = BLOCKS.register("rock", () -> new RockBlock(false));
    public static final DeferredBlock<StickBlock> STICK = BLOCKS.register("stick", () -> new StickBlock(false));
    /** Those that a player put there. */
    public static final DeferredBlock<RockBlock> PLACED_ROCK = BLOCKS.register("placed_rock", () -> new RockBlock(true));
    public static final DeferredBlock<StickBlock> PLACED_STICK = BLOCKS.register("placed_stick", () -> new StickBlock(true));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RockBlockEntity>> ROCK_ENTITY = BLOCK_ENTITIES.register("rock",
            () -> BlockEntityType.Builder.of(RockBlockEntity::new, ROCK.get(), PLACED_ROCK.get()).build(null));

    private GTPlacedRocks() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        NeoForge.EVENT_BUS.addListener(LayingDown::onRightClick);
        NeoForge.EVENT_BUS.addListener(LayingDown::onExpire);
        NeoForge.EVENT_BUS.addListener(LayingDown::onTooltip);
    }

    public static List<DeferredBlock<? extends LitterBlock>> all() {
        return List.of(ROCK, STICK, PLACED_ROCK, PLACED_STICK);
    }

    /**
     * Puts down a rock during world generation.
     *
     * @param rock what it is, or an empty stack for the ordinary rock of the dimension
     */
    public static void generateRock(LevelAccessor level, BlockPos pos, ItemStack rock) {
        level.setBlock(pos, ROCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        if (!rock.isEmpty() && level.getBlockEntity(pos) instanceof RockBlockEntity entity) entity.setRock(rock);
    }
}
