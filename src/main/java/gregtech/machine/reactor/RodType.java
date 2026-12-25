package gregtech.machine.reactor;

import org.jetbrains.annotations.Nullable;

/**
 * What one kind of rod does in a reactor.
 *
 * @param number     number in the original
 * @param numbers    of a fuel rod, otherwise null
 * @param durability how much a fuel rod or a breeder rod starts with
 * @param loss       how many neutrons get lost on each side of a breeder rod
 * @param successor  what a used up fuel rod or a finished breeder rod becomes, what an enriched rod was, or otherwise 0
 */
public record RodType(int number, Kind kind, @Nullable FuelNumbers numbers, long durability, int loss, int successor) {
    public enum Kind {
        EMPTY("Base", "empty"), FUEL("Nuclear", "fuel"), DEPLETED("Depleted", "depleted"), BREEDER("Breeder", "breeder"),
        PRODUCT("Product", "product"), ABSORBER("Absorber", "absorber"), REFLECTOR("Reflector", "reflector"), MODERATOR("Moderator", "moderator");

        private final String originalClass;
        private final String path;

        Kind(String originalClass, String path) {
            this.originalClass = "MultiTileEntityReactorRod" + originalClass;
            this.path = path;
        }

        /** The class in the original, without its package. */
        public String originalClass() {
            return originalClass;
        }

        public String path() {
            return path;
        }

        /** Whether two rods of the same type can differ. */
        public boolean hasState() {
            return this == FUEL || this == BREEDER || this == MODERATOR;
        }
    }

    /**
     * The numbers of a fuel without anything around it.
     *
     * @param self     neutrons that are always on the rod itself
     * @param emission neutrons that it gives to each of its neighbours
     * @param divider  it gives one more for this many on it
     * @param maximum  what it bears without wearing faster
     */
    public record FuelNumbers(int self, int emission, int divider, int maximum) {
        /** What becomes of them in a coolant. Null stands for no coolant. */
        public FuelNumbers in(@Nullable Coolant coolant) {
            return switch (coolant) {
                case INDUSTRIAL_COOLANT -> new FuelNumbers(self * 4, emission * 4, divider * 2, maximum);
                case CARBON_DIOXIDE -> new FuelNumbers(self * 3, emission, divider, maximum);
                case HELIUM -> new FuelNumbers(self, emission / 2, divider, maximum);
                case LITHIUM_CHLORIDE -> new FuelNumbers(self * 5, emission / 2, divider, maximum + Math.ceilDiv(maximum, 4));
                case THORIUM_SALT -> new FuelNumbers(0, emission / 2, divider - 1, maximum * 4);
                case TIN, SODIUM -> new FuelNumbers(self, emission, divider - 1, maximum);
                case HEAVY_WATER -> new FuelNumbers(self, emission, divider, Math.ceilDiv(maximum, 8));
                case TRITIATED_WATER -> new FuelNumbers(self, emission, divider, Math.ceilDiv(maximum, 16));
                case DISTILLED_WATER, SEMIHEAVY_WATER -> this;
                case null -> this;
            };
        }

        /** Whether four neighbours of the same kind make each other emit more and more. */
        public boolean isCritical() {
            return divider <= 4;
        }
    }
}
