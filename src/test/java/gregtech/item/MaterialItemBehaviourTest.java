package gregtech.item;

import gregtech.ServerWorldExtension;
import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What material items do beyond being an ingredient: burning, surviving fire, leaving containers, getting washed. */
@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class MaterialItemBehaviourTest {
    private static final BlockPos CAULDRON = new BlockPos(3, 100, 3);

    private static ItemStack item(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    @Test
    void coalDustBurnsAndChemicalTubesLeaveTheirTube(MinecraftServer server) {
        assertEquals(1600, item("dust", "Coal", 1).getBurnTime(null));
        assertEquals(0, item("ingot", "Bronze", 1).getBurnTime(null));
        ItemStack tube = item("chemtube", "Water", 1);
        assertTrue(ItemStack.isSameItem(item("chemtube", "Empty", 1), tube.getCraftingRemainingItem()));
        assertTrue(item("chemtube", "Empty", 1).getCraftingRemainingItem().isEmpty());
    }

    @Test
    void unburnableMaterialsSurviveFire(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertFalse(item("ingot", "Tungsten", 1).canBeHurtBy(level.damageSources().inFire()));
        assertTrue(item("ingot", "Bronze", 1).canBeHurtBy(level.damageSources().source(DamageTypes.IN_FIRE)));
    }

    @Test
    void crushedOreGetsCleanInACauldronAndTakesAThirdOfTheWater(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        TestLevels.loadEntities(level, CAULDRON);
        level.setBlockAndUpdate(CAULDRON, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        ItemEntity crushed = new ItemEntity(level, CAULDRON.getX() + 0.5, CAULDRON.getY() + 0.5, CAULDRON.getZ() + 0.5, item("crushed", "Copper", 2));
        level.addFreshEntity(crushed);
        assertTrue(CauldronWashing.wash(crushed));
        assertEquals(1, crushed.getItem().getCount());
        assertEquals(2, level.getBlockState(CAULDRON).getValue(LayeredCauldronBlock.LEVEL));
        List<ItemEntity> washed = level.getEntitiesOfClass(ItemEntity.class, crushed.getBoundingBox().inflate(2),
                entity -> ItemStack.isSameItem(entity.getItem(), item("crushedPurified", "Copper", 1)));
        assertEquals(1, washed.size());
        crushed.discard();
        level.getEntitiesOfClass(ItemEntity.class, crushed.getBoundingBox().inflate(2)).forEach(ItemEntity::discard);

        ItemEntity ingot = new ItemEntity(level, CAULDRON.getX() + 0.5, CAULDRON.getY() + 0.5, CAULDRON.getZ() + 0.5, item("ingot", "Bronze", 1));
        assertFalse(CauldronWashing.wash(ingot));
        level.setBlockAndUpdate(CAULDRON, Blocks.AIR.defaultBlockState());
    }

    @Test
    void bedrockiumWeighsDownAndFirestoneSetsFires(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        ServerPlayer player = TestPlayers.holding(level, item("oreRaw", "Bedrockium", 1));
        InventoryHazards.check(player);
        assertEquals(3, player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier());
        assertEquals(140, player.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration());

        level.setBlockAndUpdate(CAULDRON, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(CAULDRON.below(), Blocks.STONE.defaultBlockState());
        assertFalse(InventoryHazards.setOnFire(level, CAULDRON, true));
        level.setBlockAndUpdate(CAULDRON.east(), Blocks.OAK_PLANKS.defaultBlockState());
        assertTrue(InventoryHazards.setOnFire(level, CAULDRON, true));
        assertTrue(level.getBlockState(CAULDRON).is(Blocks.FIRE));
        for (BlockPos pos : List.of(CAULDRON, CAULDRON.below(), CAULDRON.east())) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    @Test
    void fluidDisplaysFillTanksInCreativeModeOnly(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        level.setBlockAndUpdate(CAULDRON, Blocks.CAULDRON.defaultBlockState());
        ItemStack water = FluidDisplayItem.of(new FluidStack(GTFluids.get("water"), FluidDisplayItem.BUCKET));
        ServerPlayer player = TestPlayers.holding(level, water);
        UseOnContext click = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(CAULDRON), Direction.UP, CAULDRON, false));
        water.useOn(click);
        assertTrue(level.getBlockState(CAULDRON).is(Blocks.CAULDRON));
        player.setGameMode(GameType.CREATIVE);
        water.useOn(click);
        assertTrue(level.getBlockState(CAULDRON).is(Blocks.WATER_CAULDRON));
        level.setBlockAndUpdate(CAULDRON, Blocks.AIR.defaultBlockState());
        assertTrue(FluidDisplayTab.stacks().size() > 600);
    }
}
