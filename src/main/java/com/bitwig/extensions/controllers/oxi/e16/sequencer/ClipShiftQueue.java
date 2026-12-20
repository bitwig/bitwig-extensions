package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.HashSet;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * Holds back the shifts of the clip until it has reported the notes of the previous one, see {@link StepMoveQueue} for
 * the reason. The steps dialed in the meantime add up and are made as one shift.
 * <p>
 * Pure bookkeeping: nothing here talks to the clip.
 */
class ClipShiftQueue {

    private final Set<Integer> awaited = new HashSet<>();
    private final LongSupplier clock;
    private long startTime;
    private int queued;

    ClipShiftQueue(final LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * @return true while the clip has not reported all notes of the last shift
     */
    boolean isWaiting() {
        if (!awaited.isEmpty() && clock.getAsLong() - startTime > StepMoveQueue.TIMEOUT_MS) {
            clear();
        }
        return !awaited.isEmpty();
    }

    /**
     * Collects steps while {@link #isWaiting()}.
     */
    void queue(final int inc) {
        queued += inc;
    }

    /**
     * Registers a shift that was made in the clip.
     *
     * @param cells the cells, see {@link StepGrid#gridKey(int, int)}, the clip will report a note in
     */
    void started(final Set<Integer> cells) {
        clear();
        awaited.addAll(cells);
        startTime = clock.getAsLong();
    }

    /**
     * The clip reported a note in a cell.
     *
     * @return the steps to shift now, 0 if there are none or the clip still has notes to report
     */
    int reported(final int cell) {
        if (!awaited.remove(cell) || !awaited.isEmpty()) {
            return 0;
        }
        final int steps = queued;
        queued = 0;
        return steps;
    }

    /**
     * Forgets the shift and the collected steps, the clip shows other notes now.
     */
    void clear() {
        awaited.clear();
        queued = 0;
    }
}
