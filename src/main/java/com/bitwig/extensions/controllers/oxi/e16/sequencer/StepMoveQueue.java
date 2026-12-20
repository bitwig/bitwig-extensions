package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntUnaryOperator;
import java.util.function.LongSupplier;

/**
 * Holds back the moves of the notes of a step until the clip has reported the previous move of that step.
 * <p>
 * The clip reports a moved note with a delay. A move made before that would work with the notes as they were, or
 * with only some of the moved notes, so a note could land on one that is not known yet and replace it. The moves
 * made in the meantime are collected and made as one, when the last moved note is reported.
 * <p>
 * Pure bookkeeping: nothing here talks to the clip.
 */
class StepMoveQueue {

    /**
     * Time in ms after which a move is taken as done, in case the clip does not report a moved note.
     */
    static final long TIMEOUT_MS = 500;

    /**
     * A move collected while the step was waiting for the clip.
     */
    record QueuedMove(int index, IntUnaryOperator targetKey) {
    }

    private static final class Pending {
        private final Set<Integer> awaited;
        private List<Integer> keys;
        private IntUnaryOperator queued;
        private final long time;

        private Pending(final Set<Integer> awaited, final List<Integer> keys, final long time) {
            this.awaited = awaited;
            this.keys = keys;
            this.time = time;
        }
    }

    private final Map<Integer, Pending> pending = new HashMap<>();
    private final LongSupplier clock;

    StepMoveQueue(final LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * Collects a move if the step still waits for the clip.
     *
     * @param targetKey the new key of a note
     * @return null if the step does not wait and the move is to be made now, otherwise the keys the notes of the
     * step will have from low to high, empty if the move is dropped because a note would leave the 0-127 range
     */
    List<Integer> queue(final int index, final IntUnaryOperator targetKey) {
        final Pending move = pending.get(index);
        if (move == null) {
            return null;
        }
        if (clock.getAsLong() - move.time > TIMEOUT_MS) {
            pending.remove(index);
            return null;
        }
        final Set<Integer> keys = new TreeSet<>();
        for (final int key : move.keys) {
            final int target = targetKey.applyAsInt(key);
            if (target < 0 || target > 127) {
                return List.of();
            }
            keys.add(target);
        }
        move.keys = new ArrayList<>(keys);
        move.queued = move.queued == null ? targetKey : move.queued.andThen(targetKey);
        return move.keys;
    }

    /**
     * Registers a move that was made in the clip.
     *
     * @param awaited the cells, see {@link StepGrid#gridKey(int, int)}, the notes were moved to
     * @param keys    the keys of all notes of the step after the move, from low to high
     */
    void started(final int index, final Set<Integer> awaited, final List<Integer> keys) {
        if (!awaited.isEmpty()) {
            pending.put(index, new Pending(new HashSet<>(awaited), keys, clock.getAsLong()));
        }
    }

    /**
     * The clip reported a note in a cell.
     *
     * @param gridKey the cell, see {@link StepGrid#gridKey(int, int)}
     * @return the moves collected for the steps that do not wait any longer, to be made now
     */
    List<QueuedMove> reported(final int gridKey) {
        final List<QueuedMove> ready = new ArrayList<>();
        final Iterator<Map.Entry<Integer, Pending>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            final Map.Entry<Integer, Pending> entry = it.next();
            final Pending move = entry.getValue();
            if (move.awaited.remove(gridKey) && move.awaited.isEmpty()) {
                it.remove();
                if (move.queued != null) {
                    ready.add(new QueuedMove(entry.getKey(), move.queued));
                }
            }
        }
        return ready;
    }

    /**
     * @return true while the step waits for the clip to report its notes
     */
    boolean isWaiting(final int index) {
        final Pending move = pending.get(index);
        return move != null && clock.getAsLong() - move.time <= TIMEOUT_MS;
    }

    /**
     * Forgets all moves, the steps show other notes now.
     */
    void clear() {
        pending.clear();
    }
}
