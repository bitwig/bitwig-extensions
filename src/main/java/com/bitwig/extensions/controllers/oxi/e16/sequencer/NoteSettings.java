package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.Function;

import com.bitwig.extension.controller.api.NoteOccurrence;
import com.bitwig.extension.controller.api.NoteStep;

/**
 * The per step note settings repeats, recurrence and occurrence.
 * <p>
 * All settings follow the same pattern: the lowest note of the step is the reference that is read, a change is
 * written to all notes of the step. Only steps inside the clip loop can be read and changed, a step without notes
 * reads as the empty value (0 or null).
 */
public class NoteSettings {
    
    /**
     * Limit of the repeat value of Bitwig in both directions, see {@link #repeatValue(NoteStep)}.
     */
    public static final int MAX_REPEAT_VALUE = 127;
    /**
     * Change of the repeat value per increment while the encoder is pressed.
     */
    public static final int REPEAT_FAST_STEP = 8;
/**
     * Maximum number of loop passes of a recurrence cycle.
     */
    public static final int MAX_RECURRENCE_LENGTH = 8;
    
    private final StepGrid grid;
    
    NoteSettings(final StepGrid grid) {
        this.grid = grid;
    }
    
    /**
     * @return the value read from the lowest note of the step, the empty value if the step has no editable notes
     */
    private <T> T readLowest(final int index, final Function<NoteStep, T> getter, final T empty) {
        final NoteStep note = grid.lowestEditableNote(index);
        return note == null ? empty : getter.apply(note);
    }
    
    private void applyToStep(final int index, final Consumer<NoteStep> setter) {
        grid.editableNotes(index).values().forEach(setter);
    }
    
    // ------------------------------------------------------------------------------------------------------------
    // Repeats
    // ------------------------------------------------------------------------------------------------------------
    
    /**
     * Repeats of the notes as the repeat value of Bitwig, see {@link #repeatValue(NoteStep)}.
     *
     * @return the repeat value of the lowest note of the step, 0 if the step has no notes or no repeats
     */
    public int getRepeatValue(final int index) {
        return readLowest(index, NoteSettings::repeatValue, 0);
    }

    /**
     * Changes the repeat value of all notes of the step, from -{@link #MAX_REPEAT_VALUE} (rates) to
     * {@link #MAX_REPEAT_VALUE} (divisions), the lowest note is the reference.
     *
     * @param fast true to change by {@link #REPEAT_FAST_STEP} per increment
     * @return the new value, empty if the step has no notes or nothing was changed
     */
    public OptionalInt changeRepeatValue(final int index, final int inc, final boolean fast) {
        if (grid.lowestEditableNote(index) == null) {
            return OptionalInt.empty();
        }
        final int value = getRepeatValue(index);
        final int next = stepRepeatValue(value, inc, fast);
        if (next == value) {
            return OptionalInt.empty();
        }
        applyToStep(index, note -> setRepeatValue(note, next));
        return OptionalInt.of(next);
    }

    /**
     * Turns the repeats of all notes of the step off.
     *
     * @return true if the step has notes
     */
    public boolean resetRepeats(final int index) {
        if (grid.lowestEditableNote(index) == null) {
            return false;
        }
        applyToStep(index, note -> setRepeatValue(note, 0));
        return true;
    }

    /**
     * @return the value after a change by the given increments, within the limits
     */
    static int stepRepeatValue(final int value, final int inc, final boolean fast) {
        final int next = value + inc * (fast ? REPEAT_FAST_STEP : 1);
        return Math.max(-MAX_REPEAT_VALUE, Math.min(MAX_REPEAT_VALUE, next));
    }

    /**
     * The repeat value of Bitwig: a positive value is the number of hits after the first one, so the note plays
     * value + 1 times. A negative value is a rate, the note repeats every 1/(|value| + 1), -1 is 1/2.
     *
     * @return the repeat value, 0 if repeats are disabled
     */
    public static int repeatValue(final NoteStep note) {
        return note.isRepeatEnabled() ? note.repeatCount() : 0;
    }

    /**
     * Sets the repeat value, see {@link #repeatValue(NoteStep)}, 0 disables repeats.
     */
    static void setRepeatValue(final NoteStep note, final int value) {
        if (value != 0) {
            note.setRepeatCount(value);
        }
        note.setIsRepeatEnabled(value != 0);
    }

    /**
     * @return the repeat value as text: "3x" for the hits, "1/4" for a rate, "1x" without repeats
     */
    public static String repeatText(final int value) {
        return value < 0 ? "1/%d".formatted(1 - value) : "%dx".formatted(value + 1);
    }

    // ------------------------------------------------------------------------------------------------------------
    // Recurrence
    // ------------------------------------------------------------------------------------------------------------
    
    /**
     * Recurrence of the note steps: over a cycle of 1 to {@link #MAX_RECURRENCE_LENGTH} loop passes, a note only
     * plays in the passes whose bit is set in the mask. A note with recurrence disabled counts as a cycle of one pass
     * in which it plays.
     *
     * @return the recurrence length of the lowest note of the step, 0 if the step has no notes
     */
    public int getRecurrenceLength(final int index) {
        return readLowest(index, NoteSettings::recurrenceLength, 0);
    }
    
    /**
     * @return the recurrence mask of the lowest note of the step limited to its length, 0 if the step has no notes
     */
    public int getRecurrenceMask(final int index) {
        return readLowest(index,
            note -> note.isRecurrenceEnabled() ? note.recurrenceMask() & fullMask(recurrenceLength(note)) : 1, 0);
    }
    
    /**
     * Changes the recurrence length of all notes of the step, from 1 to {@link #MAX_RECURRENCE_LENGTH}. The lowest
     * note is the reference, all notes of the step end up with its mask. A note with recurrence disabled plays in
     * all passes of the new length.
     *
     * @return the new length, -1 if nothing was changed
     */
    public int changeRecurrenceLength(final int index, final int inc) {
        final int length = getRecurrenceLength(index);
        final int next = Math.max(1, Math.min(MAX_RECURRENCE_LENGTH, length + inc));
        if (length == 0 || next == length) {
            return -1;
        }
        final int mask = readLowest(index,
            note -> note.isRecurrenceEnabled() ? note.recurrenceMask() : fullMask(MAX_RECURRENCE_LENGTH), 0);
        setRecurrence(index, next, mask);
        return next;
    }
    
    /**
     * Steps through the possible masks of the current recurrence length of the step.
     *
     * @return the new mask, -1 if nothing was changed
     */
    public int changeRecurrenceMask(final int index, final int inc) {
        final int length = getRecurrenceLength(index);
        final int mask = getRecurrenceMask(index);
        final int next = Math.max(0, Math.min(fullMask(length), mask + inc));
        if (length == 0 || next == mask) {
            return -1;
        }
        setRecurrence(index, length, next);
        return next;
    }
    
    /**
     * Toggles the mask bit of the given loop pass of all notes of the step. A slot beyond the recurrence length
     * extends the length up to it, the slot is set and the slots in between are not.
     *
     * @return the new mask, -1 if nothing was changed
     */
    public int toggleRecurrenceSlot(final int index, final int slot) {
        final int length = getRecurrenceLength(index);
        if (length == 0 || slot < 0 || slot >= MAX_RECURRENCE_LENGTH) {
            return -1;
        }
        final int mask = getRecurrenceMask(index) ^ (1 << slot);
        setRecurrence(index, Math.max(length, slot + 1), mask);
        return mask;
    }
    
    /**
     * Turns the recurrence of all notes of the step off, they play in every loop pass.
     *
     * @return true if the step has notes
     */
    public boolean resetRecurrence(final int index) {
        if (getRecurrenceLength(index) == 0) {
            return false;
        }
        applyToStep(index, note -> {
            note.setIsRecurrenceEnabled(false);
            note.setRecurrence(1, 1);
        });
        return true;
    }

    private void setRecurrence(final int index, final int length, final int mask) {
        applyToStep(index, note -> {
            note.setIsRecurrenceEnabled(true);
            note.setRecurrence(length, mask);
        });
    }
    
    private static int recurrenceLength(final NoteStep note) {
        return note.isRecurrenceEnabled() ? Math.max(1, Math.min(MAX_RECURRENCE_LENGTH, note.recurrenceLength())) : 1;
    }
    
    private static int fullMask(final int length) {
        return (1 << length) - 1;
    }
    
    // ------------------------------------------------------------------------------------------------------------
    // Occurrence
    // ------------------------------------------------------------------------------------------------------------
    
    /**
     * @return the occurrence condition of the lowest note of the step, null if the step has no notes
     */
    public NoteOccurrence getOccurrence(final int index) {
        return readLowest(index, note -> note.isOccurrenceEnabled() ? note.occurrence() : NoteOccurrence.ALWAYS, null);
    }
    
    /**
     * Steps through the occurrence conditions of all notes of the step, the lowest note is the reference.
     *
     * @return the new occurrence, null if nothing was changed
     */
    public NoteOccurrence changeOccurrence(final int index, final int inc) {
        final NoteOccurrence current = getOccurrence(index);
        if (current == null || inc == 0) {
            return null;
        }
        final NoteOccurrence[] values = NoteOccurrence.values();
        final NoteOccurrence next = values[Math.max(0, Math.min(values.length - 1, current.ordinal() + inc))];
        if (next == current) {
            return null;
        }
        setOccurrence(index, next);
        return next;
    }
    
    /**
     * Sets the occurrence of all notes of the step back to always.
     *
     * @return true if the occurrence was changed
     */
    public boolean resetOccurrence(final int index) {
        final NoteOccurrence current = getOccurrence(index);
        if (current == null || current == NoteOccurrence.ALWAYS) {
            return false;
        }
        setOccurrence(index, NoteOccurrence.ALWAYS);
        return true;
    }
    
    /**
     * @return the setting of a recurrence for a new note
     */
    public static Consumer<NoteStep> recurrenceFor(final int length, final int mask) {
        return note -> {
            note.setIsRecurrenceEnabled(true);
            note.setRecurrence(length, mask);
        };
    }

    /**
     * @return the setting of an occurrence condition for a new note
     */
    public static Consumer<NoteStep> occurrenceFor(final NoteOccurrence occurrence) {
        return note -> {
            note.setIsOccurrenceEnabled(occurrence != NoteOccurrence.ALWAYS);
            note.setOccurrence(occurrence);
        };
    }

    private void setOccurrence(final int index, final NoteOccurrence occurrence) {
        applyToStep(index, note -> {
            note.setIsOccurrenceEnabled(occurrence != NoteOccurrence.ALWAYS);
            note.setOccurrence(occurrence);
        });
    }
}
