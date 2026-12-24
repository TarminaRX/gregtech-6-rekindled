package gregtech.tool;

import gregtech.ServerWorldExtension;
import gregtech.TestPlayers;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({EphemeralTestServerProvider.class, ServerWorldExtension.class})
class HardHammerTest {
    private static final BlockPos POS = new BlockPos(0, 100, 0);

    @Test
    void statsFollowTheHeadMaterial(MinecraftServer server) {
        ItemStack bronze = hammer("Bronze");
        // Bronze has durability 448, speed 5.5 and quality 2.
        assertEquals(44_800, ToolWear.maximum(bronze));
        assertEquals(0.75F * 5.5F, bronze.getDestroySpeed(Blocks.STONE.defaultBlockState()));
        double damage = bronze.getAttributeModifiers().modifiers().stream()
                .filter(entry -> entry.attribute().equals(Attributes.ATTACK_DAMAGE))
                .mapToDouble(entry -> entry.modifier().amount())
                .sum();
        assertEquals(5 + 2, damage);
    }

    @Test
    void minesOnlyWhatAHammerCan(MinecraftServer server) {
        ItemStack bronze = hammer("Bronze");
        assertTrue(bronze.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()));
        assertTrue(bronze.isCorrectToolForDrops(Blocks.GLASS.defaultBlockState()));
        assertFalse(bronze.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()));
        assertEquals(0, bronze.getDestroySpeed(Blocks.DIRT.defaultBlockState()));
        // Diamond has quality 3 and speed 8.
        assertEquals(0.75F * 8, hammer("Diamond").getDestroySpeed(Blocks.OBSIDIAN.defaultBlockState()));
    }

    @Test
    void miningWearsByHardness(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setBlockAndUpdate(POS, Blocks.STONE.defaultBlockState());
        ServerPlayer player = TestPlayers.holding(level, hammer("Bronze"));
        player.gameMode.destroyBlock(POS);

        assertTrue(level.getBlockState(POS).isAir());
        assertEquals(38 + 50, ToolWear.current(player.getMainHandItem())); // 25 * 1.5, rounded up, and smashing it
    }

    @Test
    void crushesTheOreItMines(MinecraftServer server) {
        ServerPlayer player = TestPlayers.holding(server.overworld(), hammer("Bronze"));
        List<ItemStack> drops = mine(player, stack("oreRaw", "Copper", 3), stack("oreRaw", "Iron", 1), new ItemStack(Items.COAL));

        assertEquals(3, countOf(drops, "crushed", "Copper"));
        assertEquals(3, countOf(drops, "crushed", "Hematite"));
        assertEquals(0, countOf(drops, "oreRaw", "Copper"));
        assertTrue(drops.stream().anyMatch(stack -> stack.is(Items.COAL)));
        assertEquals(4 * 50, ToolWear.current(player.getMainHandItem()));
    }

    @Test
    void leavesOtherDropsAlone(MinecraftServer server) {
        ServerPlayer player = TestPlayers.holding(server.overworld(), hammer("Bronze"));
        List<ItemStack> drops = mine(player, new ItemStack(Items.GRAVEL));
        assertTrue(drops.getFirst().is(Items.GRAVEL));
        assertEquals(0, ToolWear.current(player.getMainHandItem()));
    }

    @Test
    void creativePlayersCrushWithoutWear(MinecraftServer server) {
        ServerPlayer player = TestPlayers.holding(server.overworld(), hammer("Bronze"));
        player.getAbilities().instabuild = true;
        mine(player, stack("oreRaw", "Copper", 1));
        assertEquals(0, ToolWear.current(player.getMainHandItem()));
    }

    @Test
    void breaksIntoScrapAndTiresThePlayer(MinecraftServer server) {
        ItemStack worn = hammer("Bronze");
        worn.set(GTDataComponents.TOOL_WEAR, 44_750L);
        ServerPlayer player = TestPlayers.holding(server.overworld(), worn);
        List<ItemStack> drops = mine(player, stack("oreRaw", "Copper", 1));

        assertEquals(1, countOf(drops, "crushed", "Copper"));
        assertTrue(player.getInventory().items.stream().noneMatch(stack -> stack.is(GTTools.HARD_HAMMER)));
        int scrap = countOf(player.getInventory().items, "scrapGt", "Bronze");
        assertTrue(scrap >= 1 && scrap <= 25, "Got " + scrap);
        assertTrue(player.hasEffect(MobEffects.WEAKNESS) && player.hasEffect(MobEffects.DIG_SLOWDOWN));
    }

    @Test
    void hittingCreaturesWears(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = TestPlayers.holding(level, hammer("Bronze"));
        Pig pig = new Pig(EntityType.PIG, level);
        pig.setHealth(1);
        pig.invulnerableTime = 20;
        player.getMainHandItem().hurtEnemy(pig, player);
        player.getMainHandItem().postHurtEnemy(pig, player);
        assertEquals(200, ToolWear.current(player.getMainHandItem()));
        assertEquals(40, pig.invulnerableTime);
    }

    @Test
    void craftingWearsAndFinallyLeavesScrap(MinecraftServer server) {
        ItemStack hammer = hammer("Bronze");
        ItemStack afterwards = hammer.getCraftingRemainingItem();
        assertEquals(400, ToolWear.current(afterwards));
        assertEquals(0, ToolWear.current(hammer));

        hammer.set(GTDataComponents.TOOL_WEAR, 44_400L);
        assertEquals("scrapGt", MaterialItemLookup.contentOf(hammer.getCraftingRemainingItem()).orElseThrow().form().name());
    }

    @Test
    void creativeHammerIsForASingleUse(MinecraftServer server) {
        ItemStack plain = GTTools.HARD_HAMMER.toStack();
        assertEquals(1, ToolWear.maximum(plain));
        assertFalse(plain.hasCraftingRemainingItem());

        ServerPlayer player = TestPlayers.holding(server.overworld(), plain);
        mine(player, stack("oreRaw", "Copper", 1));
        assertTrue(player.getMainHandItem().isEmpty());
    }

    @Test
    void materialsSurviveSaving(MinecraftServer server) {
        RegistryOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        DataComponentPatch original = hammer("Bronze").getComponentsPatch();
        Tag saved = DataComponentPatch.CODEC.encodeStart(ops, original).getOrThrow();
        assertEquals(original, DataComponentPatch.CODEC.parse(ops, saved).getOrThrow());
    }

    /** Pretends that the player mined a block that dropped these items. Hammers have no recipe for the block itself. */
    private static List<ItemStack> mine(ServerPlayer player, ItemStack... dropped) {
        ServerLevel level = player.serverLevel();
        BlockState state = Blocks.DEEPSLATE.defaultBlockState();
        List<ItemEntity> entities = new ArrayList<>(Stream.of(dropped).map(stack -> new ItemEntity(level, 0, 100, 0, stack)).toList());
        BlockDropsEvent event = new BlockDropsEvent(
                level, POS, state, null, entities, player, player.getMainHandItem().copy());
        NeoForge.EVENT_BUS.post(event);
        return event.getDrops().stream().map(ItemEntity::getItem).toList();
    }

    private static int countOf(List<ItemStack> stacks, String form, String material) {
        MaterialItemLookup.Content content = new MaterialItemLookup.Content(
                MaterialCatalog.get().form(form), MaterialCatalog.get().material(material));
        return stacks.stream()
                .filter(stack -> MaterialItemLookup.contentOf(stack).filter(content::equals).isPresent())
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private static ItemStack hammer(String head) {
        return GTTools.HARD_HAMMER.get().create(ToolMaterials.of(head, "Wood"));
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
