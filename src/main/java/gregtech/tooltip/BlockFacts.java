package gregtech.tooltip;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

import static gregtech.tooltip.MaterialTooltip.text;

/**
 * What a block of a material says about itself before the rest of the tooltip, as {@code PrefixBlockItem} did.
 *
 * @param blastResistance the original's number, which does not count that explosive materials give way at once
 * @param crowbar         whether a crowbar opens it, which takes the pieces out
 */
public record BlockFacts(boolean spawnProof, boolean falls, double blastResistance, boolean crowbar) {
    /** Bedrock, which no explosion breaks. The original's number was too large for the tooltip, too. */
    public static final double UNBREAKABLE = Double.MAX_VALUE;

    void addTo(List<Component> lines) {
        if (spawnProof) lines.add(text("spawn_proof", "Mobs cannot Spawn on this Block").withStyle(ChatFormatting.AQUA));
        if (falls) lines.add(text("gravity", "This Block is affected by Gravity").withStyle(ChatFormatting.GOLD));
        lines.add(blastResistance(blastResistance));
    }

    /** As {@code LH.getToolTipBlastResistance}, without the nuclear explosions of IndustrialCraft. */
    static Component blastResistance(double resistance) {
        Line line = Line.of(ChatFormatting.WHITE, text("blast_resistance", "Blast Resistance: "))
                .then(ChatFormatting.GOLD, (int) resistance + "." + ((int) (resistance * 10)) % 10);
        if (resistance < 4) return rating(line, ChatFormatting.RED, "blast.terrible", "(Terrible)");
        if (resistance < 12) return rating(line, ChatFormatting.RED, "blast.ghast", "(Ghast Proof)");
        if (resistance < 16) return rating(line, ChatFormatting.YELLOW, "blast.creeper", "(Creeper Proof)");
        if (resistance <= 40) return rating(line, ChatFormatting.GREEN, "blast.tnt", "(TNT Proof)");
        return rating(line, ChatFormatting.GREEN, "blast.dynamite", "(Strong Dynamite Proof)");
    }

    private static Component rating(Line line, ChatFormatting colour, String key, String english) {
        return line.then(colour, " ").then(colour, text(key, english)).done();
    }
}
