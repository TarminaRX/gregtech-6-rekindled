package gregtech.energy;

/**
 * Something that takes in GregTech energy through one side.
 *
 * <p>GregTech moves energy in packets. The size of a packet matters as much as how many there are: too small does
 * nothing, too big can destroy a machine. That is why this is not a plain "amount of energy" like Forge Energy.
 */
public interface EnergyReceiver {
    /**
     * Offers packets of energy.
     *
     * @param type       kind of energy
     * @param packetSize size of each packet; some types use the sign for a direction
     * @param packets    how many packets are offered
     * @param simulate   if true, only calculates the result and changes nothing
     * @return how many packets were used, from 0 to {@code packets}
     */
    long insert(EnergyType type, long packetSize, long packets, boolean simulate);

    /**
     * Whether this kind of energy is any use here at all, even if there is no room for it at the moment.
     *
     * <p>A packet that is far too big is used up by everything that takes its kind, also if it is full or switched off.
     */
    default boolean takes(EnergyType type) {
        return insert(type, Long.MAX_VALUE, 1, true) > 0;
    }
}
