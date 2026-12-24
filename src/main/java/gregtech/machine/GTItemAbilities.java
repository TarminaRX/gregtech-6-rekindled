package gregtech.machine;

import net.neoforged.neoforge.common.ItemAbility;

/** Things that GregTech tools can do to blocks, in addition to the abilities NeoForge knows. */
public final class GTItemAbilities {
    /** Puts out fires, as fire extinguishers do. */
    public static final ItemAbility EXTINGUISH = ItemAbility.get("gregtech_extinguish");

    private GTItemAbilities() {}
}
