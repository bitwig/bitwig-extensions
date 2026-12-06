package com.bitwig.extensions.controllers.oxi.e16.layer;

import com.bitwig.extension.controller.api.*;
import com.bitwig.extensions.controllers.oxi.e16.*;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.*;
import com.bitwig.extensions.controllers.oxi.e16.layer.play.ChordCapture;
import com.bitwig.extensions.controllers.oxi.e16.layer.play.ChordSlotEditor;
import com.bitwig.extensions.controllers.oxi.e16.layer.play.ChordSlots;
import com.bitwig.extensions.controllers.oxi.e16.layer.play.KeyVoices;
import com.bitwig.extensions.controllers.oxi.e16.layer.play.PlayLayout;
import com.bitwig.extensions.controllers.oxi.e16.layer.play.ScaleLock;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.StepPressTracker;
import com.bitwig.extensions.controllers.oxi.e16.led.*;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.OxiSequencer;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SequencerScale;
import com.bitwig.extensions.controllers.oxi.e16.values.PageState;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.BitwigScale;

import java.util.*;

/**
 * Plays the selected track with the 16 encoders. In the notes mode pressing an encoder plays a note: the encoders
 * hold 16 keys of the scale, from the root key of the octave at the bottom left up to the right and row by row
 * upwards. With the scale off they are 16 semitones. Turning encoders 1-5 changes octave, root key, scale, track and
 * velocity, their rings show the value for a moment and an overlay shows it. Turning encoder 12 right plays and left
 * stops, encoder 11 turns the clip launcher overdub on and off, encoder 13 right selects the chords mode and left
 * the notes mode. Turning encoder 6 moves the step input cursor of the
 * detail editor, with step input off the first turn turns it on. Turning it on puts the cursor at the clip start.
 * <p>
 * Holding shift shows the shift layer: the same dials on encoders 1-5 with their values on the screen, step input on
 * encoder 6 (a click turns it on and off, turning moves the cursor), overdub and play buttons on encoders 11 and 12 as
 * in the clip launcher, the scale lock of the chords on encoder 7, the mode encoders and the chord capture on
 * encoder 16.
 */
public class PlayLayer extends OxiLayer {

    /**
     * The dials, encoders 1-5 in the notes mode and in the shift layer.
     */
    private static final int OCTAVE_ENCODER = 0;
    private static final int SCALE_ENCODER = 2;
    private static final int ROOT_ENCODER = 1;
    private static final int TRACK_ENCODER = 3;
    private static final int VELOCITY_ENCODER = 4;
    private static final int DIAL_COUNT = 5;
    /**
     * Step input of the detail editor: a click in the shift layer turns it on and off, turning moves the cursor by
     * one grid step, in the notes mode as well. Notes played with the encoders are then entered at the cursor.
     */
    private static final int STEP_INPUT_ENCODER = 5;
    private static final OxiRgbColor STEP_INPUT_COLOR = OxiRgbColor.CYAN;
    private static final OxiRgbColor STEP_INPUT_DIM = OxiRgbColor.CYAN_DIM;
    /**
     * Time in ms after a move with the step input encoder in which a cursor change shows an overlay.
     */
    private static final long STEP_EDIT_TIME = 500;
    /**
     * Time in ms the step input tool gets to become active after selecting it, the cursor then goes to the start.
     */
    private static final long STEP_ACTIVATE_TIME = 1000;
    /**
     * Time in ms a step back may take to show in the position, after that the rewind is over.
     */
    private static final long REWIND_STEP_TIME = 500;
    /**
     * Guards the rewind against a cursor that never stops.
     */
    private static final int MAX_REWIND_STEPS = 4096;
    /**
     * Transport buttons as in the clip launcher, turned in the notes mode and pressed in the shift layer.
     */
    private static final int OVERDUB_ENCODER = 10;
    private static final int PLAY_ENCODER = 11;
    /**
     * Loop length of the clip of the sequencer. In the shift layer as in the sequencer: turning by bars, turning while
     * pressed by beats, a click doubles the clip. In the notes mode turning by beats.
     */
    private static final int LOOP_LENGTH_ENCODER = 7;
    /**
     * Encoder 9: in the notes mode turning right launches the focused clip and turning left stops it, in the shift
     * layer the slot encoder of the sequencer.
     */
    private static final int LAUNCH_ENCODER = 8;
    /**
     * Encoder 10: in the notes mode turning left undoes and right redoes, in the shift layer the undo encoder of the
     * sequencer.
     */
    private static final int UNDO_ENCODER = 9;
    /**
     * Encoder 13: in the notes and chords modes turning right switches to the chords mode and turning left to the
     * notes mode, once per turn. Pressing still plays its note or chord. In the chord edit mode turning does nothing.
     */
    private static final int MODE_TURN_ENCODER = 12;
    /**
     * Time in ms after an edit of the loop length in which a length change shows an overlay.
     */
    private static final long LOOP_LENGTH_EDIT_TIME = 500;
    /**
     * Time in ms a ring of encoders 1-5 shows its value after the last turn, as long as the overlay.
     */
    private static final long RING_VALUE_TIME = 1000;
    /**
     * Encoder of the first mode in the shift layer, one encoder per {@link PlayMode}.
     */
    private static final int FIRST_MODE_ENCODER = 12;
    private static final int ENCODER_COUNT = 16;
    /**
     * Encoder 16 in the shift layer: pressing captures the chords of the focused clip into the chord slots.
     */
    private static final int CAPTURE_ENCODER = 15;
    /**
     * The clip window of the capture: 32 bars of 4/4 in 1/16 steps.
     */
    private static final int CAPTURE_WINDOW_STEPS = 512;
    private static final double CAPTURE_STEP_SIZE = 0.25;
    /**
     * Time in ms the ring of the capture encoder is bright after a capture.
     */
    private static final long CAPTURE_LIGHT_TIME = 500;
    /**
     * Encoder 7 in the shift layer: pressing turns the scale lock of the chords mode on and off.
     */
    private static final int SCALE_LOCK_ENCODER = 6;
    /**
     * Room for 16 chords of 8 intervals like -24 in the text of the chords setting.
     */
    private static final int CHORD_SLOTS_TEXT_LENGTH = 1024;
    /**
     * Edits whose reports from Bitwig can still be on the way.
     */
    private static final int MAX_REPLACED_CHORD_TEXTS = 64;

    /**
     * Note on and off on channel 10, the channel the note input listens to.
     */
    private static final int NOTE_ON = 0x99;
    private static final int NOTE_OFF = 0x89;
    private static final int DEFAULT_VELOCITY = 100;
    private static final OxiRgbColor VELOCITY_COLOR = OxiRgbColor.CORAL;
    /**
     * Octaves as Bitwig names them, the root key of octave 3 is in the octave of middle C (60).
     */
    private static final int MIN_OCTAVE = -2;
    private static final int MAX_OCTAVE = 8;
    /**
     * Time in ms after an edit with the scale encoder in which a scale change shows an overlay.
     */
    private static final long SCALE_EDIT_TIME = 500;

    /**
     * Color of a key the track is playing, from the encoders, the sequencer, a clip or another controller.
     */
    private static final OxiRgbColor PLAYING_COLOR = OxiRgbColor.WHITE;
    private static final OxiRgbColor KEY_COLOR = OxiRgbColor.WHITE_DIM;
    private static final OxiRgbColor OCTAVE_COLOR = OxiRgbColor.ORANGE;

    private final NoteInput noteInput;
    private final SequencerScale scale;
    private final OxiSequencer sequencer;
    /**
     * Tells a click of the loop length encoder in the shift layer from a turn while pressed.
     */
    private final StepPressTracker presses = new StepPressTracker(ENCODER_COUNT);
    private long loopLengthEditTime;
    private final Map<PlayMode, Layer> modeLayers = new EnumMap<>(PlayMode.class);
    /**
     * Values of the octave, scale, root and velocity dials in the shift layer.
     */
    private final CenteredTextCellAddon octaveAddon = new CenteredTextCellAddon();
    private final CenteredTextCellAddon scaleAddon = new CenteredTextCellAddon();
    private final CenteredTextCellAddon rootAddon = new CenteredTextCellAddon();
    private final CenteredTextCellAddon velocityAddon = new CenteredTextCellAddon();
    private final TimelineStepInputTool stepInputTool;
    private long stepEditTime;
    /**
     * Time step input was turned on with the encoder, 0 if not waiting for it to become active.
     */
    private long stepActivateTime;
    /**
     * True while the cursor steps back to the start of the clip after step input was turned on.
     */
    private boolean rewinding;
    private long rewindStepTime;
    private double rewindLastPosition;
    private int rewindSteps;
    /**
     * The keys the encoders hold. A release ends what the encoder started, keys shared by chords stay until the last.
     */
    private final KeyVoices voices;
    /**
     * What the encoders play in each mode.
     */
    private final Map<PlayMode, PlayLayout> layouts = new EnumMap<>(PlayMode.class);
    /**
     * The chords of the chords mode, kept in the document.
     */
    private final ChordSlots chordSlots = new ChordSlots();
    /**
     * The document setting holding the chords as text.
     */
    private SettableStringValue chordsSetting;
    private ControllerHost host;
    /**
     * The chords as text as last stored in or read from the document.
     */
    private String storedChordText = chordSlots.toText();
    /**
     * Texts of the chords sent to the document and since replaced by newer edits. Bitwig reports each value sent
     * back later, those reports must not undo the edits made meanwhile.
     */
    private final Deque<String> replacedChordTexts = new ArrayDeque<>();
    /**
     * True in the chord edit mode of the chords mode, entered by pressing the chords mode encoder again.
     */
    private boolean chordEdit;
    /**
     * The encoders of the chord edit mode, pressing plays a chord, holding it edits it.
     */
    private final Layer chordEditLayer;
    private final ChordGridPanel chordPanel = new ChordGridPanel();
    private final ChordSlotEditor chordEditor;
    /**
     * Per key: true while the selected track plays it.
     */
    private final boolean[] playingKeys = new boolean[128];
    private PlayMode mode = PlayMode.NOTES;
    private Layer currentSubLayer;
    private int octave = 3;
    private String trackName = "";
    private long scaleEditTime;
    /**
     * Per encoder 1-5: time of the last turn, its ring shows the value meanwhile.
     */
    private final long[] turnTime = new long[ENCODER_COUNT];
    /**
     * Velocity of the played notes, 1-127.
     */
    private int velocity = DEFAULT_VELOCITY;
    private final OxiViewControl viewControl;
    private final TurnGesture launchGesture = new TurnGesture();
    private final TurnGesture undoGesture = new TurnGesture();
    private final TurnGesture modeGesture = new TurnGesture();
    /**
     * A window on the whole focused clip, independent of the grid of the sequencer, for the chord capture.
     */
    private final Clip captureClip;
    private final ChordCapture chordCapture = new ChordCapture();
    private long captureTime;
    /**
     * True while the chords of the chords mode are kept inside the scale, see {@link ScaleLock}. Kept in the document.
     */
    private boolean scaleLock;
    private SettableBooleanValue scaleLockSetting;
    /**
     * The chords as stored, for the chord edit mode, which never locks them to the scale.
     */
    private final PlayLayout storedChords;
    /**
     * True if the undo encoder was last turned left, to undo, in the notes mode.
     */
    private boolean lastUndoDirection = true;
    private int pingValue;

    public PlayLayer(final Layers layers, final OxiViewControl viewControl, final OxiHwElements hwElements,
                     final OxiE16MidiProcessor midiProcessor, final LayerCollection layerCollection, final OxiSequencer sequencer) {
        super(layers, "PLAY_LAYER", layerCollection, midiProcessor.getScreen());
        this.noteInput = midiProcessor.getNoteInput();
        this.sequencer = sequencer;
        this.scale = sequencer.getScale();
        this.viewControl = viewControl;
        this.stepInputTool = viewControl.getStepInputTool();
        this.voices = new KeyVoices(new KeyVoices.KeySink() {
            @Override
            public void noteOn(final int key, final int velocity) {
                noteInput.sendRawMidiEvent(NOTE_ON, key, velocity);
            }

            @Override
            public void noteOff(final int key) {
                noteInput.sendRawMidiEvent(NOTE_OFF, key, 0);
            }
        }, ENCODER_COUNT);
        layouts.put(PlayMode.NOTES, new PlayLayout.Notes(scale));
        layouts.put(PlayMode.CHORDS, new PlayLayout.Chords(scale, chordSlots, () -> scaleLock));
        storedChords = new PlayLayout.Chords(scale, chordSlots);
        initChordSlotsSetting(midiProcessor.getHost());
        captureClip = viewControl.getCursorTrack()
                .createLauncherCursorClip("OXI_CHORD_CAPTURE", "Oxi Chord Capture", CAPTURE_WINDOW_STEPS, 128);
        captureClip.setStepSize(CAPTURE_STEP_SIZE);
        captureClip.scrollToStep(0);
        captureClip.addNoteStepObserver(this::handleCaptureNoteStep);
        captureClip.exists().markInterested();
        captureClip.getLoopStart().markInterested();
        captureClip.getLoopLength().markInterested();
        initScaleLockSetting(midiProcessor.getHost());
        // Two header rows on top, the notes in the tiny font at the bottom leave room in between
        screenConfig.setTitleAlignment(MatrixScreenConfiguration.TitleAlignment.TWO_ROWS);
        screenConfig.setTinyMatrix();
        screenConfig.setTitleIconLeft(OxiStaticImages.MINI_PLAY);
        shiftLayer.getScreenConfig().setTitleAlignment(MatrixScreenConfiguration.TitleAlignment.SEGMENTED);
        shiftLayer.getScreenConfig().setTitleIconLeft(OxiStaticImages.MINI_PLAY);
        for (final PlayMode playMode : PlayMode.values()) {
            modeLayers.put(playMode, new Layer(layers, "PLAY_" + playMode.name()));
        }
        chordEditLayer = new Layer(layers, "PLAY_CHORD_EDIT");
        // Created after the edit layer, so its slot layers override it
        chordEditor = new ChordSlotEditor(layers, chordSlots, scale, voices, chordPanel, this,
                () -> (octave + 2) * 12 + scale.getRootKey().get(), () -> velocity, slot -> storeChords());
        screenConfig.setChordGridPanel(chordPanel);
        midiProcessor.addPingListener(ping -> {
            pingValue = ping;
            chordEditor.tick();
        });
        currentSubLayer = modeLayers.get(mode);

        final OxiButton shiftButton = hwElements.getShiftButton();
        shiftButton.bindDelayedHold(this, this::initiateModeChange, this::handleShiftPressed, OxiButton.HOLD_TIME);

        for (int i = 0; i < ENCODER_COUNT; i++) {
            for (final PlayMode playMode : PlayMode.values()) {
                bindNoteEncoder(hwElements.getEncoders().get(i), i, modeLayers.get(playMode));
            }
            bindChordEditEncoder(hwElements.getEncoders().get(i), i);
        }
        configureShiftLayer(hwElements, viewControl);

        viewControl.getCursorTrack().playingNotes().addValueObserver(this::handlePlayingNotes);
        viewControl.getCursorTrack().name().addValueObserver(name -> {
            trackName = name;
            updateTitles();
        });
        scale.getScale().addValueObserver(s -> handleScaleChanged("Scale", scale.getName()));
        scale.getFilterOn().addValueObserver(on -> handleScaleChanged("Scale", scale.getName()));
        scale.getRootKey().addValueObserver(
                key -> handleScaleChanged("Root Key", SequencerScale.noteName(key, scale.usesFlats())));
        updateNoteDisplay();
        updateModeDisplay();
    }

    /**
     * The document setting of the chords of the chords mode, as text: the intervals of a chord in semitones separated
     * by commas, the 16 chords separated by semicolons, see {@link ChordSlots}.
     */
    private void initChordSlotsSetting(final ControllerHost host) {
        this.host = host;
        chordsSetting = host.getDocumentState()
                .getStringSetting("Chords", "Play", CHORD_SLOTS_TEXT_LENGTH, ChordSlots.DEFAULT_TEXT);
        ((Setting) chordsSetting).hide();
        chordsSetting.addValueObserver(this::handleChordsSettingChanged);
    }

    /**
     * A text typed into the setting or loaded with the project sets the chords. The report of a text sent by
     * {@link #storeChords()} changes nothing, the chords are already set.
     */
    private void handleChordsSettingChanged(final String text) {
        // TODO remove: diagnostics for chords not loaded from the document
        OxiE16ControlExtension.println("Chords setting reported (%d chars): %s", text.length(), text);
        if (text.equals(storedChordText) || replacedChordTexts.contains(text)) {
            OxiE16ControlExtension.println("  ignored, own or replaced text");
            return;
        }
        ((Setting) chordsSetting).hide();
        replacedChordTexts.clear();
        chordSlots.setText(text);
        storedChordText = chordSlots.toText();
        OxiE16ControlExtension.println("  applied: %s", storedChordText);
        updateNoteDisplay();
    }

    /**
     * Keeps the chords edited in the chord edit mode in the document.
     */
    private void storeChords() {
        final String text = chordSlots.toText();
        updateNoteDisplay();
        if (text.equals(storedChordText)) {
            return;
        }
        replacedChordTexts.addLast(storedChordText);
        if (replacedChordTexts.size() > MAX_REPLACED_CHORD_TEXTS) {
            replacedChordTexts.removeFirst();
        }
        storedChordText = text;
        try {
            chordsSetting.set(text);
        } catch (final RuntimeException exception) {
            host.errorln("Oxi E16: the chords could not be stored in the document: " + exception);
        }
    }

    /**
     * In the chord edit mode pressing an encoder plays its chord, holding it edits it, see {@link ChordSlotEditor}.
     * Turning does nothing but on the held encoder, none of the dials of the chords mode work.
     */
    private void bindChordEditEncoder(final OxiEncoder encoder, final int index) {
        chordEditor.bind(encoder, index, chordEditLayer);
        encoder.bindLight(chordEditLayer, () -> chordEditLight(index));
    }

    /**
     * As in the chords mode, the held chord white.
     */
    private InternalHardwareLightState chordEditLight(final int index) {
        if (index == chordEditor.getEditIndex()) {
            return PLAYING_COLOR;
        }
        final int[] keys = layout().keysOf(index, octave);
        if (keys.length == 0) {
            return OxiRgbColor.OFF;
        }
        return Arrays.stream(keys).allMatch(key -> playingKeys[key]) ? PLAYING_COLOR : mode.getDimColor();
    }

    private void bindNoteEncoder(final OxiEncoder encoder, final int index, final Layer layer) {
        encoder.bindIncrement(layer, inc -> turnNotesEncoder(index, inc));
        encoder.getPushButton().bindIsPressed(layer, pressed -> {
            if (pressed) {
                startNote(index);
            } else {
                stopNote(index);
            }
        });
        encoder.bindLight(layer, () -> noteLight(index));
    }

    // ----- Notes -----

    /**
     * Turning encoders 1-5 changes octave, root key, scale, track or velocity like in the shift layer, the ring
     * shows the value for a moment. Encoder 7 locks the chords to the scale (right) or unlocks them (left), encoder 13
     * switches between the notes and the chords mode.
     */
    private void turnNotesEncoder(final int index, final int inc) {
        if (index < DIAL_COUNT) {
            turnTime[index] = System.currentTimeMillis();
            turnDial(index, inc);
        } else if (index == PLAY_ENCODER) {
            turnTime[index] = System.currentTimeMillis();
            turnPlay(inc);
        } else if (index == OVERDUB_ENCODER) {
            turnTime[index] = System.currentTimeMillis();
            turnOverdub(inc);
        } else if (index == LOOP_LENGTH_ENCODER) {
            turnTime[index] = System.currentTimeMillis();
            loopLengthEditTime = System.currentTimeMillis();
            sequencer.incrementLoopLength(inc);
        } else if (index == STEP_INPUT_ENCODER) {
            turnTime[index] = System.currentTimeMillis();
            moveStepInput(inc, true);
        } else if (index == LAUNCH_ENCODER) {
            turnLaunch(inc);
        } else if (index == UNDO_ENCODER) {
            turnUndo(inc);
        } else if (index == MODE_TURN_ENCODER) {
            turnMode(inc);
        } else if (index == SCALE_LOCK_ENCODER) {
            turnTime[index] = System.currentTimeMillis();
            setScaleLock(inc > 0);
        }
    }

    /**
     * Turning right switches to the chords mode, turning left to the notes mode, once per turn, see
     * {@link TurnGesture}. Called from the active mode layer, so the layer of the new mode is activated right away.
     */
    private void turnMode(final int inc) {
        final int direction = modeGesture.turn(inc, System.currentTimeMillis());
        if (direction == 0) {
            return;
        }
        final PlayMode newMode = direction > 0 ? PlayMode.CHORDS : PlayMode.NOTES;
        if (newMode == mode) {
            notifyOverlay("Mode", mode.getDisplayName());
            return;
        }
        final Layer previousLayer = currentSubLayer;
        setMode(newMode);
        previousLayer.setIsActive(false);
        currentSubLayer.setIsActive(true);
    }

    /**
     * Turning right launches the focused clip, turning left stops the track, once per turn, see {@link TurnGesture}.
     * The ring shows the slot state for a moment.
     */
    private void turnLaunch(final int inc) {
        final long now = System.currentTimeMillis();
        turnTime[LAUNCH_ENCODER] = now;
        final int direction = launchGesture.turn(inc, now);
        if (direction > 0) {
            sequencer.launchClip();
            notifyOverlay("Clip", "Launch");
        } else if (direction < 0) {
            sequencer.stopClip();
            notifyOverlay("Clip", "Stop");
        }
    }

    /**
     * Turning left undoes, turning right redoes, once per turn, see {@link TurnGesture}. The ring shows for a moment
     * whether there is more to undo or redo in the turned direction.
     */
    private void turnUndo(final int inc) {
        final long now = System.currentTimeMillis();
        turnTime[UNDO_ENCODER] = now;
        lastUndoDirection = Integer.signum(inc) < 0;
        final int direction = undoGesture.turn(inc, now);
        if (direction < 0) {
            undo(viewControl.getApplication());
        } else if (direction > 0) {
            redo(viewControl.getApplication());
        }
    }

    // ----- Step input -----

    /**
     * Moves the step input cursor one grid step per turn. The overlay shows the new position once it is known, see
     * {@link #handleStepPositionChanged(double)}. In the notes mode a turn while step input is off turns it on, in
     * the shift layer it only tells that it is off.
     */
    private void moveStepInput(final int inc, final boolean activateWhenOff) {
        if (!stepInputTool.isActive().get()) {
            if (activateWhenOff) {
                activateStepInput();
            } else {
                notifyOverlay("Step Input", "Off");
            }
            return;
        }
        rewinding = false;
        stepEditTime = System.currentTimeMillis();
        for (int i = 0; i < Math.abs(inc); i++) {
            if (inc > 0) {
                stepInputTool.moveOneStepLater();
            } else {
                stepInputTool.moveOneStepEarlier();
            }
        }
    }

    /**
     * Selecting the step input tool shows and focuses the detail editor, step input ends by selecting the pointer
     * tool, the API has no other way to end it.
     */
    private void toggleStepInput() {
        if (stepInputTool.isActive().get()) {
            rewinding = false;
            stepActivateTime = 0;
            viewControl.getDetailEditor().pointerTool().select();
            notifyOverlay("Step Input", "Off");
        } else {
            activateStepInput();
        }
    }

    /**
     * Selects the step input tool, once it is active the cursor goes back to the start of the clip, see
     * {@link #handleStepInputActive(boolean)}.
     */
    private void activateStepInput() {
        if (stepInputTool.exists().get()) {
            stepActivateTime = System.currentTimeMillis();
            stepInputTool.select();
            notifyOverlay("Step Input", "On");
        } else {
            // The editor mode that is showing, the audio editor for instance, has no step input
            notifyOverlay("Step Input", "Not Available");
        }
    }

    private void handleStepInputActive(final boolean active) {
        updateStepInputCell();
        if (!active) {
            rewinding = false;
        } else if (stepActivateTime != 0 && System.currentTimeMillis() - stepActivateTime < STEP_ACTIVATE_TIME) {
            stepActivateTime = 0;
            startRewind();
        }
    }

    /**
     * The API cannot set the position of the cursor, so it steps back one grid step at a time until it is at the
     * start of the clip or stops moving. Each step waits for the new position, see
     * {@link #handleStepPositionChanged(double)}. The first step is made in any case as the position may not be
     * known yet when the tool becomes active.
     */
    private void startRewind() {
        rewinding = true;
        rewindSteps = 0;
        rewindLastPosition = Double.MAX_VALUE;
        stepBackOrFinish(Double.MAX_VALUE);
    }

    private void stepBackOrFinish(final double position) {
        if (position <= 0.0001 || rewindSteps >= MAX_REWIND_STEPS) {
            rewinding = false;
            return;
        }
        rewindSteps++;
        rewindStepTime = System.currentTimeMillis();
        stepInputTool.moveOneStepEarlier();
    }

    /**
     * While rewinding a new position earlier than the last one makes the next step back, the same or a later one
     * ends the rewind. A step at the start of the clip may not change the position at all, then the rewind times
     * out and the advance after the next entered note does not continue it. Otherwise only moves made with the
     * encoder show an overlay, not the advance after each entered note.
     */
    private void handleStepPositionChanged(final double position) {
        if (rewinding) {
            if (System.currentTimeMillis() - rewindStepTime < REWIND_STEP_TIME && position < rewindLastPosition) {
                rewindLastPosition = position;
                stepBackOrFinish(position);
                return;
            }
            rewinding = false;
        }
        if (stepInputTool.isActive().get()
                && System.currentTimeMillis() - stepEditTime < STEP_EDIT_TIME) {
            notifyOverlay("Step Input", viewControl.formatBeatTime(position, true));
        }
    }

    private void updateStepInputCell() {
        final OxiImage icon = stepInputTool.isActive().get()
                ? OxiStaticImages.STEP_INPUT_BUTTON_SELECT
                : OxiStaticImages.STEP_INPUT_BUTTON;
        shiftLayer.getScreenConfig().setIcon(STEP_INPUT_ENCODER / 4, STEP_INPUT_ENCODER % 4, icon);
    }

    /**
     * Turning right starts the transport, turning left stops it.
     */
    private void turnPlay(final int inc) {
        final Transport transport = viewControl.getTransport();
        if (inc > 0) {
            if (!transport.isPlaying().get()) {
                transport.play();
            }
            notifyOverlay("Transport", "Play");
        } else {
            transport.stop();
            notifyOverlay("Transport", "Stop");
        }
    }

    /**
     * Turning right turns the clip launcher overdub on, turning left off.
     */
    private void turnOverdub(final int inc) {
        viewControl.getTransport().isClipLauncherOverdubEnabled().set(inc > 0);
        notifyOverlay("Overdub", inc > 0 ? "On" : "Off");
    }

    /**
     * The dials of encoders 1-5, the same in the notes mode and in the shift layer.
     */
    private void turnDial(final int index, final int inc) {
        switch (index) {
            case OCTAVE_ENCODER -> changeOctave(inc);
            case SCALE_ENCODER -> {
                scaleEditTime = System.currentTimeMillis();
                turnScaleDial(inc);
            }
            case ROOT_ENCODER -> {
                scaleEditTime = System.currentTimeMillis();
                scale.getRootKey().increment(inc);
            }
            case TRACK_ENCODER -> selectTrack(inc);
            case VELOCITY_ENCODER -> changeVelocity(inc);
            default -> {
            }
        }
    }

    /**
     * Chromatic is the leftmost position of the scale dial: turning left from
     * the first scale turns the scale off, turning right from chromatic turns it on with the first scale.
     */
    private void turnScaleDial(final int inc) {
        if (!scale.getFilterOn().get()) {
            if (inc > 0) {
                scale.getScale().set(BitwigScale.fromIndex(0));
                scale.getFilterOn().set(true);
            }
        } else if (inc < 0 && scale.getScale().get().ordinal() == 0) {
            scale.getFilterOn().set(false);
        } else {
            scale.getScale().increment(inc);
        }
    }

    /**
     * The overlay shows the name of the new track once it is known, see {@link #updateCurrentTrack(String)}.
     */
    private void selectTrack(final int inc) {
        final CursorTrack cursorTrack = viewControl.getCursorTrack();
        if (inc > 0) {
            cursorTrack.selectNext();
        } else {
            cursorTrack.selectPrevious();
        }
        overlayTrackEventTime = System.currentTimeMillis();
        updateCurrentTrack(cursorTrack.name().get());
    }

    /**
     * Changes the velocity of the notes played from now on, a held note keeps its velocity.
     */
    private void changeVelocity(final int inc) {
        velocity = Math.max(1, Math.min(127, velocity + inc));
        updateTitles();
        velocityAddon.setText("V:%d".formatted(velocity));
        shiftLayer.getScreenConfig().markDirty();
        notifyOverlay("Velocity", Integer.toString(velocity));
    }

    /**
     * @return the value of a dial the ring shows for a moment after it was turned in the notes mode, null if none
     */
    private InternalHardwareLightState turnedValueLight(final int index) {
        if (System.currentTimeMillis() - turnTime[index] >= RING_VALUE_TIME) {
            return null;
        }
        return dialLight(index);
    }

    /**
     * @return the ring showing the value of a dial
     */
    private InternalHardwareLightState dialLight(final int index) {
        return switch (index) {
            case OCTAVE_ENCODER -> octaveLight();
            case SCALE_ENCODER -> new OxiRingScaleState(
                    OxiRgbColor.YELLOW, OxiRgbColor.PINK, scale.getMask(), scale.getRootKey().get());
            case ROOT_ENCODER -> new OxiRingNoteState(OxiRgbColor.OFF, OxiRgbColor.PINK,
                    1 << scale.getRootKey().get());
            case TRACK_ENCODER -> {
                final PageState tracks = viewControl.getTrackScroll().get();
                final double position = tracks.size() > 1 ? (double) tracks.index() / (tracks.size() - 1) : 0;
                yield new OxiRingPositionState(OxiRgbColor.OFF, viewControl.getCursorTrackColor().get(), position);
            }
            case VELOCITY_ENCODER -> new OxiRingFillState(OxiRgbColor.OFF, VELOCITY_COLOR, velocity / 127.0);
            case STEP_INPUT_ENCODER -> stepInputTool.isActive().get() ? STEP_INPUT_COLOR : STEP_INPUT_DIM;
            // The colors of the buttons in the shift layer, see OxiLayer
            case PLAY_ENCODER ->
                    viewControl.getTransport().isPlaying().get() ? OxiRgbColor.GREEN : OxiRgbColor.GREEN_DIM;
            case LOOP_LENGTH_ENCODER -> OxiRgbColor.YELLOW;
            case LAUNCH_ENCODER -> slotProgressLight(sequencer, viewControl, pingValue);
            case UNDO_ENCODER -> undoLight(viewControl.getApplication(), lastUndoDirection);
            case SCALE_LOCK_ENCODER -> scaleLock ? OxiRgbColor.YELLOW : OxiRgbColor.YELLOW_DIM;
            case OVERDUB_ENCODER ->
                    viewControl.getTransport().isClipLauncherOverdubEnabled().get() ? OxiRgbColor.RED : OxiRgbColor.RED_DIM;
            default -> OxiRgbColor.OFF;
        };
    }

    private InternalHardwareLightState octaveLight() {
        return new OxiRingPositionState(OxiRgbColor.OFF, OCTAVE_COLOR,
                (double) (octave - MIN_OCTAVE) / (MAX_OCTAVE - MIN_OCTAVE));
    }

    /**
     * @return what the encoders play, in the chord edit mode the chords as stored
     */
    private PlayLayout layout() {
        return chordEdit ? storedChords : layouts.get(mode);
    }

    /**
     * @return the key the encoder is built on, the root of a chord, -1 if it has none
     */
    private int keyOf(final int index) {
        return layout().rootOf(index, octave);
    }

    private void startNote(final int index) {
        voices.press(index, layout().keysOf(index, octave), velocity);
    }

    private void stopNote(final int index) {
        voices.release(index);
    }

    /**
     * Keeps track of the notes the selected track plays, whatever plays them.
     */
    private void handlePlayingNotes(final PlayingNote[] notes) {
        Arrays.fill(playingKeys, false);
        for (final PlayingNote note : notes) {
            playingKeys[note.pitch()] = true;
        }
    }

    private void stopAllNotes() {
        voices.releaseAll();
    }

    /**
     * Like the pads of other controllers the encoders light up with the notes the track plays, not with pressing:
     * playing keys are white, root keys in the color of the mode, the other keys dim white, encoders without key off.
     * A turned encoder 1-5 shows its value for a moment.
     */
    private InternalHardwareLightState noteLight(final int index) {
        final InternalHardwareLightState valueLight = turnedValueLight(index);
        if (valueLight != null) {
            return valueLight;
        }
        final int[] keys = layout().keysOf(index, octave);
        if (keys.length == 0) {
            return OxiRgbColor.OFF;
        }
        if (Arrays.stream(keys).allMatch(key -> playingKeys[key])) {
            return PLAYING_COLOR;
        }
        final int root = keyOf(index);
        return root != -1 && root % 12 == scale.getRootKey().get() ? mode.getColor() : KEY_COLOR;
    }

    /**
     * The cells show the names of the keys of their encoders.
     */
    private void updateNoteDisplay() {
        for (int i = 0; i < ENCODER_COUNT; i++) {
            screenConfig.setValue(i / 4, i % 4, layout().labelOf(i, octave));
        }
        updateTitles();
    }

    /**
     * The header rows show the track and the scale, then the mode icon, the velocity and the lowest key. The shift
     * title shows the track centered and the scale on the right, the mode by its icon.
     */
    private void updateTitles() {
        final String scaleName = scale.getFilterOn().get()
                ? "%s %s".formatted(SequencerScale.noteName(scale.getRootKey().get(), scale.usesFlats()),
                scale.getScale().get().getShortName())
                : "Chrom";
        final String track = StringUtil.shorten(trackName, 8);
        screenConfig.setHeaderRow(0, "", track, scaleName);
        final int lowest = keyOf(12);
        // The mode is shown by its icon
        screenConfig.setHeaderRow(1, "", "V:%d".formatted(velocity),
                lowest == -1 ? "" : SequencerScale.keyName(lowest, scale.usesFlats()));
        shiftLayer.getScreenConfig().setTitleSegments("", track, scaleName);
    }

    // ----- Shift layer -----

    private void handleShiftPressed(final boolean shiftPressed) {
        // A release while shift is held does not reach the mode layer
        stopAllNotes();
        chordEditor.reset();
        presses.clear();
        // The mode layers are created after the shift layer and would override its bindings
        currentSubLayer.setIsActive(!shiftPressed);
        shiftLayer.setIsActive(shiftPressed);
        shiftLayer.getScreenConfig().setActive(shiftPressed);
        screenConfig.setActive(!shiftPressed);
    }

    /**
     * Encoders 1-5 are the dials of the notes mode, their rings show the values and the cells the values in the small
     * font. A click on the scale dial turns the scale on and off.
     */
    private void configureShiftLayer(final OxiHwElements hwElements, final OxiViewControl viewControl) {
        final MatrixScreenConfiguration shiftScreen = shiftLayer.getScreenConfig();
        for (int i = 0; i < DIAL_COUNT; i++) {
            final int index = i;
            final OxiEncoder encoder = hwElements.getEncoders().get(i);
            if (i == TRACK_ENCODER) {
                // Also shows the name of the new track in the overlay
                setUpTrackNavigation(shiftLayer, encoder, viewControl, true);
                shiftScreen.setIcon(i / 4, i % 4, OxiStaticImages.TRK_NAV_ICON);
            } else {
                encoder.bindIncrement(shiftLayer, inc -> turnDial(index, inc));
                encoder.bindLight(shiftLayer, () -> dialLight(index));
            }
        }
        final OxiEncoder scaleEncoder = hwElements.getEncoders().get(SCALE_ENCODER);
        scaleEncoder.getPushButton().bindPressed(shiftLayer, () -> {
            scaleEditTime = System.currentTimeMillis();
            scale.getFilterOn().toggle();
        });
        for (final int index : new int[]{OCTAVE_ENCODER, ROOT_ENCODER, TRACK_ENCODER, VELOCITY_ENCODER}) {
            hwElements.getEncoders().get(index).getPushButton().bindPressed(shiftLayer, () -> {
            });
        }
        addValueCell(OCTAVE_ENCODER, octaveAddon);
        addValueCell(SCALE_ENCODER, scaleAddon);
        addValueCell(ROOT_ENCODER, rootAddon);
        addValueCell(VELOCITY_ENCODER, velocityAddon);
        velocityAddon.setText("V:%d".formatted(velocity));
        updateOctaveCell();
        updateScaleCell();
        configureModeSelection(hwElements);
        configureStepInput(hwElements.getEncoders().get(STEP_INPUT_ENCODER));
        // Pressing plays and toggles overdub like in the clip launcher, turning does nothing
        configureLoopLength(hwElements.getEncoders().get(LOOP_LENGTH_ENCODER));
        mapPlayFunction(hwElements.getEncoders().get(PLAY_ENCODER), viewControl, shiftLayer, 0);
        mapOverdubFunction(hwElements.getEncoders().get(OVERDUB_ENCODER), viewControl, shiftLayer, 0);
        hwElements.getEncoders().get(PLAY_ENCODER).bindEmptyIncrement(shiftLayer);
        hwElements.getEncoders().get(OVERDUB_ENCODER).bindEmptyIncrement(shiftLayer);
        configureSlotEncoder(shiftLayer, hwElements.getEncoders().get(LAUNCH_ENCODER), LAUNCH_ENCODER, sequencer,
                viewControl, () -> pingValue);
        configureUndoEncoder(shiftLayer, hwElements.getEncoders().get(UNDO_ENCODER), UNDO_ENCODER,
                viewControl.getApplication());
        configureCapture(hwElements.getEncoders().get(CAPTURE_ENCODER));
        configureScaleLock(hwElements.getEncoders().get(SCALE_LOCK_ENCODER));
        for (int i = DIAL_COUNT; i < ENCODER_COUNT; i++) {
            final boolean button = i == PLAY_ENCODER || i == OVERDUB_ENCODER || i == LOOP_LENGTH_ENCODER
                    || i == STEP_INPUT_ENCODER || i == LAUNCH_ENCODER || i == UNDO_ENCODER || i == CAPTURE_ENCODER
                    || i == SCALE_LOCK_ENCODER;
            final boolean modeEncoder = i >= FIRST_MODE_ENCODER && i < FIRST_MODE_ENCODER + PlayMode.values().length;
            if (!button && !modeEncoder) {
                hwElements.getEncoders().get(i).bindEmptyAll(shiftLayer);
            }
        }
    }

    // ----- Scale lock -----

    /**
     * The scale lock as a hidden document setting, off in a new project.
     */
    private void initScaleLockSetting(final ControllerHost host) {
        scaleLockSetting = host.getDocumentState().getBooleanSetting("Scale Lock", "Play", false);
        ((Setting) scaleLockSetting).hide();
        scaleLockSetting.addValueObserver(this::applyScaleLock);
    }

    private void applyScaleLock(final boolean locked) {
        if (locked == scaleLock) {
            return;
        }
        // A held chord ends with its own keys, see KeyVoices
        scaleLock = locked;
        updateNoteDisplay();
        updateScaleLockCell();
    }

    /**
     * Pressing turns the scale lock on and off, turning does nothing. The ring is yellow while locked and dim yellow
     * while not, the cell shows a closed or an open padlock.
     */
    private void configureScaleLock(final OxiEncoder encoder) {
        encoder.bindEmptyIncrement(shiftLayer);
        encoder.getPushButton().bindPressed(shiftLayer, this::toggleScaleLock);
        encoder.bindLight(shiftLayer, () -> dialLight(SCALE_LOCK_ENCODER));
        updateScaleLockCell();
    }

    private void toggleScaleLock() {
        setScaleLock(!scaleLock);
    }

    /**
     * Turns the scale lock on or off and keeps it in the document. In the notes and chords modes turning encoder 7
     * right locks and left unlocks, the ring shows the state for a moment.
     */
    private void setScaleLock(final boolean locked) {
        applyScaleLock(locked);
        scaleLockSetting.set(locked);
        notifyOverlay("Scale Lock", locked ? "On" : "Off");
    }

    /**
     * The cell of encoder 7 in the shift layer shows a closed or an open padlock.
     */
    private void updateScaleLockCell() {
        shiftLayer.getScreenConfig().setIcon(SCALE_LOCK_ENCODER / 4, SCALE_LOCK_ENCODER % 4,
                scaleLock ? OxiStaticImages.SCALE_LOCK_ON : OxiStaticImages.SCALE_LOCK_OFF);
        updateScaleLockBadge();
    }

    /**
     * In the chords mode both titles show a small closed or open padlock right of the mode icon. Not in the notes
     * mode, where the lock changes nothing, nor in the chord edit mode, which plays the chords as stored.
     */
    private void updateScaleLockBadge() {
        final OxiImage badge = mode != PlayMode.CHORDS || chordEdit ? null
                : scaleLock ? OxiStaticImages.MINI_LOCK_ON : OxiStaticImages.MINI_LOCK_OFF;
        screenConfig.setTitleIconBadge(badge);
        shiftLayer.getScreenConfig().setTitleIconBadge(badge);
    }

    // ----- Chord capture -----

    /**
     * Pressing captures the chords of the focused clip, turning does nothing. The ring is dim teal, bright for a
     * moment after a capture, the cell shows a viewfinder.
     */
    private void configureCapture(final OxiEncoder encoder) {
        encoder.bindEmptyIncrement(shiftLayer);
        encoder.getPushButton().bindPressed(shiftLayer, this::captureChords);
        encoder.bindLight(shiftLayer, () -> System.currentTimeMillis() - captureTime < CAPTURE_LIGHT_TIME
                ? PlayMode.CHORDS.getColor()
                : PlayMode.CHORDS.getDimColor());
        shiftLayer.getScreenConfig().setIcon(CAPTURE_ENCODER / 4, CAPTURE_ENCODER % 4, OxiStaticImages.CAPTURE_ICON);
    }

    private void handleCaptureNoteStep(final NoteStep noteStep) {
        final ChordCapture.State state = switch (noteStep.state()) {
            case NoteOn -> ChordCapture.State.NOTE_ON;
            case NoteSustain -> ChordCapture.State.NOTE_SUSTAIN;
            case Empty -> ChordCapture.State.EMPTY;
        };
        chordCapture.update(noteStep.x(), noteStep.y(), state, noteStep.offset());
    }

    /**
     * Overwrites the chord slots from slot 1 on with the chords of the loop of the focused clip, see
     * {@link ChordCapture}. Slots above the captured chords keep theirs. Switches to the chords mode, out of the chord
     * edit mode. Without chords nothing changes.
     */
    private void captureChords() {
        captureTime = System.currentTimeMillis();
        if (!captureClip.exists().get()) {
            notifyOverlay("Capture", "No Clip");
            return;
        }
        final List<int[]> chords = chordCapture.capture(captureClip.getLoopStart().get(),
                captureClip.getLoopLength().get(), CAPTURE_STEP_SIZE);
        if (chords.isEmpty()) {
            notifyOverlay("Capture", "No Chords Found");
            return;
        }
        chordEditor.reset();
        for (int slot = 0; slot < chords.size(); slot++) {
            chordSlots.setIntervals(slot, chords.get(slot));
        }
        storeChords();
        setChordEdit(false);
        if (mode != PlayMode.CHORDS) {
            setMode(PlayMode.CHORDS);
        }
        notifyOverlay("Capture", chords.size() == 1 ? "1 Chord" : "%d Chords".formatted(chords.size()));
    }

    /**
     * A click turns step input on and off, turning moves the cursor. The ring is bright while step input runs, the
     * cell shows footprints, inverted while it is on.
     */
    private void configureStepInput(final OxiEncoder encoder) {
        encoder.bindIncrement(shiftLayer, inc -> moveStepInput(inc, false));
        encoder.getPushButton().bindPressed(shiftLayer, this::toggleStepInput);
        encoder.bindLight(shiftLayer, () -> dialLight(STEP_INPUT_ENCODER));
        stepInputTool.isActive().addValueObserver(this::handleStepInputActive);
        stepInputTool.position().addValueObserver(this::handleStepPositionChanged);
        updateStepInputCell();
    }

    /**
     * As in the sequencer: turning changes the length by bars, turning while pressed by beats, a click doubles the
     * clip. The cell shows the number of pages of the sequencer, the overlay the new length.
     */
    private void configureLoopLength(final OxiEncoder encoder) {
        encoder.bindIncrement(shiftLayer, inc -> {
            loopLengthEditTime = System.currentTimeMillis();
            if (presses.isPressedTurn(LOOP_LENGTH_ENCODER)) {
                sequencer.incrementLoopLength(inc);
            } else {
                sequencer.incrementLoopLengthBars(inc);
            }
        });
        encoder.getPushButton().bindIsPressed(shiftLayer, pressed -> {
            if (presses.isClickRelease(pressed, LOOP_LENGTH_ENCODER)) {
                loopLengthEditTime = System.currentTimeMillis();
                sequencer.duplicateContent();
            }
        });
        encoder.bindLight(shiftLayer, () -> OxiRgbColor.YELLOW_DIM);
        sequencer.getLoopLength().addValueObserver(this::handleLoopLengthChanged);
        sequencer.getPageCount().addValueObserver(pages -> updateLoopLengthCell());
        updateLoopLengthCell();
    }

    /**
     * Only changes made with the encoder show an overlay, not the length of another clip that gets selected.
     */
    private void handleLoopLengthChanged(final double length) {
        if (System.currentTimeMillis() - loopLengthEditTime < LOOP_LENGTH_EDIT_TIME) {
            notifyOverlay("Clip Length", viewControl.formatBeatTime(length, false));
        }
    }

    private void updateLoopLengthCell() {
        final int pages = Math.max(1, sequencer.getPageCount().get());
        shiftLayer.getScreenConfig()
                .setValue(LOOP_LENGTH_ENCODER / 4, LOOP_LENGTH_ENCODER % 4, "P:%d".formatted(pages));
    }

    private void addValueCell(final int index, final CenteredTextCellAddon addon) {
        shiftLayer.getScreenConfig().getCell(index / 4, index % 4).addAddon(addon);
        shiftLayer.getScreenConfig().setValue(index / 4, index % 4, "");
    }

    /**
     * The scale is shared with the sequencer and follows the project. Changes made with the scale encoder or in
     * Bitwig while the scale is on show an overlay while the layer is active.
     */
    private void handleScaleChanged(final String title, final String value) {
        updateScaleCell();
        updateNoteDisplay();
        final boolean ownEdit = System.currentTimeMillis() - scaleEditTime < SCALE_EDIT_TIME;
        if (isActive() && (ownEdit || scale.getFilterOn().get())) {
            notifyOverlay(title, value);
        }
    }

    /**
     * The scale cell shows the short name of the scale, "Chrom" with the scale off, the root cell the root key.
     */
    private void updateScaleCell() {
        scaleAddon.setText(scale.getFilterOn().get() ? scale.getScale().get().getShortName() : "Chrom");
        rootAddon.setText(SequencerScale.noteName(scale.getRootKey().get(), scale.usesFlats()));
        shiftLayer.getScreenConfig().markDirty();
    }

    private void changeOctave(final int inc) {
        final int newOctave = Math.max(MIN_OCTAVE, Math.min(MAX_OCTAVE, octave + inc));
        if (newOctave != octave) {
            octave = newOctave;
            updateNoteDisplay();
            updateOctaveCell();
        }
        notifyOverlay("Octave", Integer.toString(octave));
    }

    private void updateOctaveCell() {
        octaveAddon.setText(octave == 0 ? "0" : "%+d".formatted(octave));
        shiftLayer.getScreenConfig().markDirty();
    }

    /**
     * Encoders 13 and up, the bottom row, select a mode by pressing.
     */
    private void configureModeSelection(final OxiHwElements hwElements) {
        final PlayMode[] playModes = PlayMode.values();
        for (int i = 0; i < playModes.length; i++) {
            final PlayMode playMode = playModes[i];
            final OxiEncoder encoder = hwElements.getEncoders().get(FIRST_MODE_ENCODER + i);
            encoder.bindIncrement(shiftLayer, inc -> {
            });
            encoder.getPushButton().bindPressed(shiftLayer, () -> selectMode(playMode));
            encoder.bindLight(shiftLayer, () -> playMode == mode ? playMode.getColor() : playMode.getDimColor());
        }
    }

    /**
     * Pressing the encoder of the current chords mode again toggles the chord edit mode, another mode ends it.
     */
    private void selectMode(final PlayMode newMode) {
        if (newMode == mode && newMode == PlayMode.CHORDS) {
            setChordEdit(!chordEdit);
            notifyOverlay("Mode", chordEdit ? "Chord Edit" : newMode.getDisplayName());
        } else if (newMode != mode) {
            setChordEdit(false);
            setMode(newMode);
        }
    }

    private void setMode(final PlayMode newMode) {
        stopAllNotes();
        mode = newMode;
        // While shift is held the mode layer stays inactive, it is activated on release
        currentSubLayer = modeLayers.get(newMode);
        updateNoteDisplay();
        updateModeDisplay();
        notifyOverlay("Mode", newMode.getDisplayName());
    }

    private void setChordEdit(final boolean edit) {
        if (edit == chordEdit) {
            return;
        }
        stopAllNotes();
        chordEditor.reset();
        chordEdit = edit;
        // While shift is held the layer stays inactive, it is activated on release
        currentSubLayer = edit ? chordEditLayer : modeLayers.get(mode);
        // The chord edit mode shows the chords as stored, not locked to the scale
        updateNoteDisplay();
        updateModeDisplay();
    }

    /**
     * @return icon of the mode for a grid cell, with a pencil in the chord edit mode
     */
    private OxiImage modeIcon(final PlayMode playMode) {
        return chordEdit && playMode == PlayMode.CHORDS ? OxiStaticImages.PLAY_MODE_CHORD_EDIT_LARGE
                : playMode.getIcon();
    }

    /**
     * The title bars show the icon of the mode, the shift grid the modes and inverts the current one.
     */
    private void updateModeDisplay() {
        final MatrixScreenConfiguration shiftScreen = shiftLayer.getScreenConfig();
        final OxiImage titleIcon = chordEdit ? OxiStaticImages.PLAY_MODE_CHORD_EDIT : mode.getTitleIcon();
        screenConfig.setTitleIconSecond(titleIcon);
        shiftScreen.setTitleIconSecond(titleIcon);
        updateScaleLockBadge();
        final PlayMode[] playModes = PlayMode.values();
        for (int i = 0; i < playModes.length; i++) {
            final int index = FIRST_MODE_ENCODER + i;
            shiftScreen.setIcon(index / 4, index % 4, modeIcon(playModes[i]));
            shiftScreen.getCell(index / 4, index % 4).setSelectionHeight(modeIcon(playModes[i]).heightPixel());
            shiftScreen.getCell(index / 4, index % 4).setSelected(playModes[i] == mode);
        }
        updateTitles();
        shiftScreen.markDirty();
    }

    @Override
    protected void onActivate() {
        super.onActivate();
        currentSubLayer.setIsActive(true);
    }

    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        presses.clear();
        stopAllNotes();
        chordEditor.reset();
        currentSubLayer.setIsActive(false);
        shiftLayer.setIsActive(false);
    }
}
