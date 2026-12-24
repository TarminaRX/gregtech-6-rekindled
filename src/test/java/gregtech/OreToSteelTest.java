package gregtech;

import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.TestSite;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.machine.crucible.MoldBlockEntity;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.recipe.Crafting;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plays the way from ore to the first alloys, tick by tick and with nothing but fire below the crucible. */
@ExtendWith(EphemeralTestServerProvider.class)
class OreToSteelTest {
    /** The strength of the original's bronze steam engine. */
    private static final long ENGINE_STROKE = 12;

    @Test
    void clayBecomesACrucibleAndAMold(MinecraftServer server) {
        ItemStack clay = new ItemStack(Items.CLAY_BALL);
        ItemStack knife = GTTools.KNIFE.get().create(ToolMaterials.of("Flint", "Wood"));
        ItemStack planks = new ItemStack(Items.OAK_PLANKS);
        ItemStack stick = new ItemStack(Items.STICK);
        ItemStack none = ItemStack.EMPTY;
        ItemStack pin = Crafting.craft(server, 3, 3, none, none, stick, none, planks, none, stick, none, knife);
        assertEquals(GTTools.ROLLING_PIN.get(), pin.getItem());

        ItemStack crucible = Crafting.craft(server, 3, 3, clay, knife, clay, clay, pin, clay, clay, clay, clay);
        assertEquals("gregtech:crucible/ceramic", fire(server, crucible).getItemHolder().getRegisteredName());
        ItemStack mold = Crafting.craft(server, 3, 3, clay, none, clay, clay, clay, clay, knife, none, pin);
        assertEquals("gregtech:mold/ceramic", fire(server, mold).getItemHolder().getRegisteredName());
    }

    /** Three raw copper and one raw cassiterite, which holds one and a half units of tin. */
    @Test
    void oreBecomesABronzeIngot(MinecraftServer server) {
        TestSite.on(server, site -> {
            Foundry foundry = new Foundry(site);
            foundry.throwIn(MaterialItemLookup.stack("oreRaw", material("Copper"), 3));
            foundry.throwIn(MaterialItemLookup.stack("oreRaw", material("Cassiterite"), 1));
            foundry.light(8);

            int ticks = foundry.tickUntilMolten("Bronze");
            assertTrue(foundry.crucible.process().temperature() >= 1357, "Bronze needs the heat that melts copper");
            assertEquals(4 * MaterialUnits.UNIT, foundry.amountOf("Bronze"));
            assertTrue(ticks > 2000 && ticks < 4000, "It takes a few minutes, but was " + ticks + " ticks");

            assertTrue(ItemStack.matches(MaterialItemLookup.stack("ingot", material("Bronze"), 1), foundry.castIngot()));
            assertEquals(3 * MaterialUnits.UNIT, foundry.amountOf("Bronze"));
        });
    }

    /** The port has no engine yet, so this test pushes and pulls in its place. Everything else is real. */
    @Test
    void ironAndAirBecomeASteelIngot(MinecraftServer server) {
        TestSite.on(server, site -> {
            Foundry foundry = new Foundry(site);
            foundry.throwIn(new ItemStack(Items.IRON_INGOT, 4));
            foundry.light(24);
            foundry.tickUntilMolten("WroughtIron");
            // Steel needs more heat than the iron itself.
            while (foundry.crucible.process().temperature() < 2046) foundry.tick();
            assertEquals(0, foundry.amountOf("Steel"));

            var side = site.level.getCapability(GTCapabilities.ENERGY_RECEIVER, foundry.crucible.getBlockPos(), Direction.NORTH);
            for (int tick = 0; foundry.amountOf("WroughtIron") > 0; tick++) {
                assertTrue(tick < 1000, "It takes too long");
                side.insert(EnergyType.PISTON, tick % 4 < 2 ? ENGINE_STROKE : -ENGINE_STROKE, 1, false);
                foundry.tick();
            }
            assertEquals(4 * MaterialUnits.UNIT, foundry.amountOf("Steel"));
            assertTrue(ItemStack.matches(MaterialItemLookup.stack("ingot", material("Steel"), 1), foundry.castIngot()));
        });
    }

    /** The first oven that needs no engine. Garnierite is an ore of nickel. */
    @Test
    void ironAndNickelOreBecomeInvar(MinecraftServer server) {
        TestSite.on(server, site -> {
            Foundry foundry = new Foundry(site);
            foundry.throwIn(new ItemStack(Items.IRON_INGOT, 4));
            foundry.throwIn(MaterialItemLookup.stack("oreRaw", material("Garnierite"), 3));
            foundry.light(24);
            foundry.tickUntilMolten("Invar");
            assertTrue(ItemStack.matches(MaterialItemLookup.stack("ingot", material("Invar"), 1), foundry.castIngot()));
        });
    }

    /** The original counts two units of steel in every saddle. The leather burns to ashes. */
    @Test
    void aSaddleBecomesTwoSteelIngots(MinecraftServer server) {
        TestSite.on(server, site -> {
            Foundry foundry = new Foundry(site);
            foundry.throwIn(new ItemStack(Items.SADDLE));
            foundry.light(24);
            foundry.tickUntilMolten("Steel");
            assertEquals(2 * MaterialUnits.UNIT, foundry.amountOf("Steel"));
            assertTrue(ItemStack.matches(MaterialItemLookup.stack("ingot", material("Steel"), 1), foundry.castIngot()));
        });
    }

    /** A brick burning box, a ceramic crucible on top of it and a ceramic mold beside that. */
    private static final class Foundry {
        final TestSite site;
        final SolidBurningBoxBlockEntity box;
        final CrucibleBlockEntity crucible;
        final MoldBlockEntity mold;

        Foundry(TestSite site) {
            this.site = site;
            box = site.place(site.center(), "burning_box/solid/brick", SolidBurningBoxBlockEntity.class);
            crucible = site.place(site.center().above(), "crucible/ceramic", CrucibleBlockEntity.class);
            mold = site.place(site.center().above().east(), "mold/ceramic", MoldBlockEntity.class);
        }

        void throwIn(ItemStack stack) {
            Vec3 above = Vec3.atBottomCenterOf(crucible.getBlockPos().above());
            site.level.addFreshEntity(new ItemEntity(site.level, above.x, above.y, above.z, stack, 0, 0, 0));
        }

        void light(int coal) {
            box.inventory().setStackInSlot(0, new ItemStack(Items.COAL, coal));
            ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
            BlockPos pos = box.getBlockPos();
            lighter.useOn(new UseOnContext(site.level, null, InteractionHand.MAIN_HAND, lighter,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false)));
        }

        void tick() {
            site.tick(1, box, crucible, mold);
        }

        int tickUntilMolten(String material) {
            int ticks = 0;
            while (amountOf(material) == 0 || !crucible.process().isMolten(material(material))) {
                assertTrue(ticks++ < 10_000, "Still no molten " + material + " at " + crucible.process().temperature() + " K");
                tick();
            }
            return ticks;
        }

        long amountOf(String material) {
            return crucible.process().contents().amountOf(material(material));
        }

        /** Carves the mold, lets metal flow in, waits and takes the piece out, all by hand. */
        ItemStack castIngot() {
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.CHISEL.get().create(ToolMaterials.of("Copper", "Wood")));
            for (int x = 0; x < 5; x++) for (int z = 1; z < 4; z++) clickMold(player, (2 + (x + 0.5) * 2.4) / 16, (2 + (z + 0.5) * 2.4) / 16);

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // The crucible is in the west.
            clickMold(player, 0.1, 0.5);
            for (int tick = 0; mold.casting().isEmpty(); tick++) {
                assertTrue(tick < 1000, "It does not cool down");
                tick();
            }
            clickMold(player, 0.5, 0.5);
            return player.getMainHandItem();
        }

        private void clickMold(ServerPlayer player, double x, double z) {
            BlockPos pos = mold.getBlockPos();
            BlockHitResult top = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(x, 3 / 16.0, z), Direction.UP, pos, false);
            player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top);
        }
    }

    private static ItemStack fire(MinecraftServer server, ItemStack clay) {
        SingleRecipeInput furnace = new SingleRecipeInput(clay);
        return server.getRecipeManager().getRecipeFor(RecipeType.SMELTING, furnace, server.overworld())
                .orElseThrow().value().assemble(furnace, server.registryAccess());
    }

    private static Material material(String name) {
        return MaterialCatalog.get().material(name);
    }
}
