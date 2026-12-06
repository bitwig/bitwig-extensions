package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import com.bitwig.extension.controller.api.NoteOccurrence;
import com.bitwig.extension.controller.api.NoteStep;

/**
 * All properties of a note, so that a copy keeps every operator of the original.
 */
record NoteProperties(double velocity, double releaseVelocity, double velocitySpread, double duration,
                     double offset, double pan, double timbre, double pressure, double gain,
                     double transpose, boolean chanceEnabled, double chance, boolean occurrenceEnabled,
                     NoteOccurrence occurrence, boolean recurrenceEnabled, int recurrenceLength,
                     int recurrenceMask, boolean repeatEnabled, int repeatCount, double repeatCurve,
                     double repeatVelocityEnd, double repeatVelocityCurve, boolean muted) {
    static NoteProperties of(final NoteStep n) {
        return new NoteProperties(n.velocity(), n.releaseVelocity(), n.velocitySpread(), n.duration(), n.offset(),
            n.pan(), n.timbre(), n.pressure(), n.gain(), n.transpose(), n.isChanceEnabled(), n.chance(),
            n.isOccurrenceEnabled(), n.occurrence(), n.isRecurrenceEnabled(), n.recurrenceLength(),
            n.recurrenceMask(), n.isRepeatEnabled(), n.repeatCount(), n.repeatCurve(), n.repeatVelocityEnd(),
            n.repeatVelocityCurve(), n.isMuted());
    }
    
    void applyTo(final NoteStep n) {
        n.setVelocity(velocity);
        n.setReleaseVelocity(releaseVelocity);
        n.setVelocitySpread(velocitySpread);
        n.setDuration(duration);
        n.setOffset(offset);
        n.setPan(pan);
        n.setTimbre(timbre);
        n.setPressure(pressure);
        n.setGain(gain);
        n.setTranspose(transpose);
        n.setChance(chance);
        n.setIsChanceEnabled(chanceEnabled);
        n.setOccurrence(occurrence);
        n.setIsOccurrenceEnabled(occurrenceEnabled);
        if (recurrenceLength > 0) {
            n.setRecurrence(recurrenceLength, recurrenceMask);
        }
        n.setIsRecurrenceEnabled(recurrenceEnabled);
        n.setRepeatCount(repeatCount);
        n.setRepeatCurve(repeatCurve);
        n.setRepeatVelocityEnd(repeatVelocityEnd);
        n.setRepeatVelocityCurve(repeatVelocityCurve);
        n.setIsRepeatEnabled(repeatEnabled);
        n.setIsMuted(muted);
    }
}
