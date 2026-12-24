package gregtech.energy;

import gregtech.GregTech;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.BlockCapability;

/** Ways for blocks to find out what their neighbours can do. */
public final class GTCapabilities {
    /** Accepts GregTech energy on the given side of the block. */
    public static final BlockCapability<EnergyReceiver, Direction> ENERGY_RECEIVER =
            BlockCapability.createSided(GregTech.id("energy_receiver"), EnergyReceiver.class);

    private GTCapabilities() {}
}
