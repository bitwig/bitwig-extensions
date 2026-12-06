package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntUnaryOperator;

/**
 * Plans the moves of the notes of one window step to new keys.
 * <p>
 * The leading notes move first, so that a note never lands on one that has not moved yet: the notes going up from
 * the highest, then the notes going down from the lowest. If two notes end up on the same key only one is kept.
 */
final class ColumnMoves {

    /**
     * @param clear true to remove the note instead of moving it, another note took its target
     */
    record Move(int key, int target, boolean clear) {
    }

    /**
     * @param moves   the moves in the order to make them
     * @param awaited the target keys the clip reports a note for. A key a note leaves and another one moves to holds
     *                a note before and after, so the clip may not report it, it is not part of these.
     * @param newKeys the keys of all notes after the moves, from low to high
     */
    record Plan(List<Move> moves, Set<Integer> awaited, List<Integer> newKeys) {
    }

    private ColumnMoves() {
    }

    /**
     * @param keys      the keys of the notes
     * @param targetKey the new key of a note, has to keep the order of the keys
     * @return the plan, with no moves if no note changes its key
     */
    static Plan plan(final Collection<Integer> keys, final IntUnaryOperator targetKey) {
        final List<Integer> sorted = new ArrayList<>(new TreeSet<>(keys));
        final Map<Integer, Integer> targets = new HashMap<>();
        for (final int key : sorted) {
            targets.put(key, targetKey.applyAsInt(key));
        }
        final List<Integer> order = new ArrayList<>();
        final Set<Integer> occupied = new HashSet<>();
        for (int i = sorted.size() - 1; i >= 0; i--) {
            final int key = sorted.get(i);
            if (targets.get(key) > key) {
                order.add(key);
            } else if (targets.get(key) == key) {
                occupied.add(key);
            }
        }
        for (final int key : sorted) {
            if (targets.get(key) < key) {
                order.add(key);
            }
        }
        final Set<Integer> sources = new HashSet<>(order);
        final List<Move> moves = new ArrayList<>();
        final Set<Integer> awaited = new HashSet<>();
        for (final int key : order) {
            final int target = targets.get(key);
            final boolean free = occupied.add(target);
            moves.add(new Move(key, target, !free));
            if (free && !sources.contains(target)) {
                awaited.add(target);
            }
        }
        return new Plan(moves, awaited, new ArrayList<>(new TreeSet<>(targets.values())));
    }
}
