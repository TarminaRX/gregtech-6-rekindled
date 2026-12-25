package gregtech.tool;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTSounds;
import gregtech.tool.ToolProperties.Effect;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.ItemAbilities;

import static gregtech.tool.ToolLayer.Part.HANDLE;
import static gregtech.tool.ToolLayer.Part.HEAD;
import static gregtech.tool.ToolLayer.ofForm;
import static gregtech.tool.ToolLayer.ofPicture;

/**
 * The numbers of every kind of tool, as in the original.
 *
 * <p>What a tool mines is a block tag of the same name in {@code data/gregtech/tags/block/mineable}.
 */
public final class ToolTypes {
    /** Vines, pumpkins and other plants that are no trouble for a blade, but hold up a saw or axe. */
    public static final TagKey<Block> SOFT_PLANTS = tag("soft_plants");
    /** Trunks, including those of huge mushrooms. */
    public static final TagKey<Block> TREE_TRUNKS = tag("tree_trunks");

    private static final ToolLayer ROD = ofForm(HANDLE, "stick");

    public static final ToolProperties HARD_HAMMER = ToolProperties.withHead("toolHeadHammer", "hard_hammer")
            .heads(material -> !isSoft(material)) // The original makes soft hammers out of those.
            .wear(25, 50, 400, 200, 100).damage(5).speed(0.75F).exhaustion(0.6F).recovery(2)
            .speedOn(state -> state.is(Blocks.SPAWNER), 128)
            .effects(Effect.BREAKS_GOLEMS)
            .drawnWith(ROD, ofForm(HEAD, "toolHeadHammer"));

    /** Switches machines and containers between their modes. */
    public static final ToolProperties SOFT_HAMMER = ToolProperties.withHead("toolHeadHammer", "soft_hammer")
            .heads(ToolTypes::isSoft)
            .wear(50, 100, 800, 200, 100).damage(3).speed(0.1F).recovery(2).durability(8)
            .drawnWith(ROD, ofForm(HEAD, "toolHeadHammer"));

    public static final ToolProperties WRENCH = wrenchDrawnAs("wrench");

    /** Mines like a wrench, but switches what blocks do by themselves instead of turning them. */
    public static final ToolProperties MONKEY_WRENCH = wrenchDrawnAs("monkeywrench");

    /** Tells what a block is up to. */
    public static final ToolProperties MAGNIFYING_GLASS = ToolProperties.withHead("lens", "magnifying_glass")
            .heads(material -> material.toolTypes() > 0)
            .wear(50, 100, 400, 200, 100)
            .effects(Effect.BREAKS_HARMLESSLY)
            .useSound(() -> SoundEvents.VILLAGER_TRADE)
            .drawnWith(ofPicture(HEAD, "magnifying_glass"));

    /** Not made of a material and never worn, see {@link ThermometerItem}. This only tells blocks which tool it is. */
    public static final ToolProperties THERMOMETER = ToolProperties.inOnePiece(0, "thermometer").drawnWith();

    public static final ToolProperties FILE = ToolProperties.withHead("toolHeadFile", "file")
            .wear(50, 100, 400, 200, 100).damage(1.5F)
            .speedOn(state -> state.is(Blocks.IRON_BARS), 3)
            .drawnWith(ofForm(HEAD, "toolHeadFile"), ofPicture(HANDLE, "handle_file"));

    public static final ToolProperties SAW = ToolProperties.withHead("toolHeadSaw", "saw")
            .wear(50, 100, 100, 200, 100).damage(1.75F)
            .speedOn(state -> state.is(BlockTags.LOGS), 0.5F)
            .speedOn(state -> state.is(SOFT_PLANTS), 0.25F)
            .speedOn(state -> state.is(BlockTags.MINEABLE_WITH_AXE), 2)
            .effects(Effect.COLLECTS_DROPS)
            .drawnWith(ofPicture(HANDLE, "handle_saw"), ofForm(HEAD, "toolHeadSaw"));

    public static final ToolProperties SCREWDRIVER = ToolProperties.withHead("toolHeadScrewdriver", "screwdriver")
            .wear(200, 100, 400, 200, 100).damage(1.5F)
            .useSound(GTSounds.SCREWDRIVER)
            .drawnWith(ofForm(HEAD, "toolHeadScrewdriver"), ofPicture(HANDLE, "handle_screwdriver"));

    public static final ToolProperties CHISEL = ToolProperties.withHead("toolHeadChisel", "chisel")
            .wear(50, 100, 400, 200, 25).damage(1.5F)
            .effects(Effect.COLLECTS_DROPS)
            .useSound(() -> SoundEvents.STONE_BREAK)
            .drawnWith(ofForm(HEAD, "toolHeadChisel"), ofPicture(HANDLE, "handle_chisel"));

    public static final ToolProperties HAND_DRILL = ToolProperties.inOnePiece(
                    amountOf("toolHeadArrow") + 2 * amountOf("bolt"), "hand_drill")
            .damage(0.5F).speed(0.5F).durability(0.25F)
            .effects(Effect.COLLECTS_DROPS)
            .drawnWith(ofPicture(HEAD, "hand_drill"));

    public static final ToolProperties KNIFE = ToolProperties.inOnePiece(MaterialUnits.UNIT, "sword")
            .wear(100, 100, 100, 200, 100).damage(2).speed(0.5F)
            .effects(Effect.COLLECTS_DROPS)
            .drawnWith(ofPicture(HEAD, "knife"));

    /** For shaping clay in the crafting grid. It mines nothing. */
    public static final ToolProperties ROLLING_PIN = ToolProperties.inOnePiece(2 * MaterialUnits.UNIT, "rolling_pin")
            .wear(50, 50, 50, 200, 100).damage(2)
            .drawnWith(ofPicture(HEAD, "rolling_pin"));

    /** For making pipes in the crafting grid. It mines nothing. */
    public static final ToolProperties BENDING_CYLINDER = ToolProperties.inOnePiece(6 * MaterialUnits.UNIT, "bending_cylinder")
            .wear(50, 100, 100, 200, 100).damage(2)
            .drawnWith(ofPicture(HEAD, "bending_cylinder"));

    /** For wires, which do not exist yet, and for crafting the shapes of extruders. */
    public static final ToolProperties WIRE_CUTTER = ToolProperties.inOnePiece(4 * MaterialUnits.UNIT, "wire_cutter")
            .wear(100, 100, 400, 200, 100).damage(1.25F)
            .effects(Effect.COLLECTS_DROPS)
            .drawnWith(ofPicture(HEAD, "wire_cutter"));

    /** Takes covers off, see {@code gregtech.cover}. Also for rails and everything that lies around on the ground. */
    public static final ToolProperties CROWBAR = ToolProperties.inOnePiece(3 * MaterialUnits.UNIT / 2, "crowbar")
            .wear(50, 100, 100, 200, 100).damage(2)
            .effects(Effect.COLLECTS_DROPS)
            .useSound(() -> SoundEvents.ITEM_BREAK)
            .drawnWith(ofPicture(HEAD, "crowbar"));

    /** Throws away what is in a tank or pipe. See {@link PlungerItem}. */
    public static final ToolProperties PLUNGER = ToolProperties.inOnePiece(0, "plunger")
            .damage(1.25F).durability(0.25F)
            .effects(Effect.COLLECTS_DROPS)
            .useSound(() -> SoundEvents.SLIME_BLOCK_PLACE)
            .drawnWith(ofPicture(HEAD, "plunger"));
    /** Also cuts what a knife cuts, see {@link ScissorsItem}. */
    public static final ToolProperties SCISSORS = ToolProperties.inOnePiece(
                    2 * MaterialUnits.UNIT + amountOf("screw") + 2 * amountOf("ring"), "scissors")
            .wear(200, 100, 100, 200, 100)
            .effects(Effect.COLLECTS_DROPS)
            .useSound(() -> SoundEvents.WOOL_BREAK)
            .drawnWith(ofPicture(HEAD, "scissors"));
    /** Takes hot things out of molds and basins, and stacks out of storage, without touching them. */
    public static final ToolProperties PINCERS = ToolProperties.inOnePiece(
                    2 * MaterialUnits.UNIT + amountOf("screw") + 2 * amountOf("stick"), "pincers")
            .wear(100, 100, 100, 200, 100).damage(2)
            .effects(Effect.COLLECTS_DROPS)
            .useSound(() -> SoundEvents.UI_BUTTON_CLICK.value())
            .drawnWith(ofPicture(HEAD, "pincers"));
    public static final ToolProperties SWORD = ToolProperties.withHead("toolHeadSword", "sword")
            .wear(200, 100, 100, 100, 100).damage(4)
            .drawnWith(ofForm(HEAD, "toolHeadSword"), ofPicture(HANDLE, "handle_sword"));

    public static final ToolProperties PICKAXE = ToolProperties.withHead("toolHeadPickaxe", "pickaxe")
            .wear(25, 100, 100, 200, 100).damage(3).recovery(2)
            .effects(Effect.IGNORES_ARMOR)
            .drawnWith(ROD, ofForm(HEAD, "toolHeadPickaxe"));

    public static final ToolProperties SHOVEL = ToolProperties.withHead("toolHeadShovel", "shovel")
            .wear(50, 100, 100, 200, 100).damage(1.5F)
            .rightClick(ItemAbilities.SHOVEL_FLATTEN, SoundEvents.SHOVEL_FLATTEN, 50)
            .useSound(() -> SoundEvents.GRAVEL_BREAK)
            .drawnWith(ROD, ofForm(HEAD, "toolHeadShovel"));

    public static final ToolProperties AXE = ToolProperties.withHead("toolHeadAxe", "axe")
            .wear(50, 1, 100, 200, 100).damage(3)
            .speedOn(state -> state.is(TREE_TRUNKS), 2)
            .speedOn(state -> state.is(SOFT_PLANTS) || state.is(BlockTags.LEAVES), 0.25F)
            .effects(Effect.FELLS_TREES)
            .drawnWith(ROD, ofForm(HEAD, "toolHeadAxe"));

    public static final ToolProperties HOE = ToolProperties.withHead("toolHeadHoe", "hoe")
            .wear(50, 100, 100, 200, 100).damage(1.5F).recovery(0.5F)
            .rightClick(ItemAbilities.HOE_TILL, SoundEvents.HOE_TILL, 100)
            .drawnWith(ROD, ofForm(HEAD, "toolHeadHoe"));

    /** Takes saplings instead of leaves, see {@link LeafTrimming}. */
    public static final ToolProperties BRANCH_CUTTER = ToolProperties.inOnePiece(5 * MaterialUnits.UNIT, "branch_cutter")
            .damage(2.5F).speed(0.25F).durability(0.25F)
            .effects(Effect.COLLECTS_DROPS)
            .drawnWith(ofPicture(HEAD, "grafter"));

    private ToolTypes() {}

    private static ToolProperties wrenchDrawnAs(String picture) {
        return ToolProperties.inOnePiece(4 * MaterialUnits.UNIT, "wrench")
                .wear(50, 100, 800, 200, 100).damage(5).exhaustion(0.6F).recovery(2)
                .effects(Effect.BREAKS_GOLEMS, Effect.COLLECTS_DROPS)
                .useSound(GTSounds.WRENCH)
                .drawnWith(ofPicture(HEAD, picture));
    }

    private static boolean isSoft(Material material) {
        return material.hasTag(MaterialTags.WOOD) || material.hasTag(MaterialTags.BOUNCY)
                || material.hasTag(MaterialTags.STRETCHY);
    }

    private static long amountOf(String form) {
        return MaterialCatalog.get().form(form).amount();
    }

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, GregTech.id(name));
    }
}
