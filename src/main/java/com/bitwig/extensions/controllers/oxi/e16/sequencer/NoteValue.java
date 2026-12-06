package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.function.BiConsumer;
import java.util.function.ToDoubleFunction;

import com.bitwig.extension.controller.api.NoteStep;

/**
 * A value of a note step that can be edited with an encoder, quantized to a number of increments between min and
 * max.
 */
public enum NoteValue {
    /**
     * Position relative to the grid position as fraction of the step size, from -1/2 to 15/32 in 1/32 increments.
     * The API only accepts values from -1/2 up to below 1/2.
     */
    OFFSET(-0.5, 15.0 / 32, 31, 0, NoteStep::offset, NoteStep::setOffset),
    /** Probability, 5% increments. Notes without chance enabled count as 1. */
    CHANCE(0, 1, 20, 1, note -> note.isChanceEnabled() ? note.chance() : 1.0, (note, chance) -> {
        note.setIsChanceEnabled(true);
        note.setChance(chance);
    }),
    /**
     * Length of the note as fraction of the maximum length, which depends on the grid resolution.
     * {@link NoteValueEditor} handles this value itself.
     */
    DURATION(0, 1, 64, Double.NaN, NoteStep::duration, NoteStep::setDuration),
    VELOCITY(0, 1, 64, Double.NaN, NoteStep::velocity, NoteStep::setVelocity),
    TIMBRE(-1, 1, 64, 0, NoteStep::timbre, NoteStep::setTimbre),
    PRESSURE(0, 1, 64, 0, NoteStep::pressure, NoteStep::setPressure),
    RELEASE_VELOCITY(0, 1, 64, 0.5, NoteStep::releaseVelocity, NoteStep::setReleaseVelocity),
    /** Random variation of the velocity of a note. */
    VELOCITY_SPREAD(0, 1, 64, 0, NoteStep::velocitySpread, NoteStep::setVelocitySpread),
    /** Timing curve of the repeats of a note. */
    REPEAT_CURVE(-1, 1, 64, 0, NoteStep::repeatCurve, NoteStep::setRepeatCurve),
    /** Velocity change towards the last repeat of a note. */
    REPEAT_VELOCITY(-1, 1, 64, 0, NoteStep::repeatVelocityEnd, NoteStep::setRepeatVelocityEnd),
    /** Curve of the velocity change over the repeats of a note. */
    REPEAT_VELOCITY_CURVE(-1, 1, 64, 0, NoteStep::repeatVelocityCurve, NoteStep::setRepeatVelocityCurve);

    private final double min;
    private final double max;
    private final int increments;
    /** Value a click resets the notes to, NaN if the value has none. */
    private final double defaultValue;
    private final ToDoubleFunction<NoteStep> getter;
    private final BiConsumer<NoteStep, Double> setter;

    NoteValue(final double min, final double max, final int increments, final double defaultValue,
        final ToDoubleFunction<NoteStep> getter, final BiConsumer<NoteStep, Double> setter) {
        this.min = min;
        this.max = max;
        this.increments = increments;
        this.defaultValue = defaultValue;
        this.getter = getter;
        this.setter = setter;
    }

    public double getMin() {
        return min;
    }

    public double getMax() {
        return max;
    }

    /**
     * @return true if the value has a default a click resets the notes to, not the duration and the velocity
     */
    public boolean hasDefault() {
        return !Double.isNaN(defaultValue);
    }

    /**
     * @return the value a click resets the notes to, NaN if the value has none
     */
    public double getDefault() {
        return defaultValue;
    }

    /**
     * @return true if the value of the note is the default, rounded to the increments
     */
    boolean isDefault(final NoteStep note) {
        return hasDefault()
            && toIncrements(note) == (int) Math.round((defaultValue - min) / (max - min) * increments);
    }

    /**
     * @return the default number of increments between min and max
     */
    public int getIncrements() {
        return increments;
    }

    /**
     * @return the value of the note as the number of increments from min
     */
    int toIncrements(final NoteStep note) {
        return toIncrements(note, increments);
    }

    /**
     * @return the value of the note as the number of increments from min, with the given number of increments
     * between min and max
     */
    int toIncrements(final NoteStep note, final int resolution) {
        return (int) Math.round((getter.applyAsDouble(note) - min) / (max - min) * resolution);
    }

    double get(final NoteStep note) {
        return getter.applyAsDouble(note);
    }

    /**
     * @return the value for the number of increments from min, limited to the range
     */
    double fromIncrements(final int value) {
        return fromIncrements(value, increments);
    }

    double fromIncrements(final int value, final int resolution) {
        return min + Math.max(0, Math.min(resolution, value)) * (max - min) / resolution;
    }

    int clampIncrements(final int value) {
        return clampIncrements(value, increments);
    }

    int clampIncrements(final int value, final int resolution) {
        return Math.max(0, Math.min(resolution, value));
    }

    void set(final NoteStep note, final double value) {
        setter.accept(note, value);
    }
}
