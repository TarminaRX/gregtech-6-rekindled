package gregtech.recipe;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a bath does to an item without making another one of it. */
@ExtendWith(EphemeralTestServerProvider.class)
class BathTreatmentsTest {
    private static Optional<MachineRecipe> find(ServerLevel level, String fluid, ItemStack item) {
        return BathRecipes.BATH.find(level, new MachineInputs(List.of(item), List.of(new FluidStack(GTFluids.get(fluid), 1000))));
    }

    private static void assertCosts(MachineRecipe recipe, int fluid, long duration) {
        assertEquals(1, recipe.inputs().getFirst().item().getCount());
        assertEquals(fluid, recipe.fluidInputs().getFirst().getAmount());
        assertEquals(0, recipe.energyPerTick());
        assertEquals(duration, recipe.duration());
    }

    @Test
    void leatherIsDyedLikeInACraftingGrid(MinecraftServer server) {
        TestSite.on(server, site -> {
            ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
            boots.setDamageValue(5);
            MachineRecipe red = find(site.level, "dye.flower.red", boots).orElseThrow();
            assertCosts(red, 144, 512);
            ItemStack dyed = red.outputs().getFirst().item();
            assertTrue(ItemStack.matches(DyedItemColor.applyDyes(boots, List.of(DyeItem.byColor(DyeColor.RED))), dyed));
            assertEquals(5, dyed.getDamageValue());

            MachineRecipe mixed = find(site.level, "blueberryjuice", dyed).orElseThrow();
            assertCosts(mixed, 250, 512);
            int color = mixed.outputs().getFirst().item().get(DataComponents.DYED_COLOR).rgb();
            assertFalse(color == dyed.get(DataComponents.DYED_COLOR).rgb());
            assertTrue(find(site.level, "chlorine", dyed).isEmpty(), "The original does not bleach armour");
            assertTrue(find(site.level, "dye.flower.red", new ItemStack(Items.IRON_BOOTS)).isEmpty());
        });
    }

    @Test
    void projectilesAreEnchanted(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (String form : List.of("arrowGtWood", "arrowGtPlastic", "bulletGtSmall", "bulletGtMedium", "bulletGtLarge")) {
                ItemStack projectile = MaterialItemLookup.stack(form, MaterialCatalog.get().material("Bronze"), 16);
                MachineRecipe holy = find(site.level, "holywater", projectile).orElseThrow();
                assertCosts(holy, 25, 16);
                ItemStack blessed = holy.outputs().getFirst().item();
                assertEquals(1, blessed.getCount());
                assertEquals(10, blessed.getEnchantmentLevel(enchantment(site.level, Enchantments.SMITE)));
                assertTrue(find(site.level, "holywater", blessed).isEmpty(), "Once is enough");

                ItemStack both = find(site.level, "fierytears", blessed).orElseThrow().outputs().getFirst().item();
                assertEquals(10, both.getEnchantmentLevel(enchantment(site.level, Enchantments.SMITE)));
                assertEquals(3, both.getEnchantmentLevel(enchantment(site.level, Enchantments.FIRE_ASPECT)));
                assertTrue(find(site.level, "fieryblood", both).isEmpty());
            }
            ItemStack iron = MaterialItemLookup.stack("arrowGtWood", MaterialCatalog.get().material("Iron"), 1);
            ItemStack fiery = find(site.level, "fieryblood", iron).orElseThrow().outputs().getFirst().item();
            assertEquals("FierySteel", MaterialItemLookup.contentOf(fiery).orElseThrow().material().name(), "Changing the material comes first");
            assertTrue(find(site.level, "holywater", new ItemStack(Items.ARROW)).isEmpty(), "The original leaves vanilla arrows alone");
        });
    }

    private static Holder<Enchantment> enchantment(ServerLevel level, ResourceKey<Enchantment> key) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    @Test
    void foodTakesOnePotion(MinecraftServer server) {
        TestSite.on(server, site -> {
            MachineRecipe recipe = find(site.level, "potion.speed.strong", new ItemStack(Items.BREAD, 3)).orElseThrow();
            assertCosts(recipe, 250, 512);
            ItemStack bread = recipe.outputs().getFirst().item();
            assertTrue(find(site.level, "potion.poison", bread).isEmpty());
            assertTrue(find(site.level, "potion.poison", new ItemStack(Items.MUSHROOM_STEW)).isEmpty(), "The original sees a bowl of fluid");
            assertTrue(find(site.level, "potion.poison", new ItemStack(Items.STONE)).isEmpty());

            // It still stacks after the world was saved.
            Tag saved = bread.save(site.level.registryAccess());
            assertTrue(ItemStack.matches(bread, ItemStack.parse(site.level.registryAccess(), saved).orElseThrow()));

            int worked = 0;
            ServerPlayer player = TestPlayers.holding(site.level, bread);
            for (int i = 0; i < 200; i++) {
                EventHooks.onItemUseFinish(player, bread.copy(), 0, ItemStack.EMPTY);
                MobEffectInstance speed = player.getEffect(MobEffects.MOVEMENT_SPEED);
                if (speed == null) continue;
                worked++;
                assertEquals(1800, speed.getDuration());
                assertEquals(1, speed.getAmplifier());
                player.removeAllEffects();
            }
            assertTrue(worked > 150 && worked < 200, "Nine out of ten work, but it was " + worked + " of 200");
            EventHooks.onItemUseFinish(player, new ItemStack(Items.BREAD), 0, ItemStack.EMPTY);
            assertTrue(player.getActiveEffects().isEmpty());
        });
    }

    @Test
    void everyPotionExists(MinecraftServer server) {
        for (String fluid : List.of("medicine.heal", "medicine.laxative", "potion.damage", "potion.invisibility.long", "potion.regen")) {
            assertNotNull(BathPotions.of(new FluidStack(GTFluids.get(fluid), 1)).orElseThrow());
        }
        assertTrue(BathPotions.of(new FluidStack(GTFluids.get("water"), 1)).isEmpty());
    }
}
