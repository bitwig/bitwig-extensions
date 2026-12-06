package com.bitwig.extensions.controllers.oxi.e16.layer;

/**
 * Turns an encoder into a two-way trigger that fires once per turn. One turn of an encoder sends several increments
 * in short succession, only the first of them in a direction fires. The same direction fires again after a pause of
 * {@link #GESTURE_GAP} ms, the other direction at once.
 */
public class TurnGesture {

    /** Pause in ms between increments that ends a turn. */
    public static final long GESTURE_GAP = 300;

    private long lastTurnTime;
    /** Direction that already fired in the current turn, 0 if none. */
    private int firedDirection;

    /**
     * @param inc  the increment of the turn
     * @param time the time of the increment in ms
     * @return the direction to fire, 1 for right and -1 for left, 0 if the increment belongs to a turn that fired
     */
    public int turn(final int inc, final long time) {
        if (time - lastTurnTime > GESTURE_GAP) {
            firedDirection = 0;
        }
        lastTurnTime = time;
        final int direction = Integer.signum(inc);
        if (direction == 0 || direction == firedDirection) {
            return 0;
        }
        firedDirection = direction;
        return direction;
    }
}
