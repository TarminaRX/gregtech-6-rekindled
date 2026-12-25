package gregtech.machine.hopper;

import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;

/** Hoppers let everything through as it comes, and queue hoppers let nothing overtake. */
public enum HopperKind {
    HOPPER("MultiTileEntityHopper", "hopper", new HopperSetting(0, false), 0),
    QUEUE("MultiTileEntityQueueHopper", "queue_hopper", new HopperSetting(HopperSetting.FULL_STACK, false), 1);

    private final String originalClass;
    private final String path;
    private final HopperSetting standard;
    private final int smallestAmount;

    HopperKind(String originalClass, String path, HopperSetting standard, int smallestAmount) {
        this.originalClass = originalClass;
        this.path = path;
        this.standard = standard;
        this.smallestAmount = smallestAmount;
    }

    public String originalClass() {
        return originalClass;
    }

    /** Its folder, both of identifiers and of textures. */
    public String path() {
        return path;
    }

    /** How a new one is set. */
    public HopperSetting standard() {
        return standard;
    }

    /** What a tool changes, or null if it does nothing. */
    HopperSetting change(HopperSetting setting, ToolProperties tool, boolean backwards) {
        if (tool == ToolTypes.SCREWDRIVER) {
            int amount = setting.amount() + (backwards ? -1 : 1);
            if (amount < smallestAmount) amount = HopperSetting.FULL_STACK;
            if (amount > HopperSetting.FULL_STACK) amount = smallestAmount;
            return setting.withAmount(amount);
        }
        if (tool == ToolTypes.MONKEY_WRENCH && this == HOPPER) return new HopperSetting(setting.amount(), !setting.exact());
        return tool == ToolTypes.SOFT_HAMMER ? standard : null;
    }
}
