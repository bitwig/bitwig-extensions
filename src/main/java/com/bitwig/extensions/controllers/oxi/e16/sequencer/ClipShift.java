package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Plans the moves that shift the notes of a clip by steps, a note that leaves the loop comes back at its other end.
 * <p>
 * Bitwig cuts or replaces a note when another one of the same key is put on top of it, so a note only moves to where
 * no other note is at that moment. If that is not possible, as with a note on every step, the notes that wrap around
 * wait behind all other notes of their key until their place is free.
 * <p>
 * Pure bookkeeping: nothing here talks to the clip.
 */
final class ClipShift {

    /** Shortest length of a note in steps that is left when it is cut at the start of the clip. */
    static final double MIN_DURATION = 1.0 / 32;
    private static final double EPSILON = 1e-6;

    /**
     * A note, offset and duration in steps.
     */
    record Note(int x, int key, double offset, double duration) {
    }

    /**
     * A new length and offset for a note, both in steps, to be set before the moves.
     */
    record Trim(int x, int key, double offset, double duration) {
    }

    record Move(int x, int key, int dx) {
    }

    /**
     * @param trims   the notes to cut first: those that would reach into the next note of their key at the new
     *                position, and those that would start before the clip
     * @param moves   the moves in the order to make them
     * @param awaited the cells, see {@link StepGrid#gridKey(int, int)}, that held no note before and hold one after.
     *                The clip may not report a cell that holds a note before and after.
     * @param vacated the cells that held a note before and hold none after
     */
    record Plan(List<Trim> trims, List<Move> moves, Set<Integer> awaited, Set<Integer> vacated) {
    }

    /** A note on its way. */
    private static final class Item {
        private final int key;
        private final int target;
        private final boolean wraps;
        private final double offset;
        private double duration;
        private int x;
        private boolean parked;

        private Item(final int key, final int x, final int target, final boolean wraps, final double offset,
            final double duration) {
            this.key = key;
            this.x = x;
            this.target = target;
            this.wraps = wraps;
            this.offset = offset;
            this.duration = duration;
        }

        /**
         * Two notes must not share a cell either, even if a short one ends before the other starts: the moves address
         * the notes by their cell.
         */
        private boolean overlapsAt(final int position, final Item other) {
            return position == other.x || position + offset < other.x + other.offset + other.duration - EPSILON
                && other.x + other.offset < position + offset + duration - EPSILON;
        }
    }

    private ClipShift() {
    }

    /**
     * @param notes       the notes to shift, all inside the loop
     * @param fixed       the notes behind the loop, they stay
     * @param inc         the number of steps, negative to shift to the left
     * @param loopSteps   length of the loop in steps
     * @param windowSteps number of steps the clip window reaches
     * @return the plan, without moves if there is nothing to shift, null if there is no room to make the moves
     */
    static Plan plan(final Collection<Note> notes, final Collection<Note> fixed, final int inc, final int loopSteps,
        final int windowSteps) {
        final Plan plan = new Plan(new ArrayList<>(), new ArrayList<>(), new HashSet<>(), new HashSet<>());
        final int shift = loopSteps > 0 ? inc % loopSteps : 0;
        if (shift == 0) {
            return plan;
        }
        final Map<Integer, List<Note>> rows = new TreeMap<>();
        for (final Note note : notes) {
            rows.computeIfAbsent(note.key(), key -> new ArrayList<>()).add(note);
        }
        for (final Map.Entry<Integer, List<Note>> row : rows.entrySet()) {
            final List<Item> staying = new ArrayList<>();
            for (final Note note : fixed) {
                if (note.key() == row.getKey()) {
                    staying.add(
                        new Item(note.key(), note.x(), note.x(), false, note.offset(), note.duration()));
                }
            }
            if (!planRow(row.getValue(), staying, shift, loopSteps, windowSteps, plan)) {
                return null;
            }
        }
        final Set<Integer> sources = new HashSet<>();
        for (final Note note : notes) {
            sources.add(StepGrid.gridKey(note.x(), note.key()));
            plan.awaited().add(StepGrid.gridKey(Math.floorMod(note.x() + shift, loopSteps), note.key()));
        }
        plan.vacated().addAll(sources);
        plan.vacated().removeAll(plan.awaited());
        plan.awaited().removeAll(sources);
        return plan;
    }

    private static boolean planRow(final List<Note> notes, final List<Item> staying, final int shift,
        final int loopSteps, final int windowSteps, final Plan plan) {
        final List<Item> items = new ArrayList<>();
        for (final Note note : notes) {
            final int target = Math.floorMod(note.x() + shift, loopSteps);
            // Nothing can start before the clip, the part that would is cut
            final boolean cut = target == 0 && note.offset() < 0;
            items.add(new Item(note.key(), note.x(), target, target != note.x() + shift, cut ? 0 : note.offset(),
                cut ? Math.max(MIN_DURATION, note.duration() + note.offset()) : note.duration()));
        }
        limitDurations(items, staying);
        for (int i = 0; i < items.size(); i++) {
            final Note note = notes.get(i);
            final Item item = items.get(i);
            if (item.offset != note.offset() || item.duration != note.duration()) {
                plan.trims().add(new Trim(note.x(), note.key(), item.offset, item.duration));
            }
        }

        // The leading notes first, they make room for the following ones
        final Comparator<Item> order = Comparator.comparingInt(item -> item.x);
        final List<Item> pending = new ArrayList<>(items);
        pending.sort(shift > 0 ? order.reversed() : order);
        final List<Item> all = new ArrayList<>(items);
        all.addAll(staying);
        int parking = parkingStart(all);
        while (!pending.isEmpty()) {
            final boolean moved = pending.removeIf(item -> {
                if (!isFree(item, all)) {
                    return false;
                }
                move(item, item.target, plan);
                return true;
            });
            if (moved) {
                continue;
            }
            final Item blocking =
                pending.stream().filter(item -> item.wraps && !item.parked).findFirst().orElse(null);
            if (blocking == null) {
                // Only if notes of the clip were on top of each other before
                pending.forEach(item -> move(item, item.target, plan));
                return true;
            }
            if (parking >= windowSteps) {
                return false;
            }
            move(blocking, parking, plan);
            blocking.parked = true;
            parking += (int) Math.ceil(blocking.duration) + 1;
        }
        return true;
    }

    /**
     * Cuts the notes that would reach into the next one at their new position, e.g. a note that was held over the end
     * of the loop and is now followed by the first notes.
     */
    private static void limitDurations(final List<Item> items, final List<Item> staying) {
        final List<Item> result = new ArrayList<>(items);
        result.addAll(staying);
        result.sort(Comparator.comparingInt(item -> item.target));
        for (int i = 0; i < result.size() - 1; i++) {
            final Item item = result.get(i);
            final Item next = result.get(i + 1);
            final double room = next.target + next.offset - item.target - item.offset;
            if (item.target < next.target && item.duration > room + EPSILON && items.contains(item)) {
                item.duration = room;
            }
        }
    }

    /**
     * @return the first step behind all notes, before and after the shift
     */
    private static int parkingStart(final List<Item> items) {
        double end = 0;
        for (final Item item : items) {
            end = Math.max(end, Math.max(item.x, item.target) + item.offset + item.duration);
        }
        return (int) Math.ceil(end) + 1;
    }

    private static boolean isFree(final Item item, final List<Item> all) {
        return all.stream().noneMatch(other -> other != item && item.overlapsAt(item.target, other));
    }

    private static void move(final Item item, final int to, final Plan plan) {
        plan.moves().add(new Move(item.x, item.key, to - item.x));
        item.x = to;
    }
}
