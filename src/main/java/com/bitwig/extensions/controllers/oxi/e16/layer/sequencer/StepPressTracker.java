package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import java.util.Arrays;
import java.util.function.LongSupplier;

/**
 * Tells a click of an encoder push button from a press that is held while turning or held too long.
 * <p>
 * Feed every press and release into {@link #isClickRelease(boolean, int)} and call {@link #isPressedTurn(int)} on
 * every turn of the same encoder.
 */
public class StepPressTracker {
    
    /**
     * Maximum time in ms between press and release to count as click.
     */
    public static final long CLICK_TIME = 300;
    
    private final LongSupplier clock;
    /**
     * Per encoder: time it was pressed, 0 if not pressed.
     */
    private final long[] pressTime;
    /**
     * Per encoder: true if it was turned while pressed.
     */
    private final boolean[] turned;
    
    public StepPressTracker(final int size) {
        this(size, System::currentTimeMillis);
    }
    
    public StepPressTracker(final int size, final LongSupplier clock) {
        this.clock = clock;
        this.pressTime = new long[size];
        this.turned = new boolean[size];
    }
    
    /**
     * Records press and release of an encoder.
     *
     * @return true on a release within {@link #CLICK_TIME} ms after the press without the encoder being turned
     */
    public boolean isClickRelease(final boolean pressed, final int index) {
        if (pressed) {
            pressTime[index] = clock.getAsLong();
            turned[index] = false;
            return false;
        }
        if (pressTime[index] == 0) {
            return false;
        }
        final boolean isClick = !turned[index] && clock.getAsLong() - pressTime[index] < CLICK_TIME;
        pressTime[index] = 0;
        return isClick;
    }
    
    /**
     * @return true if the encoder is pressed, marks it as turned so its release is no click
     */
    public boolean isPressedTurn(final int index) {
        final boolean pressed = pressTime[index] != 0;
        if (pressed) {
            turned[index] = true;
        }
        return pressed;
    }
    
    /**
     * @return the time in ms the encoder has been held, turned or not, -1 if it is not pressed
     */
    public long pressedTime(final int index) {
        return pressTime[index] == 0 ? -1 : clock.getAsLong() - pressTime[index];
    }
    
    /**
     * @return the time in ms the encoder has been held, -1 if it is not pressed or was turned while pressed. Call it
     * before {@link #isClickRelease(boolean, int)} on a release.
     */
    public long heldTime(final int index) {
        return pressTime[index] == 0 || turned[index] ? -1 : clock.getAsLong() - pressTime[index];
    }
    
    /**
     * Forgets all presses, e.g. when the releases will not be reported to the same handler.
     */
    public void clear() {
        Arrays.fill(pressTime, 0);
    }
}
