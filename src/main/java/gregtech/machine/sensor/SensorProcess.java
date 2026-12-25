package gregtech.machine.sensor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A sensor with a display of six characters, six buttons and a redstone signal. What it measures is up to others.
 *
 * <p>The buttons are in two columns, minus and plus, and three rows for hundreds, tens and ones. They change the number
 * that the measured one is compared with, or with a screwdriver, over how many values it takes the average.
 */
public final class SensorProcess {
    public enum Mode {
        /** Just shows the number. */
        DISPLAY,
        /** Shows how much of the maximum it is. The signal grows with it. */
        PERCENT,
        GREATER, EQUAL, SMALLER,
        /** The signal is the strongest at the set number. */
        SCALE,
        /** Compare with the maximum. */
        FULL, NOT_FULL;

        private boolean hasNumber() {
            return this == GREATER || this == EQUAL || this == SMALLER || this == SCALE;
        }
    }

    public static final int CHARACTERS = 6;
    public static final int BUTTON_ROWS = 3;
    private static final int HIGHEST_SIGNAL = 15;
    private static final int PERCENT = 100;
    private static final int MOST_VALUES = Short.MAX_VALUE;
    private static final int HIGHEST_NUMBER = 0xFFFF;
    private static final int HIGHEST_DECIMAL_NUMBER = 9_999;
    private static final int[] DECIMAL_STEPS = {100, 10, 1};
    private static final int[] HEXADECIMAL_STEPS = {256, 16, 1};
    private static final List<String> FULL_TEXT = List.of("1", "0", "0", "percent");

    private Mode mode = Mode.DISPLAY;
    private boolean hexadecimal;
    private int setNumber;
    private int[] values = new int[1];
    private int index;
    private int displayed;
    private int signal;

    /** Takes a new value. @return whether the signal has changed */
    public boolean measure(long newValue, long newMaximum) {
        index = (index + 1) % values.length;
        displayed = setNumber;
        values[index] = clamp(newValue);
        int value = average();
        int maximum = clamp(newMaximum);
        int newSignal = switch (mode) {
            case DISPLAY -> {
                displayed = value;
                yield signal;
            }
            case PERCENT -> {
                displayed = maximum > 0 ? clamp((long) value * PERCENT / maximum) : 0;
                yield scale(displayed, PERCENT);
            }
            case GREATER -> signalIf(value > setNumber);
            case EQUAL -> signalIf(value == setNumber);
            case SMALLER -> signalIf(value < setNumber);
            case SCALE -> scale(value, setNumber);
            case FULL -> signalIf(value >= maximum);
            case NOT_FULL -> signalIf(value < maximum);
        };
        // The display has no more digits than this.
        displayed &= HIGHEST_NUMBER;
        if (newSignal == signal) return false;
        signal = newSignal;
        return true;
    }

    private static int clamp(long value) {
        return Math.clamp(value, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    private int average() {
        return values.length == 1 ? values[0] : (int) (Arrays.stream(values).asLongStream().sum() / values.length);
    }

    private static int signalIf(boolean isOn) {
        return isOn ? HIGHEST_SIGNAL : 0;
    }

    private static int scale(long value, long maximum) {
        if (value <= 0) return 0;
        return value >= maximum ? HIGHEST_SIGNAL : (int) (1 + value * (HIGHEST_SIGNAL - 1) / maximum);
    }

    // Settings

    /** @param row from the top. @return whether the button does anything in this mode */
    public boolean press(int row, boolean isPlus) {
        if (!mode.hasNumber()) return false;
        setNumber = Math.clamp(setNumber + step(row, isPlus), 0, hexadecimal ? HIGHEST_NUMBER : HIGHEST_DECIMAL_NUMBER);
        return true;
    }

    /** Changes over how many values it takes the average, and forgets all it has. @return how many there are now */
    public int changeAveraging(int row, boolean isPlus) {
        values = new int[Math.clamp(values.length + step(row, isPlus), 1, MOST_VALUES)];
        index = 0;
        return values.length;
    }

    private int step(int row, boolean isPlus) {
        int step = (hexadecimal ? HEXADECIMAL_STEPS : DECIMAL_STEPS)[row];
        return isPlus ? step : -step;
    }

    /** @return whether the signal has changed */
    public boolean nextMode() {
        mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
        boolean hadSignal = signal != 0;
        signal = 0;
        return hadSignal;
    }

    public void toggleHexadecimal() {
        hexadecimal = !hexadecimal;
    }

    public void reset() {
        load(new SensorSettings(Mode.DISPLAY, false, 0, 1));
        displayed = signal = 0;
    }

    public void load(SensorSettings settings) {
        mode = settings.mode();
        hexadecimal = settings.hexadecimal();
        setNumber = Math.clamp(settings.number(), 0, HIGHEST_NUMBER);
        values = new int[Math.clamp(settings.values(), 1, MOST_VALUES)];
        index = 0;
    }

    public SensorSettings settings() {
        return new SensorSettings(mode, hexadecimal, setNumber, values.length);
    }

    /** For loading what it was doing. */
    public void loadReading(int displayed, int signal, int index, int[] values) {
        this.displayed = displayed;
        this.signal = signal;
        if (values.length != this.values.length) return;
        this.values = values.clone();
        this.index = Math.floorMod(index, values.length);
    }

    public int[] values() {
        return values.clone();
    }

    public int index() {
        return index;
    }

    public int signal() {
        return signal;
    }

    public int displayed() {
        return displayed;
    }

    /**
     * What the display shows, from left to right: digits such as {@code 7} or {@code 0xf}, or names of symbols.
     *
     * @param symbol of what it measures, or an empty text if it has none
     */
    public List<String> characters(String symbol) {
        List<String> characters = new ArrayList<>();
        characters.add(switch (mode) {
            case FULL, EQUAL -> "equal";
            case NOT_FULL, SMALLER -> "smaller";
            case GREATER -> "greater";
            case SCALE -> "scale";
            case DISPLAY, PERCENT -> hexadecimal ? "hex" : digit(4);
        });
        if (isComparedWithMaximum()) characters.addAll(FULL_TEXT);
        else for (int place = 3; place >= 0; place--) characters.add(digit(place));
        characters.add(mode == Mode.PERCENT ? "percent" : symbol);
        return characters;
    }

    /** Whether the text is red. */
    public boolean isComparedWithMaximum() {
        return mode == Mode.FULL || mode == Mode.NOT_FULL;
    }

    /** Whether the last character is the symbol of what it measures, which has a colour of its own. */
    public boolean showsSymbol() {
        return mode != Mode.PERCENT;
    }

    private String digit(int place) {
        if (hexadecimal) return "0x" + Integer.toHexString(displayed >> 4 * place & 0xF);
        int digit = displayed;
        for (int i = 0; i < place; i++) digit /= 10;
        return Integer.toString(digit % 10);
    }
}
