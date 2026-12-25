package gregtech.tool.electric;

import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialEnchantments.Use;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTSounds;
import gregtech.tool.Felling;
import gregtech.tool.InventoryPlacing;
import gregtech.tool.LeafTrimming;
import gregtech.tool.OreCrushing;
import gregtech.tool.SawItem;
import gregtech.tool.ToolLayer;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolProperties.Builder;
import gregtech.tool.ToolProperties.Effect;
import gregtech.tool.ToolTypes;
import gregtech.tool.electric.ElectricToolType.DropConversion;
import gregtech.tool.electric.ElectricToolType.Placing;
import net.minecraft.sounds.SoundEvents;

import java.util.List;
import java.util.Optional;

import static gregtech.tool.ToolLayer.Part.HANDLE;
import static gregtech.tool.ToolLayer.Part.HEAD;
import static gregtech.tool.ToolLayer.ofForm;
import static gregtech.tool.ToolLayer.ofPicture;

/** The numbers of every electric tool, as in the original, and in the order of its creative tab. */
public final class ElectricToolTypes {
    private static final List<Placing> TORCHES = List.of(InventoryPlacing::plugLeak, InventoryPlacing::placeTorch);
    private static final List<Placing> WOODWORK = List.of(InventoryPlacing::plantSapling, InventoryPlacing::placeWorkbench);
    private static final DropConversion CHAINSAW = (event, tool, properties, drops) ->
            SawItem.cutLeavesOrIce(event, drops) ? 0 : Felling.chop(event, tool, properties, drops);
    private static final DropConversion TRIMMER = (event, tool, properties, drops) -> {
        LeafTrimming.trim(event.getState(), event.getLevel().random, drops);
        return 0;
    };
    private static final String JACKHAMMER = "jack_hammer_hv";
    private static final String JACKHAMMER_NO_ORES = "jack_hammer_hv_no_ores";

    /** For the mixing bowl, which asks for this tool. */
    public static final ToolProperties MIXER = made("mixer", 3 * MaterialUnits.UNIT / 2).enchantedAs()
            .wear(200, 100, 100, 400, 100).damage(1.5F)
            .drawnWith(ofPicture(HEAD, "tip_electric_mixer"), ofPicture(HANDLE, "handle_electric_mixer"));

    private static final ToolProperties BUZZSAW = made("buzzsaw", amountOf("toolHeadBuzzSaw"))
            .wear(50, 100, 100, 300, 100)
            .effects(Effect.COLLECTS_DROPS)
            .useSound(() -> SoundEvents.WOOD_BREAK).sounds(GTSounds.CHAINSAW_WORKING, GTSounds.CHAINSAW_HITTING, GTSounds.CHAINSAW_WORKING)
            .drawnWith(ofForm(HEAD, "toolHeadBuzzSaw"), ofPicture(HANDLE, "handle_buzzsaw"));

    private static final ToolProperties SCREWDRIVER = made("screwdriver", amountOf("toolHeadScrewdriver")).enchantedAs()
            .wear(200, 100, 200, 200, 100).damage(1.5F)
            .useSound(GTSounds.SCREWDRIVER).sounds(() -> SoundEvents.EMPTY, () -> SoundEvents.EMPTY, GTSounds.SCREWDRIVER)
            .drawnWith(ofForm(HEAD, "toolHeadScrewdriver"), ofPicture(HANDLE, "handle_electric_screwdriver"));

    private static final ToolProperties DRILL = made("hand_drill", amountOf("stick")).enchantedAs()
            .wear(200, 100, 100, 400, 100).damage(1.5F)
            .effects(Effect.COLLECTS_DROPS)
            .useSound(GTSounds.SCREWDRIVER).sounds(() -> SoundEvents.EMPTY, () -> SoundEvents.EMPTY, GTSounds.SCREWDRIVER)
            .drawnWith(ofPicture(HEAD, "tip_electric_drill"), ofPicture(HANDLE, "handle_electric_drill"));

    private static final ToolProperties TRIMMING = made("branch_cutter", 2 * amountOf("toolHeadSword"))
            .damage(2).speed(0.25F)
            .effects(Effect.COLLECTS_DROPS)
            .drawnWith(ofPicture(HEAD, "tip_electric_trimmer"), ofPicture(HANDLE, "handle_electric_trimmer"));

    private static final List<ElectricToolType> ALL = List.of(
            miningDrill(1, miningDrill().wear(25, 100, 100, 200, 100).damage(2).speed(3)),
            miningDrill(2, miningDrill().wear(100, 400, 3200, 800, 100).damage(2.5F).quality(1).speed(6).durability(2)),
            miningDrill(3, miningDrill().wear(400, 1600, 12_800, 3200, 100).damage(3).quality(1).speed(9).durability(4)),
            chainsaw(1, chainsaw().wear(50, 1, 200, 800, 200).damage(3).speed(2)),
            chainsaw(2, chainsaw().wear(200, 1, 200, 3200, 200).damage(3.5F).speed(3).durability(2)),
            chainsaw(3, chainsaw().wear(800, 1, 200, 12_800, 200).damage(4).speed(4).durability(4)),
            wrench(1, false), wrench(2, false), wrench(3, false),
            jackhammer(JACKHAMMER, 130, JACKHAMMER_NO_ORES), jackhammer(JACKHAMMER_NO_ORES, 132, JACKHAMMER),
            new ElectricToolType("buzzsaw_lv", 140, 1, BUZZSAW, ToolTypes.SAW, List.of("saw", "saw_axe"), Optional.empty(), DropConversion.NONE, WOODWORK),
            simple("screwdriver_lv", 150, SCREWDRIVER, ToolTypes.SCREWDRIVER, DropConversion.NONE, "screwdriver"),
            simple("hand_drill_lv", 160, DRILL, ToolTypes.HAND_DRILL, DropConversion.NONE, "drill", "hand_drill"),
            simple("mixer_lv", 170, MIXER, MIXER, DropConversion.NONE, "mixer"),
            wrench(1, true), wrench(2, true), wrench(3, true),
            simple("trimmer_lv", 190, TRIMMING, ToolTypes.BRANCH_CUTTER, TRIMMER, "branch_cutter"));

    private ElectricToolTypes() {}

    public static List<ElectricToolType> all() {
        return ALL;
    }

    private static ElectricToolType miningDrill(int tier, Builder numbers) {
        ToolProperties properties = numbers.drawnWith(ofForm(HEAD, "toolHeadDrill"), powerUnit(tier));
        return new ElectricToolType("mining_drill_" + nameOf(tier), 98 + 2 * tier, tier, properties, properties,
                List.of("mining_drill"), Optional.empty(), DropConversion.NONE, TORCHES);
    }

    private static Builder miningDrill() {
        return made("mining_drill", amountOf("toolHeadDrill")).effects(Effect.COLLECTS_DROPS)
                .sounds(GTSounds.SOFT_DRILL, GTSounds.SOFT_DRILL, GTSounds.SOFT_DRILL);
    }

    private static ElectricToolType chainsaw(int tier, Builder numbers) {
        ToolProperties properties = numbers.drawnWith(ofForm(HEAD, "toolHeadChainsaw"), powerUnit(tier));
        return new ElectricToolType("chainsaw_" + nameOf(tier), 108 + 2 * tier, tier, properties, ToolTypes.SAW,
                List.of("saw", "saw_axe"), Optional.empty(), CHAINSAW, WOODWORK);
    }

    private static Builder chainsaw() {
        return made("chainsaw", amountOf("toolHeadChainsaw")).quality(1).enchantedAs(Use.TOOL, Use.WEAPON)
                .effects(Effect.FELLS_TREES, Effect.MASSACRES_CREEPERS)
                .speedOn(state -> state.is(ToolTypes.TREE_TRUNKS), 2)
                .useSound(() -> SoundEvents.WOOD_BREAK).sounds(GTSounds.CHAINSAW_WORKING, GTSounds.CHAINSAW_HITTING, GTSounds.CHAINSAW_WORKING);
    }

    /** Wrenches and monkey wrenches are the same tool in two modes. */
    private static ElectricToolType wrench(int tier, boolean isMonkeyWrench) {
        Builder numbers = made("wrench", amountOf("toolHeadWrench")).exhaustion(0.6F).recovery(2).effects(Effect.COLLECTS_DROPS)
                .useSound(GTSounds.WRENCH).sounds(GTSounds.WRENCH, () -> SoundEvents.EMPTY, GTSounds.WRENCH);
        switch (tier) {
            case 1 -> numbers.wear(50, 100, 800, 200, 100).damage(1).speed(2);
            case 2 -> numbers.wear(200, 400, 3200, 800, 100).damage(1.5F).quality(1).speed(3).durability(2);
            default -> numbers.wear(800, 1600, 12_800, 3200, 100).damage(2).quality(1).speed(4).durability(4);
        }
        String wrench = "wrench_" + nameOf(tier);
        String monkeyWrench = "monkey_" + wrench;
        return new ElectricToolType(isMonkeyWrench ? monkeyWrench : wrench, (isMonkeyWrench ? 178 : 118) + 2 * tier, tier,
                numbers.drawnWith(ofForm(HEAD, "toolHeadWrench"), powerUnit(tier)),
                isMonkeyWrench ? ToolTypes.MONKEY_WRENCH : ToolTypes.WRENCH, List.of("wrench", "monkey_wrench"),
                Optional.of(isMonkeyWrench ? wrench : monkeyWrench), DropConversion.NONE, List.of());
    }

    private static ElectricToolType jackhammer(String path, int originalId, String otherMode) {
        ToolProperties properties = made(path.equals(JACKHAMMER) ? "jack_hammer" : "jack_hammer_no_ores", 3 * MaterialUnits.UNIT / 2)
                .wear(200, 200, 3200, 800, 100).damage(3).quality(1).speed(12).durability(2)
                .sounds(GTSounds.HARD_DRILL, GTSounds.HARD_DRILL, GTSounds.HARD_DRILL)
                .drawnWith(ofPicture(HEAD, "jackhammer"));
        return new ElectricToolType(path, originalId, 3, properties, properties, List.of("jack_hammer"), Optional.of(otherMode),
                (event, tool, numbers, drops) -> OreCrushing.crush(event, drops), TORCHES);
    }

    private static ElectricToolType simple(String path, int originalId, ToolProperties properties, ToolProperties usedAs,
                                           DropConversion conversion, String... usableAs) {
        return new ElectricToolType(path, originalId, 1, properties, usedAs, List.of(usableAs), Optional.empty(), conversion, List.of());
    }

    private static Builder made(String mineable, long materialAmount) {
        return ToolProperties.inOnePiece(materialAmount, mineable);
    }

    private static ToolLayer powerUnit(int tier) {
        return ofPicture(HANDLE, "power_unit_" + nameOf(tier));
    }

    private static String nameOf(int tier) {
        return List.of("lv", "mv", "hv").get(tier - 1);
    }

    private static long amountOf(String form) {
        return MaterialCatalog.get().form(form).amount();
    }
}
