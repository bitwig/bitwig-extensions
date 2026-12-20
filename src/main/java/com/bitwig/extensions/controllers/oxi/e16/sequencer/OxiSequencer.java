package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

import com.bitwig.extension.controller.api.BooleanValue;
import com.bitwig.extension.controller.api.Clip;
import com.bitwig.extension.controller.api.ClipLauncherSlot;
import com.bitwig.extension.controller.api.ClipLauncherSlotBank;
import com.bitwig.extension.controller.api.CursorTrack;
import com.bitwig.extension.controller.api.LauncherCursorSlot;
import com.bitwig.extension.controller.api.NoteStep;
import com.bitwig.extension.controller.api.SettableBeatTimeValue;
import com.bitwig.extension.controller.api.TimeSignatureValue;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.framework.values.BasicDoubleValue;
import com.bitwig.extensions.framework.values.BasicIntegerValue;
import com.bitwig.extensions.framework.values.IntValueObject;

public class OxiSequencer {
    
    /**
     * Number of characters of the small font that fit in a cell of the step grid.
     */
    private static final int MAX_CELL_LABEL = 5;
    
    private final CursorTrack cursorTrack;
    private final Clip cursorClip;
    /**
     * Launcher slots of the cursor track, to create a clip if the cursor clip does not exist.
     */
    private final ClipLauncherSlotBank slotBank;
    private final ValueSet gridValue;
    private final BasicIntegerValue pagePos = new BasicIntegerValue();
    private final BasicIntegerValue pages = new BasicIntegerValue();
    private int stepLength = 0;
    private int gridStart;
    private final int viewSteps;
    private final StepGrid grid;
    private final NoteSettings noteSettings;
    private final ClipCreator clipCreator;
    private final NoteValueEditor valueEditor;
    private final IntValueObject inputVelocity = new IntValueObject(100, 0, 127);
    private final BasicDoubleValue inputStepLength = new BasicDoubleValue(1.0);
    /**
     * Properties to apply to notes created by a step copy once the clip reports them, key see {@link StepGrid#gridKey}.
     */
    private final Map<Integer, NoteProperties> pendingCopies = new HashMap<>();
    /**
     * Setting for the notes placed from now on, null for none.
     */
    private Consumer<NoteStep> newNoteSetting;
    /**
     * Settings to apply to notes placed with {@link #newNoteSetting} once the clip reports them, key see
     * {@link StepGrid#gridKey}.
     */
    private final Map<Integer, Consumer<NoteStep>> pendingSettings = new HashMap<>();
    private final LauncherCursorSlot cursorSlot;
    /**
     * True if the focused slot of the clip launcher holds no clip, the cursor clip is then an older clip.
     */
    private boolean focusSlotEmpty = true;
    private Runnable clipInfoListener;
    private OxiRgbColor slotColor = OxiRgbColor.GRAY_DIMMEST;
    private final SequencerScale scale = new SequencerScale();
    private final TimeSignatureValue timeSignature;
    /** Changes with every change of the clip or track, see {@link #getClipVersion()}. */
    private int clipVersion;
    /**
     * Moves of the notes of a step made while the clip has not reported the previous move of that step.
     */
    private final StepMoveQueue moveQueue = new StepMoveQueue(System::currentTimeMillis);
    /**
     * Step index of the moves of the whole clip in {@link #clipMoveQueue}.
     */
    private static final int WHOLE_CLIP = 0;
    /**
     * A second window on the clip of the cursor clip, wide enough for the whole clip, for the edits of all notes.
     */
    private final Clip wideClip;
    private final ClipNotes clipNotes = new ClipNotes();
    /**
     * Like {@link #moveQueue} for the moves of all notes of the clip.
     */
    private final StepMoveQueue clipMoveQueue = new StepMoveQueue(System::currentTimeMillis);
    private final ClipShiftQueue clipShiftQueue = new ClipShiftQueue(System::currentTimeMillis);

    public OxiSequencer(final OxiViewControl viewControl, final int viewSteps) {
        this.cursorTrack = viewControl.getCursorTrack();
        this.timeSignature = viewControl.getTransport().timeSignature();
        this.viewSteps = viewSteps;
        this.grid = new StepGrid(viewSteps);
        this.noteSettings = new NoteSettings(grid);
        gridValue = new ValueSet().add("1/2", 2.0) //
            .add("1/4", 1.0) //
            .add("1/8", 0.5) //
            .add("1/16", 0.25) //
            .add("1/32", 0.125) //
            .add("1/4T", 2.0 / 3) //
            .add("1/8T", 1.0 / 3) //
            .add("1/16T", 1.0 / 6);
        gridValue.setSelectedIndex(3);
        gridValue.addValueObserver(this::handGridChanged);
        this.cursorClip = cursorTrack.createLauncherCursorClip(viewSteps, 128);
        //cursorClip.scrollToKey(noteOffset);
        cursorClip.addNoteStepObserver(this::handleNoteSteps);
        cursorClip.getLoopLength().addValueObserver(this::handleLoopLength);
        cursorClip.getPlayStart().addValueObserver(this::handlePlayStart);
        cursorClip.playingStep().addValueObserver(this::handlePlayingStep);
        cursorClip.setStepSize(0.25);
        this.wideClip =
            cursorTrack.createLauncherCursorClip("OXI_WHOLE_CLIP", "Oxi Clip", ClipNotes.WINDOW_STEPS, 128);
        wideClip.addNoteStepObserver(this::handleClipNoteSteps);
        wideClip.setStepSize(0.25);
        wideClip.scrollToStep(0);
slotBank = cursorTrack.clipLauncherSlotBank();
        clipCreator = new ClipCreator(cursorClip, slotBank, viewControl.getTransport().timeSignature(), grid,
            gridValue::getValue, inputVelocity::get, inputStepLength::get);
        valueEditor = new NoteValueEditor(grid, gridValue::getValue, inputVelocity);
        valueEditor.setAllNotesSource(this::allEditableNotes);
cursorClip.exists().addValueObserver(exists -> clipCreator.placePendingNotes());
        cursorTrack.position().addValueObserver(position -> clipVersion++);
        cursorSlot = viewControl.getCursorSlot();
        cursorSlot.hasContent().addValueObserver(this::handleFocusSlotContent);
        cursorSlot.isPlaying().markInterested();
        cursorSlot.color().addValueObserver((r, g, bl) -> slotColor = OxiRgbColor.fromRgb(r, g, bl));
        cursorSlot.name().addValueObserver(name -> notifyClipInfo());
        for (int i = 0; i < slotBank.getSizeOfBank(); i++) {
            final ClipLauncherSlot slot = slotBank.getItemAt(i);
            slot.exists().markInterested();
            slot.name().markInterested();
            slot.hasContent().addValueObserver(hasContent -> clipCreator.placePendingNotes());
            slot.isSelected().addValueObserver(selected -> {
                clipCreator.placePendingNotes();
                notifyClipInfo();
            });
        }
        cursorClip.scrollToStep(grid.getWindowStart());
        cursorClip.clipLauncherSlot().hasContent().markInterested();
        cursorClip.clipLauncherSlot().isPlaying().markInterested();
        pagePos.addValueObserver(this::handlePageScroll);
        pages.addValueObserver(this::handlePageCountChanged);
        
    }
    
    /**
     * The cursor clip stays on the last clip when an empty slot gets focused, so the steps of the clip are hidden
     * and editing creates a new clip in the focused slot.
     */
    private void handleFocusSlotContent(final boolean hasContent) {
        focusSlotEmpty = !hasContent;
        notifyClipInfo();
        moveQueue.clear();
        clipMoveQueue.clear();
        clipShiftQueue.clear();
grid.setHidden(focusSlotEmpty);
        clipCreator.placePendingNotes();
    }
    
    /**
     * @return the color of the clip in the focused slot, the dimmest gray if the slot is empty
     */
    public OxiRgbColor getSlotColor() {
        return focusSlotEmpty ? OxiRgbColor.GRAY_DIMMEST : slotColor;
    }
    
    /**
     * Registers a listener that is notified when the name of the clip or the selected slot changes.
     */
    public void setClipInfoListener(final Runnable clipInfoListener) {
        this.clipInfoListener = clipInfoListener;
    }
    
    private void notifyClipInfo() {
        clipVersion++;
        clipShiftQueue.clear();
        if (clipInfoListener != null) {
            clipInfoListener.run();
        }
    }
    
    /**
     * @return the name of the clip in the focused slot, "<empty>" if the slot is empty, "Slot n" (n counted from 1)
     * if the clip has no name
     */
    public String getClipInfo() {
        if (focusSlotEmpty) {
            return "<empty>";
        }
        final String name = cursorSlot.name().get();
        if (name != null && !name.isBlank()) {
            return name;
        }
        for (int i = 0; i < slotBank.getSizeOfBank(); i++) {
            if (slotBank.getItemAt(i).exists().get() && slotBank.getItemAt(i).isSelected().get()) {
                return "Slot " + (i + 1);
            }
        }
        return "";
    }
    
    private void handlePlayStart(final double startPosInBeats) {
        gridStart = (int) (startPosInBeats / gridValue.getValue());
        calcGrid(cursorClip.getLoopLength().getAsDouble());
    }
    
    private void handleLoopLength(final double lenInBeats) {
        calcGrid(lenInBeats);
    }
    
    private void handGridChanged(final String name) {
        moveQueue.clear();
        clipMoveQueue.clear();
        clipShiftQueue.clear();
        calcGrid(cursorClip.getLoopLength().getAsDouble());
        cursorClip.setStepSize(gridValue.getValue());
        wideClip.setStepSize(gridValue.getValue());
}
    
    private void handlePlayingStep(final int pos) {
        final int stepPos = pos == -1 ? -1 : pos - pagePos.get() * viewSteps - gridStart;
        grid.setPlayingIndex(stepPos >= 0 && stepPos < viewSteps ? stepPos : -1);
    }
    
    private void calcGrid(final double lenInBeats) {
        stepLength = (int) (lenInBeats / gridValue.getValue());
        final int fullPages = stepLength / viewSteps;
        final int rest = stepLength - fullPages * viewSteps;
        grid.setLoopSteps(stepLength);
        pages.set(fullPages + (rest > 0 ? 1 : 0));
    }
    
    private void handlePageScroll(final int pagePos) {
        moveQueue.clear();
        grid.setPage(pagePos);
        cursorClip.scrollToStep(grid.getWindowStart());
    }
    
    private void handlePageCountChanged(final int pageCount) {
        if (pagePos.get() >= pageCount) {
            pagePos.set(Math.max(0, pageCount - 1));
        }
    }
    
    /**
     * Stops the track if the focused slot is playing or recording, otherwise launches the slot. An empty slot gets
     * an empty clip of one bar, which is launched, instead of starting a recording.
     */
    public void toggleClipPlaying() {
        if (getLaunchState().isRunning()) {
            cursorTrack.stop();
        } else if (focusSlotEmpty) {
            clipCreator.createEmptyClipAndLaunch();
        } else {
            cursorSlot.launch();
        }
    }

    /**
     * Launches the focused slot, an empty slot stops the track like in the clip launcher.
     */
    public void launchClip() {
        cursorSlot.launch();
    }

    /**
     * Stops the track of the focused slot.
     */
    public void stopClip() {
        cursorTrack.stop();
    }

    /**
     * @return the launch state of the focused slot, in the order of the clip launcher display
     */
    public SlotLaunchState getLaunchState() {
        if (focusSlotEmpty) {
            return cursorSlot.isRecordingQueued().get() ? SlotLaunchState.RECORD_QUEUED : SlotLaunchState.EMPTY;
        }
        if (cursorSlot.isRecordingQueued().get()) {
            return SlotLaunchState.RECORD_QUEUED;
        } else if (cursorSlot.isRecording().get()) {
            return SlotLaunchState.RECORDING;
        } else if (cursorSlot.isPlaybackQueued().get()) {
            return SlotLaunchState.QUEUED;
        } else if (cursorSlot.isStopQueued().get()) {
            return SlotLaunchState.STOP_QUEUED;
        } else if (cursorSlot.isPlaying().get()) {
            return cursorTrack.isQueuedForStop().get() ? SlotLaunchState.STOPPING : SlotLaunchState.PLAYING;
        }
        return SlotLaunchState.IDLE;
    }

    /**
     * Registers a listener that is called when the launch state of the focused slot may have changed.
     */
    public void addLaunchStateListener(final Runnable listener) {
        cursorSlot.isPlaying().addValueObserver(value -> listener.run());
        cursorSlot.isPlaybackQueued().addValueObserver(value -> listener.run());
        cursorSlot.isStopQueued().addValueObserver(value -> listener.run());
        cursorSlot.isRecording().addValueObserver(value -> listener.run());
        cursorSlot.isRecordingQueued().addValueObserver(value -> listener.run());
        cursorTrack.isQueuedForStop().addValueObserver(value -> listener.run());
        cursorSlot.hasContent().addValueObserver(value -> listener.run());
    }
    
    /**
     * @return the grid resolution, the length of one step
     */
    public ValueSet getGridValue() {
        return gridValue;
    }
    
    public SequencerScale getScale() {
        return scale;
    }
    
    /**
     * @return the editor of the note values (velocity, offset, duration, chance, ...) of the steps of the current page
     */
    public NoteValueEditor getValueEditor() {
        return valueEditor;
    }
    
    /**
     * @return the repeats, recurrence and occurrence of the steps of the current page
     */
    public NoteSettings getNoteSettings() {
        return noteSettings;
    }
    
    /**
     * @return the 1 based number within the clip of the step at the given index of the current page
     */
    public int getClipStepNumber(final int index) {
        return pagePos.get() * viewSteps + index + 1;
    }
    
    /**
     * @return index of the page (viewSteps steps each) currently shown
     */
    public BasicIntegerValue getPagePosition() {
        return pagePos;
    }
    
    /**
     * @return number of pages the clip loop spans at the current grid resolution
     */
    public BasicIntegerValue getPageCount() {
        return pages;
    }
    
    /**
     * Moves to the next page, from the last page back to the first.
     */
    public void nextPageWrapping() {
        pagePos.set(pagePos.get() + 1 < pages.get() ? pagePos.get() + 1 : 0);
    }
    
    public void scrollPage(final int inc) {
        final int newPos = Math.max(0, Math.min(pages.get() - 1, pagePos.get() + inc));
        if (newPos != pagePos.get()) {
            pagePos.set(newPos);
        }
    }
    
    /**
     * @return the position within the clip in beats where the current page starts
     */
    public double getPageStart() {
        return pagePos.get() * viewSteps * gridValue.getValue();
    }
    
    /**
     * Changes the loop length of the clip to the next whole bars in the direction of the increment, see
     * {@link LoopLength#stepBars}.
     */
    public void incrementLoopLengthBars(final int inc) {
        final double length = cursorClip.getLoopLength().getAsDouble();
        final double newLength = LoopLength.stepBars(length, inc,
            LoopLength.barLength(timeSignature.numerator().get(), timeSignature.denominator().get()));
        if (newLength != length) {
            cursorClip.getLoopLength().set(newLength);
        }
    }
    
    /**
     * Changes the loop length of the clip by the given number of beats, the length never gets shorter than 1 beat.
     */
    public void incrementLoopLength(final int inc) {
        final double length = cursorClip.getLoopLength().getAsDouble();
        final double newLength = Math.max(1.0, Math.floor(length) + inc);
        if (newLength != length) {
            cursorClip.getLoopLength().set(newLength);
        }
    }
    
    /**
     * Doubles the clip: the loop length gets doubled and the content repeated.
     */
    public void duplicateContent() {
        cursorClip.duplicateContent();
    }
    
    public SettableBeatTimeValue getLoopLength() {
        return cursorClip.getLoopLength();
    }
    
    private void handleNoteSteps(final NoteStep noteStep) {
        if (!grid.update(noteStep)) {
            return;
        }
        if (noteStep.state() == NoteStep.State.NoteOn) {
            final NoteProperties copied = pendingCopies.remove(StepGrid.gridKey(noteStep.x(), noteStep.y()));
            if (copied != null) {
                copied.applyTo(noteStep);
            }
            final Consumer<NoteStep> setting = pendingSettings.remove(StepGrid.gridKey(noteStep.x(), noteStep.y()));
            if (setting != null) {
                setting.accept(noteStep);
            }
        }
        grid.rebuild();
        if (noteStep.state() == NoteStep.State.NoteOn) {
            for (final StepMoveQueue.QueuedMove move : moveQueue.reported(
                StepGrid.gridKey(noteStep.x(), noteStep.y()))) {
                moveKeys(move.index(), move.targetKey());
            }
        }
    }

    private void handleClipNoteSteps(final NoteStep noteStep) {
        clipNotes.update(noteStep);
        if (noteStep.state() == NoteStep.State.NoteOn) {
            for (final StepMoveQueue.QueuedMove move : clipMoveQueue.reported(
                StepGrid.gridKey(noteStep.x(), noteStep.y()))) {
                transposeClip(move.targetKey());
            }
            final int steps = clipShiftQueue.reported(StepGrid.gridKey(noteStep.x(), noteStep.y()));
            if (steps != 0) {
                shiftClip(steps);
            }
        }
    }

    /**
     * @return the notes the edits of all notes (transpose, lengths, chance, velocities) work on: the notes of the
     * whole clip, of a clip longer than {@link ClipNotes#WINDOW_STEPS} steps only the notes of these steps, in a lane
     * only the notes of the lane
     */
    private List<NoteStep> allEditableNotes() {
        return focusSlotEmpty ? List.of() : clipNotes.editable(stepLength, grid.getLaneKey());
    }

    /**
     * Limits the step slots to the notes of a single key, like a lane of a drum sequencer. All editing then only
     * affects that key. Notes on other keys stay in the clip and keep blocking the grid positions they occupy.
     *
     * @param key the key of the lane, -1 to show all keys
     */
    public void setLaneKey(final int key) {
        grid.setLaneKey(key);
    }
    
    /**
     * Registers a listener that is notified with the step index whenever the notes of a step change.
     */
    public void setStepChangeListener(final IntConsumer stepChangeListener) {
        grid.setStepChangeListener(stepChangeListener);
    }
    
    /**
     * Display text for a step: the name of its lowest note, followed by a '.' if there are more notes. Empty if
     * the step has no notes.
     */
    public String getStepLabel(final int index) {
        final Map<Integer, NoteStep> notes = grid.notes(index);
        if (notes.isEmpty()) {
            return "";
        }
        final int key = notes.keySet().iterator().next();
        final String name = SequencerScale.keyName(key);
        return notes.size() > 1 ? name + "." : name;
    }
    
    /**
     * @return true if the step holds notes of other keys than the lane key, always false without lane
     */
    public boolean hasOtherNotes(final int index) {
        return grid.hasOtherNotes(index);
    }
    
    /**
     * @return the key of the lowest note in the step, -1 if the step has no notes
     */
    public int getLowestKey(final int index) {
        return grid.getLowestKey(index);
    }
    
    /**
     * Toggles the given note at the step index of the current page. If the step holds multiple notes, all of
     * them are removed. In lane mode the key of the lane is toggled instead of the given note.
     */
    public void toggleStep(final int key, final int index) {
        if (index < 0 || index >= viewSteps) {
            return;
        }
        final int note = grid.getLaneKey() == -1 ? key : grid.getLaneKey();
        final boolean clipMissing = !cursorClip.exists().get() || focusSlotEmpty;
        if (clipMissing && clipCreator.createClipFor(note, (getClipStepNumber(index) - 1) * gridValue.getValue())) {
            return;
        }
        final Map<Integer, NoteStep> notes = grid.notes(index);
        if (notes.size() > 1) {
            new ArrayList<>(notes.values()).forEach(step -> clearNote(step.x(), step.y()));
        } else if (notes.containsKey(note)) {
            clearNote(notes.get(note).x(), note);
        } else {
            cursorClip.setStep(index, note, inputVelocity.get(), inputStepLength.get() * gridValue.getValue());
            registerNewNote(index, note);
        }
    }

    /**
     * Sets the setting of the notes placed from now on, e.g. the recurrence last dialed in Recurrence mode. Pending
     * settings of notes not reported by the clip yet are dropped when it is cleared.
     *
     * @param setting the setting, null for none
     */
    public void setNewNoteSetting(final Consumer<NoteStep> setting) {
        newNoteSetting = setting;
        if (setting == null) {
            pendingSettings.clear();
        }
    }

    /**
     * Removes a note from the clip. The grid forgets it right away, see {@link StepGrid#forget(int, int)}.
     */
    private void clearNote(final int x, final int key) {
        grid.forget(x, key);
        cursorClip.clearStep(x, key);
    }

    /**
     * Moves a note in the clip by window steps and keys. The grid forgets the note at its old position right away,
     * see {@link StepGrid#forget(int, int)}, the clip reports it at the new one.
     */
    private void moveNote(final int x, final int key, final int dx, final int dy) {
        grid.forget(x, key);
        cursorClip.moveStep(x, key, dx, dy);
    }

    private void registerNewNote(final int x, final int key) {
        if (newNoteSetting != null) {
            pendingSettings.put(StepGrid.gridKey(x, key), newNoteSetting);
        }
    }
    
    /**
     * @return the length in steps of the grid resolution of new notes
     */
    public double getInputStepLength() {
        return inputStepLength.get();
    }

    /**
     * Sets the length in steps of the grid resolution of the notes placed from now on.
     */
    public void setInputStepLength(final double steps) {
        inputStepLength.set(steps);
    }

    /**
     * @return a snapshot of all notes of a step with all their properties, in a lane only the note of the lane, null
     * if the step has no notes
     */
    public StepCopy copyOf(final int index) {
        final Map<Integer, NoteStep> notes = grid.notes(index);
        if (notes.isEmpty()) {
            return null;
        }
        final SortedMap<Integer, NoteProperties> properties = new TreeMap<>();
        notes.forEach((key, note) -> properties.put(key, NoteProperties.of(note)));
        return new StepCopy(properties);
    }
    
    /**
     * Places the notes of a snapshot with all their properties on a step of the current page. The notes of the
     * target step are replaced. In a lane the lowest note of the snapshot is placed on the key of the lane.
     *
     * @return true if notes were placed
     */
    public boolean pasteStep(final StepCopy copy, final int to) {
        if (copy == null || !grid.isEditable(to) || !cursorClip.exists().get() || focusSlotEmpty) {
            return false;
        }
        final Map<Integer, NoteProperties> source = copy.notesFor(grid.getLaneKey());
        final Map<Integer, NoteStep> target = grid.notes(to);
        for (final NoteStep note : new ArrayList<>(target.values())) {
            if (!source.containsKey(note.y())) {
                clearNote(note.x(), note.y());
            }
        }
        for (final Map.Entry<Integer, NoteProperties> entry : source.entrySet()) {
            final int key = entry.getKey();
            final NoteProperties properties = entry.getValue();
            final NoteStep existing = grid.noteAt(to, key);
            if (existing != null) {
                properties.applyTo(existing);
            } else {
                pendingCopies.put(StepGrid.gridKey(to, key), properties);
                cursorClip.setStep(to, key, (int) Math.round(properties.velocity() * 127), properties.duration());
            }
        }
        return !source.isEmpty();
    }
    
    /**
     * @return a number that changes whenever another clip or track gets selected
     */
    public int getClipVersion() {
        return clipVersion;
    }
    
    /**
     * Selects the slot the given number of slots after (or before) the selected one on the track, empty slots
     * included. Without a selected slot the first (or last) slot is selected. Stops at the first and last slot.
     *
     * @return the index of the selected slot, -1 if the track has no slot in that direction
     */
    public int selectClip(final int inc) {
        final int direction = Integer.signum(inc);
        if (direction == 0) {
            return -1;
        }
        final int size = slotBank.getSizeOfBank();
        int current = direction > 0 ? -1 : size;
        for (int i = 0; i < size; i++) {
            final ClipLauncherSlot slot = slotBank.getItemAt(i);
            if (slot.exists().get() && slot.isSelected().get()) {
                current = i;
                break;
            }
        }
        int result = -1;
        for (int step = 0; step < Math.abs(inc); step++) {
            int next = current + direction;
            while (next >= 0 && next < size && !slotExists(next)) {
                next += direction;
            }
            if (next < 0 || next >= size) {
                break;
            }
            current = next;
            result = next;
        }
        if (result != -1) {
            slotBank.getItemAt(result).select();
        }
        return result;
    }
    
    /**
     * @return the name of the clip in the slot, empty if the slot is empty or the clip has no name
     */
    public String getSlotClipName(final int slotIndex) {
        final ClipLauncherSlot slot = slotBank.getItemAt(slotIndex);
        final String name = slot.hasContent().get() ? slot.name().get() : null;
        return name == null ? "" : name.trim();
    }

    /**
     * @return true if the slot of the track holds no clip
     */
    public boolean isSlotEmpty(final int slotIndex) {
        return !slotBank.getItemAt(slotIndex).hasContent().get();
    }

    private boolean slotExists(final int slotIndex) {
        return slotBank.getItemAt(slotIndex).exists().get();
    }
    
    /**
     * Transposes all notes of the step by the given number of degrees of the current scale at the current root key.
     * A note outside the scale first moves to the nearest scale note in the direction of the transposition. If two
     * notes end up on the same key only one of them is kept. Nothing is moved if any of the notes would leave the
     * 0-127 range.
     *
     * @return the new keys of the notes from low to high, empty if nothing was moved
     */
    public List<Integer> transpose(final int index, final int inc) {
        return moveKeys(index, key -> scale.transpose(key, inc));
    }
    
    /**
     * Transposes all notes of the step by the given number of octaves. Nothing is moved if any of the notes would
     * leave the 0-127 range.
     *
     * @return the new keys of the notes from low to high, empty if nothing was moved
     */
    public List<Integer> transposeOctave(final int index, final int inc) {
        return moveKeys(index, key -> key + 12 * inc);
    }
    
    /**
     * Transposes all notes of the whole clip by scale degrees, or by octaves, see {@link #transposeClip}. Not for a
     * lane, which only holds the notes of its key.
     *
     * @param inc     the number of degrees or octaves, negative for down
     * @param octaves true to transpose by octaves instead of scale degrees
     * @return true if any note was moved
     */
    public boolean transposePage(final int inc, final boolean octaves) {
        if (inc == 0 || grid.getLaneKey() != -1) {
            return false;
        }
        final IntUnaryOperator target = octaves ? key -> key + 12 * inc : key -> scale.transpose(key, inc);
        return transposeClip(target);
    }

    /**
     * Moves all notes of the clip inside the loop to the key given by the target function, step by step, see
     * {@link ColumnMoves}. Nothing is moved if any note would leave the 0-127 range. Like the moves of a step, see
     * {@link #moveKeys}, a move made before the clip reported the previous one is made when it has.
     *
     * @param targetKey the new key of a note, has to keep the order of the keys
     * @return true if any note was moved or will be moved
     */
    private boolean transposeClip(final IntUnaryOperator targetKey) {
        if (clipShiftQueue.isWaiting()) {
            return false;
        }
        final List<Integer> queued = clipMoveQueue.queue(WHOLE_CLIP, targetKey);
        if (queued != null) {
            return !queued.isEmpty();
        }
        final SortedMap<Integer, List<Integer>> columns = new TreeMap<>();
        for (final NoteStep note : allEditableNotes()) {
            final int target = targetKey.applyAsInt(note.y());
            if (target < 0 || target > 127) {
                return false;
            }
            columns.computeIfAbsent(note.x(), x -> new ArrayList<>()).add(note.y());
        }
        final Set<Integer> awaited = new HashSet<>();
        final Set<Integer> newKeys = new TreeSet<>();
        boolean moved = false;
        for (final Map.Entry<Integer, List<Integer>> column : columns.entrySet()) {
            final int x = column.getKey();
            final ColumnMoves.Plan plan = ColumnMoves.plan(column.getValue(), targetKey);
            for (final ColumnMoves.Move move : plan.moves()) {
                if (move.clear()) {
                    wideClip.clearStep(x, move.key());
                } else {
                    wideClip.moveStep(x, move.key(), 0, move.target() - move.key());
                }
                moved = true;
            }
            for (final int key : plan.awaited()) {
                awaited.add(StepGrid.gridKey(x, key));
            }
            newKeys.addAll(plan.newKeys());
        }
        if (moved) {
            clipMoveQueue.started(WHOLE_CLIP, awaited, new ArrayList<>(newKeys));
        }
        return moved;
    }

    /**
     * Shifts all notes of the clip by steps of the grid resolution, in a lane only the notes of the lane. Notes that
     * leave the loop come back at its other end, see {@link ClipShift}. A shift made before the clip reported the
     * previous one is made when it has.
     * <p>
     * Not for a clip longer than {@link ClipNotes#WINDOW_STEPS} steps, the notes at its end are not known.
     *
     * @param inc the number of steps, negative to shift to the left
     * @return true if the notes were shifted or will be shifted
     */
    public boolean shiftClip(final int inc) {
        if (stepLength > ClipNotes.WINDOW_STEPS || clipMoveQueue.isWaiting(WHOLE_CLIP)) {
            return false;
        }
        if (clipShiftQueue.isWaiting()) {
            clipShiftQueue.queue(inc);
            return true;
        }
        final Map<Integer, NoteStep> steps = new HashMap<>();
        final List<ClipShift.Note> notes = new ArrayList<>();
        for (final NoteStep note : allEditableNotes()) {
            steps.put(StepGrid.gridKey(note.x(), note.y()), note);
            notes.add(toShiftNote(note));
        }
        final List<ClipShift.Note> fixed =
            clipNotes.behindLoop(stepLength).stream().map(this::toShiftNote).toList();
        final ClipShift.Plan plan = ClipShift.plan(notes, fixed, inc, stepLength, ClipNotes.WINDOW_STEPS);
        if (plan == null || plan.moves().isEmpty()) {
            return false;
        }
        for (final ClipShift.Trim trim : plan.trims()) {
            final NoteStep note = steps.get(StepGrid.gridKey(trim.x(), trim.key()));
            // The length first, the offset moves the note later and would push its end into the next one
            note.setDuration(trim.duration() * gridValue.getValue());
            if (trim.offset() != note.offset()) {
                note.setOffset(trim.offset());
            }
        }
        for (final ClipShift.Move move : plan.moves()) {
            wideClip.moveStep(move.x(), move.key(), move.dx(), 0);
        }
        for (final int cell : plan.vacated()) {
            final NoteStep note = steps.get(cell);
            grid.forget(note.x() - grid.getWindowStart(), note.y());
            clipNotes.forget(cell);
        }
        clipShiftQueue.started(plan.awaited());
        return true;
    }

    private ClipShift.Note toShiftNote(final NoteStep note) {
        return new ClipShift.Note(note.x(), note.y(), note.offset(), note.duration() / gridValue.getValue());
    }

    /**
     * Moves all notes of the step to the key given by the target function. If two notes end up on the same key only
     * one of them is kept.
     * <p>
     * While the clip has not reported the previous move of the step, the notes of the step are not known. The move
     * is then made when it has, see {@link StepMoveQueue}, otherwise a fast series of moves could put a note on one
     * that is not known yet, which replaces it.
     *
     * @param targetKey the new key of a note, has to keep the order of the keys
     * @return the new keys of the notes from low to high, empty if nothing was moved
     */
    private List<Integer> moveKeys(final int index, final IntUnaryOperator targetKey) {
        final List<Integer> queued = moveQueue.queue(index, targetKey);
        if (queued != null) {
            return queued;
        }
        final Map<Integer, NoteStep> notes = grid.editableNotes(index);
        if (notes.isEmpty()) {
            return List.of();
        }
        final List<Integer> keys = new ArrayList<>(notes.keySet());
        final Map<Integer, Integer> targets = new HashMap<>();
        for (final int key : keys) {
            final int target = targetKey.applyAsInt(key);
            if (target < 0 || target > 127) {
                return List.of();
            }
            targets.put(key, target);
        }
        // Move the leading notes first so that a note never lands on one that has not moved yet: the notes going up
        // from the highest, then the notes going down from the lowest.
        final List<Integer> order = new ArrayList<>();
        final Set<Integer> occupied = new HashSet<>();
        for (int i = keys.size() - 1; i >= 0; i--) {
            final int key = keys.get(i);
            if (targets.get(key) > key) {
                order.add(key);
            } else if (targets.get(key) == key) {
                occupied.add(key);
            }
        }
        for (final int key : keys) {
            if (targets.get(key) < key) {
                order.add(key);
            }
        }
        if (order.isEmpty()) {
            return List.of();
        }
        // A cell a note leaves and another note of the step moves to holds a note before and after, so the clip
        // may not report it. The grid keeps its note there instead of forgetting it, and does not wait for it.
        final Set<Integer> sources = new HashSet<>();
        for (final int key : order) {
            sources.add(StepGrid.gridKey(notes.get(key).x(), key));
        }
        final Set<Integer> refilled = new HashSet<>();
        final Set<Integer> awaited = new HashSet<>();
        final Set<Integer> moved = new HashSet<>();
        for (final int key : order) {
            final int target = targets.get(key);
            final int x = notes.get(key).x();
            if (occupied.add(target)) {
                moved.add(key);
                final int targetCell = StepGrid.gridKey(x, target);
                if (sources.contains(targetCell)) {
                    refilled.add(targetCell);
                } else {
                    awaited.add(targetCell);
                }
            }
        }
        for (final int key : order) {
            final int x = notes.get(key).x();
            if (!moved.contains(key)) {
                clearNote(x, key);
            } else if (refilled.contains(StepGrid.gridKey(x, key))) {
                cursorClip.moveStep(x, key, 0, targets.get(key) - key);
            } else {
                moveNote(x, key, 0, targets.get(key) - key);
            }
        }
        final List<Integer> newKeys = new ArrayList<>(new TreeSet<>(targets.values()));
        moveQueue.started(index, awaited, newKeys);
        return newKeys;
    }

    /**
     * @return the notes of the step from low to high with their window steps, empty outside the loop
     */
    public List<ChordNote> getChordNotes(final int index) {
        final List<ChordNote> result = new ArrayList<>();
        grid.editableNotes(index).values().forEach(note -> result.add(new ChordNote(note.x(), note.y())));
        return result;
    }

    /**
     * Moves the notes of a chord to new keys, a note with the new key {@link ChordVoicing#REMOVED} is removed. The
     * moves go in one direction, the leading notes move first so that a note never lands on one that has not moved
     * yet.
     *
     * @param notes   the notes from low to high
     * @param newKeys the new key of each note
     */
    public void moveChordNotes(final List<ChordNote> notes, final int[] newKeys) {
        int direction = 0;
        for (int i = 0; i < notes.size(); i++) {
            if (newKeys[i] == ChordVoicing.REMOVED) {
                clearNote(notes.get(i).x(), notes.get(i).key());
            } else if (direction == 0) {
                direction = Integer.signum(newKeys[i] - notes.get(i).key());
            }
        }
        for (int j = 0; j < notes.size(); j++) {
            final int i = direction > 0 ? notes.size() - 1 - j : j;
            final ChordNote note = notes.get(i);
            if (newKeys[i] != ChordVoicing.REMOVED && newKeys[i] != note.key()) {
                moveNote(note.x(), note.key(), 0, newKeys[i] - note.key());
            }
        }
    }

    /**
     * Adds a note to a chord with all the properties of its root. A root the clip has not reported yet was placed
     * with the input velocity and length, so the note gets these. Nothing is added while the clip is still being
     * created.
     *
     * @return true if the note was added
     */
    public boolean addChordNote(final ChordNote root, final int key) {
        if (root.x() < 0 || root.x() >= viewSteps || !cursorClip.exists().get() || focusSlotEmpty) {
            return false;
        }
        final NoteStep rootStep = grid.noteAt(root.x(), root.key());
        if (rootStep == null) {
            cursorClip.setStep(root.x(), key, inputVelocity.get(), inputStepLength.get() * gridValue.getValue());
            registerNewNote(root.x(), key);
            return true;
        }
        final NoteProperties properties = NoteProperties.of(rootStep);
        pendingCopies.put(StepGrid.gridKey(root.x(), key), properties);
        cursorClip.setStep(root.x(), key, (int) Math.round(properties.velocity() * 127), properties.duration());
        return true;
    }

    /**
     * @return true while the focused slot has no clip, e.g. while the clip of a pressed step is being created. The
     * cursor clip is then an older clip that must not be edited.
     */
    public boolean isClipMissing() {
        return !cursorClip.exists().get() || focusSlotEmpty;
    }

    /**
     * Adds a note of a chord to the step while the clip for its root is being created, it is placed along with the
     * root once the clip exists.
     *
     * @return true if the note will be placed with the clip
     */
    public boolean addPendingChordNote(final int index, final int key) {
        return isClipMissing()
            && clipCreator.addPendingNote(key, (getClipStepNumber(index) - 1) * gridValue.getValue());
    }

    /**
     * Runs an edit of a step as if the step only held its note on the given key, e.g. to change the velocity of a
     * single note of a chord with the editors of the whole step.
     *
     * @return the result of the edit
     */
    public <T> T forNote(final int index, final int key, final Supplier<T> edit) {
        grid.setNoteFilter(index, key);
        try {
            return edit.get();
        } finally {
            grid.setNoteFilter(-1, -1);
        }
    }

    /**
     * Removes a single note of a chord.
     */
    public void removeChordNote(final ChordNote note) {
        clearNote(note.x(), note.key());
    }

    /**
     * Display text for a step of the chord sequencer: the short name of a recognized chord, e.g. "Am7", otherwise the
     * name of its lowest note followed by a dot if there are more, e.g. "A2.". Two notes without chord name show the lowest note and their interval, e.g. "C-m6". Empty if the step has no
     * notes.
     */
    public String getChordLabel(final int index) {
        final Map<Integer, NoteStep> notes = grid.notes(index);
        if (notes.isEmpty()) {
            return "";
        }
        final List<Integer> keys = new ArrayList<>(notes.keySet());
        final boolean flats = scale.usesFlats();
        final ChordName chord = ChordName.of(keys);
        if (chord != null && chord.compact(flats).length() <= MAX_CELL_LABEL) {
            return chord.compact(flats);
        }
        final String interval = ChordName.intervalName(keys);
        if (interval != null) {
            return SequencerScale.noteName(keys.get(0) % 12, flats) + "-" + interval;
        }
        final String name = SequencerScale.keyName(notes.keySet().iterator().next(), flats);
        return notes.size() > 1 ? name + "." : name;
    }

    /**
     * @return the keys of the notes in the step from low to high
     */
    public List<Integer> getKeys(final int index) {
        return new ArrayList<>(grid.notes(index).keySet());
    }
    
    /**
     * @return bit mask of the pitch classes (bit 0 = C) of the notes in the step
     */
    public int getPitchClassMask(final int index) {
        return grid.getPitchClassMask(index);
    }
    
    public StepState getStepState(final int index) {
        return grid.getStepState(index);
    }
}
