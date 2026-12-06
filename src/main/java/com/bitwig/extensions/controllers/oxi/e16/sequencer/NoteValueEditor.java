package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.ObjIntConsumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import com.bitwig.extension.controller.api.NoteStep;
import com.bitwig.extensions.framework.values.IntValueObject;

/**
 * Edits the {@link NoteValue}s of the notes of a step, or of all steps of the page.
 * <p>
 * Most values are plain numbers quantized to increments, see {@link NoteValue}. The duration is edited in fractions
 * of a step of the current grid resolution instead. The velocity of an empty step sets the velocity of new steps.
 */
public class NoteValueEditor {
    
    /**
     * Number of duration increments per step.
     */
    private static final int DURATION_RESOLUTION = 32;
    /**
     * Number of duration increments of a coarse duration change, a quarter step.
     */
    private static final int DURATION_COARSE_INCREMENTS = DURATION_RESOLUTION / 4;
    /**
     * Maximum note duration in steps.
     */
    public static final int MAX_DURATION_STEPS = 16;
    private static final int MAX_DURATION_INCREMENTS = MAX_DURATION_STEPS * DURATION_RESOLUTION;
    
    private final StepGrid grid;
    private final DoubleSupplier gridSize;
    private final IntValueObject inputVelocity;
    /**
     * The notes the changes of all notes work on: the notes of the page, or of the whole clip.
     */
    private Supplier<List<NoteStep>> allNotes;

    /**
     * @param gridSize      length of a step in beats
     * @param inputVelocity velocity of new steps, changed by {@link #changeVelocity(int, int)} on empty steps
     */
    NoteValueEditor(final StepGrid grid, final DoubleSupplier gridSize, final IntValueObject inputVelocity) {
        this.grid = grid;
        this.gridSize = gridSize;
        this.inputVelocity = inputVelocity;
        this.allNotes = grid::allEditableNotes;
    }

    /**
     * Sets the notes the changes of all notes work on, by default the notes of the page.
     */
    void setAllNotesSource(final Supplier<List<NoteStep>> allNotes) {
        this.allNotes = allNotes;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Single step
    // ------------------------------------------------------------------------------------------------------------
    
    /**
     * @return the value of the lowest note in the step, the minimum of the value if the step has no notes
     */
    public double getNoteValue(final NoteValue noteValue, final int index) {
        final NoteStep note = grid.lowestNote(index);
        if (note == null) {
            return noteValue.getMin();
        }
        return switch (noteValue) {
            case DURATION -> Math.min(1.0, note.duration() / getMaxDuration());
            default -> noteValue.get(note);
        };
    }
    
    /**
     * @return the longest duration in beats a note can be given, 16 steps of the current grid resolution
     */
    public double getMaxDuration() {
        return MAX_DURATION_STEPS * gridSize.getAsDouble();
    }
    
    /**
     * Changes the value of all notes of the step by the given number of increments. The value of the lowest note is
     * the reference, all notes of the step end up with the same value.
     *
     * @return the new value, NaN if nothing was changed or the value is the duration
     */
    public double changeNoteValue(final NoteValue noteValue, final int index, final int inc) {
        return changeNoteValue(noteValue, index, inc, noteValue.getIncrements());
    }
    
    /**
     * Same as {@link #changeNoteValue(NoteValue, int, int)} with the given number of increments between min and max
     * of the value. The duration always uses its own increments.
     */
    public double changeNoteValue(final NoteValue noteValue, final int index, final int inc, final int resolution) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        if (notes.isEmpty() || inc == 0) {
            return Double.NaN;
        }
        if (noteValue == NoteValue.DURATION) {
            changeDuration(index, inc, true);
            return Double.NaN;
        }
        final int current = noteValue.toIncrements(notes.values().iterator().next(), resolution);
        int next = noteValue.clampIncrements(current + inc, resolution);
        if (noteValue == NoteValue.OFFSET && grid.getWindowStart() + index == 0) {
            // Nothing can move before the start of the clip
            next = Math.max((resolution + 1) / 2, next);
        }
        if (next == current) {
            return Double.NaN;
        }
        final double value = noteValue.fromIncrements(next, resolution);
        notes.values().forEach(note -> noteValue.set(note, value));
        return value;
    }
    
    /**
     * Changes the velocity of the step, a step without notes changes the velocity of new steps instead. The velocity
     * last dialed is remembered and used for the steps placed afterwards.
     *
     * @return the new velocity (1-127), -1 if nothing was changed
     */
    public int changeVelocity(final int index, final int inc) {
        if (!grid.isEditable(index) || inc == 0) {
            return -1;
        }
        final NoteValue velocity = NoteValue.VELOCITY;
        final double value;
        if (grid.editableNotes(index).isEmpty()) {
            final int resolution = velocity.getIncrements();
            final int current = (int) Math.round(inputVelocity.get() / 127.0 * resolution);
            final int next = velocity.clampIncrements(current + inc, resolution);
            if (next == current) {
                return -1;
            }
            value = velocity.fromIncrements(next, resolution);
        } else {
            value = changeNoteValue(velocity, index, inc);
            if (Double.isNaN(value)) {
                return -1;
            }
        }
        final int newVelocity = Math.max(1, (int) Math.round(value * 127));
        inputVelocity.set(newVelocity);
        return newVelocity;
    }
    
    /**
     * @return true if the step has notes and the lowest has a chance of 100% (rounded to 1%)
     */
    public boolean hasFullChance(final int index) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        return !notes.isEmpty() && NoteValue.CHANCE.get(notes.values().iterator().next()) >= 0.995;
    }

    /**
     * Sets the chance of all notes of the step to 100% if the lowest note has less (rounded to 1%), otherwise to 0%.
     *
     * @return the new chance, NaN if the step has no notes
     */
    public double toggleChance(final int index) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        if (notes.isEmpty()) {
            return Double.NaN;
        }
        final double chance = NoteValue.CHANCE.get(notes.values().iterator().next()) < 0.995 ? 1.0 : 0.0;
        notes.values().forEach(note -> NoteValue.CHANCE.set(note, chance));
        return chance;
    }
    
    /**
     * Changes the duration of all notes of the slot, from one increment up to {@link #getMaxDuration()}. The
     * duration of the lowest note is the reference, longer notes count as the maximum.
     *
     * @param fine true to change in 1/32 step increments, false in quarter steps, a duration between quarter steps
     *             first snaps to the next quarter step in the direction of the change, a duration below a quarter
     *             step can't be lowered coarsely
     * @return the new duration in steps, -1 if nothing was changed
     */
    public double changeDuration(final int index, final int inc, final boolean fine) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        if (notes.isEmpty() || inc == 0) {
            return -1;
        }
        final double unit = durationUnit();
        final int current = Math.max(1,
            Math.min(MAX_DURATION_INCREMENTS, (int) Math.round(notes.values().iterator().next().duration() / unit)));
        final int next;
        if (fine) {
            next = Math.max(1, Math.min(MAX_DURATION_INCREMENTS, current + inc));
        } else {
            final int coarse = DURATION_COARSE_INCREMENTS;
            final int snapped = inc > 0 ? Math.floorDiv(current, coarse) : Math.ceilDiv(current, coarse);
            next = Math.max(Math.min(coarse, current), Math.min(MAX_DURATION_INCREMENTS, (snapped + inc) * coarse));
        }
        if (next == current) {
            return -1;
        }
        notes.values().forEach(note -> note.setDuration(next * unit));
        return (double) next / DURATION_RESOLUTION;
    }
    
    /**
     * Sets the duration of all notes of the slot to one step of the grid resolution.
     *
     * @return true if the slot has notes
     */
    public boolean resetDuration(final int index) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        if (notes.isEmpty()) {
            return false;
        }
        final double step = gridSize.getAsDouble();
        notes.values().forEach(note -> note.setDuration(step));
        return true;
    }
    
    /**
     * @return true if the slot has notes and all of them are one step of the grid resolution long
     */
    public boolean hasGridDuration(final int index) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        final double step = gridSize.getAsDouble();
        return !notes.isEmpty()
            && notes.values().stream().allMatch(note -> Math.abs(note.duration() - step) < durationUnit() / 2);
    }

    /**
     * @return length in beats of one duration increment
     */
    private double durationUnit() {
        return gridSize.getAsDouble() / DURATION_RESOLUTION;
    }
    
    /**
     * @return true if the step has notes and all of them have the default of the value
     */
    public boolean hasDefaultValue(final NoteValue noteValue, final int index) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        return !notes.isEmpty() && notes.values().stream().allMatch(noteValue::isDefault);
    }

    /**
     * Sets the value of all notes of the step to its default.
     *
     * @return the default, NaN if the step has no notes or the value has no default
     */
    public double resetNoteValue(final NoteValue noteValue, final int index) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        if (notes.isEmpty() || !noteValue.hasDefault()) {
            return Double.NaN;
        }
        notes.values().forEach(note -> noteValue.set(note, noteValue.getDefault()));
        return noteValue.getDefault();
    }
    
    // ------------------------------------------------------------------------------------------------------------
    // Offset
    // ------------------------------------------------------------------------------------------------------------
    
    /**
     * @return true if the slot has notes and one of them is not on the grid position
     */
    public boolean hasOffset(final int index) {
        final int onGrid = (NoteValue.OFFSET.getIncrements() + 1) / 2;
        return grid.editableNotes(index).values().stream()
            .anyMatch(note -> NoteValue.OFFSET.toIncrements(note) != onGrid);
    }

    /**
     * Moves all notes of the slot to the grid position.
     *
     * @return true if the slot has notes
     */
    public boolean resetOffset(final int index) {
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        notes.values().forEach(note -> note.setOffset(0));
        return !notes.isEmpty();
    }
    
    // ------------------------------------------------------------------------------------------------------------
    // All steps of the page
    // ------------------------------------------------------------------------------------------------------------
    
    /**
     * Changes the duration of every note of the page in quarter steps of the grid resolution, in a lane only the
     * notes of the lane exist in the slots. The notes keep their differences, apart from the limits of one quarter
     * step and {@link #getMaxDuration()}.
     *
     * @return the shortest and the longest new duration in steps, null if nothing was changed
     */
    public double[] changeAllDurations(final int inc) {
        return changeAllDurations(inc, false);
    }

    /**
     * Changes the duration of every note like {@link #changeAllDurations(int)}.
     *
     * @param fine true to change in 1/32 step increments down to one increment, false in quarter steps
     * @return the shortest and the longest new duration in steps, null if nothing was changed
     */
    public double[] changeAllDurations(final int inc, final boolean fine) {
        final double unit = durationUnit();
        final int coarse = fine ? 1 : DURATION_COARSE_INCREMENTS;
        return changeAll( //
            note -> Math.max(1, (int) Math.round(note.duration() / unit)),
            current -> Math.max(Math.min(coarse, current), Math.min(MAX_DURATION_INCREMENTS, current + inc * coarse)),
            (note, next) -> note.setDuration(next * unit), //
            (note, current, next) -> (double) next / DURATION_RESOLUTION);
    }
    
    /**
     * Changes the chance of every note of the page by the given number of increments, in a lane only the notes of
     * the lane exist in the slots. The notes keep their differences, apart from the limits of 0% and 100%.
     *
     * @return the lowest and the highest new chance, null if nothing was changed
     */
    public double[] changeAllChances(final int inc) {
        final NoteValue chance = NoteValue.CHANCE;
        final int resolution = chance.getIncrements();
        return changeAll( //
            note -> chance.toIncrements(note, resolution),
            current -> chance.clampIncrements(current + inc, resolution),
            (note, next) -> chance.set(note, chance.fromIncrements(next, resolution)),
            (note, current, next) -> next == current ? chance.get(note) : chance.fromIncrements(next, resolution));
    }
    
    /**
     * Changes a velocity like value (velocity, release velocity, velocity spread) of all notes of the page.
     *
     * @return the lowest and the highest new value as fraction, null if nothing was changed
     */
    public double[] changeAllValues(final NoteValue noteValue, final int inc) {
        final int resolution = noteValue.getIncrements();
        return changeAll( //
            note -> noteValue.toIncrements(note, resolution),
            current -> noteValue.clampIncrements(current + inc, resolution),
            (note, next) -> noteValue.set(note, noteValue.fromIncrements(next, resolution)),
            (note, current, next) -> next == current
                ? noteValue.get(note)
                : noteValue.fromIncrements(next, resolution));
    }
    
    /**
     * Changes the repeat value, see {@link NoteSettings#repeatValue}, of every note of the page or the clip, in a
     * lane only the notes of the lane. The notes keep their differences, apart from the limits.
     *
     * @param fast true to change by {@link NoteSettings#REPEAT_FAST_STEP} per increment
     * @return the lowest and the highest new repeat value, null if nothing was changed
     */
    public double[] changeAllRepeatValues(final int inc, final boolean fast) {
        return changeAll( //
            NoteSettings::repeatValue, //
            current -> NoteSettings.stepRepeatValue(current, inc, fast), //
            NoteSettings::setRepeatValue, //
            (note, current, next) -> next);
    }

    /**
     * The value of a note after a change, as reported in the range of {@link #changeAll}.
     */
    @FunctionalInterface
    private interface ResultValue {
        double of(NoteStep note, int current, int next);
    }
    
    /**
     * Changes a value of every note of the page in increments.
     *
     * @param toIncrements the current value of a note in increments
     * @param step         the new value in increments for the current one
     * @param apply        sets the new value in increments on a note, only called if it differs
     * @param result       the value of a note after the change, for the reported range
     * @return the lowest and the highest result value, null if no note was changed
     */
    private double[] changeAll(final ToIntFunction<NoteStep> toIncrements, final IntUnaryOperator step,
        final ObjIntConsumer<NoteStep> apply, final ResultValue result) {
        double lowest = Double.MAX_VALUE;
        double highest = -Double.MAX_VALUE;
        boolean changed = false;
        for (final NoteStep note : allNotes.get()) {
            final int current = toIncrements.applyAsInt(note);
            final int next = step.applyAsInt(current);
            final double value = result.of(note, current, next);
            if (next != current) {
                apply.accept(note, next);
                changed = true;
            }
            lowest = Math.min(lowest, value);
            highest = Math.max(highest, value);
        }
        return changed ? new double[] {lowest, highest} : null;
    }
}
