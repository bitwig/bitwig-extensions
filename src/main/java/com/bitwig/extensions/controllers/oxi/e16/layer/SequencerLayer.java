package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.EnumMap;
import java.util.Map;

import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.SettableEnumValue;
import com.bitwig.extension.controller.api.SettableRangedValue;
import com.bitwig.extension.controller.api.Transport;
import com.bitwig.extensions.controllers.oxi.e16.DrumPadNames;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderRingScrollBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.ChordGridPanel;
import com.bitwig.extensions.controllers.oxi.e16.display.MatrixScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.controllers.oxi.e16.display.StepBarCellAddon;
import com.bitwig.extensions.controllers.oxi.e16.display.TwoLineCellAddon;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingScaleState;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingNoteState;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingPositionState;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.ChordGrid;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.ChordStepHandler;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.CopyModeHandler;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.ModeSelection;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.NoteModeHandler;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.NoteValueModeHandler;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.OccurrenceModeHandler;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.OverlayText;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.RecurrenceModeHandler;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.RepeatModeHandler;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.StepModeContext;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.StepModeHandler;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.StepNavigation;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.StepPressTracker;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteSettings;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteValueEditor;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.OxiSequencer;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SequencerScale;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.ValueSet;
import com.bitwig.extensions.controllers.oxi.e16.values.PageState;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.BasicIntegerValue;
import com.bitwig.extensions.framework.values.BitwigScale;
import com.bitwig.extensions.framework.values.ValueObject;

public class SequencerLayer extends OxiLayer implements ScreenOverlay {
    
    private static final int PAGE_ENCODER = 0;
    private static final int FOCUS_NOTE_ENCODER = 1;
    private static final int SCENE_ENCODER = 2;
    private static final int TRACK_ENCODER = 3;
    private static final int SCALE_ENCODER = 4;
    private static final int UNDO_ENCODER = 5;
    private static final int GRID_ENCODER = 6;
    private static final int LOOP_LENGTH_ENCODER = 7;
    /** Encoder of the first mode in the shift layer, the mode encoders of {@link ModeSelection} follow. */
    private static final int FIRST_MODE_ENCODER = 8;

    /** Maximum length of a drum pad name in the title bar, a grid cell and the overlay. */
    private static final int TITLE_PAD_LENGTH = 6;
    private static final int CELL_PAD_LENGTH = 5;
    
    private final OxiSequencer sequencer;
    private final SequencerScale sequencerScale;
    private final NoteValueEditor valueEditor;
    private final DrumPadNames drumPadNames;
    private final OxiViewControl viewControl;
    private long loopLengthEditTime = 0L;
    /** Current page and page count for the page encoder ring. */
    private final ValueObject<PageState> pageState = new ValueObject<>(new PageState(0, 1));
    /** Key of new notes: the lowest note of the step last pressed or transposed. */
    private final BasicIntegerValue focusNote = new BasicIntegerValue(60);
    /** Click or turn of the step encoders, and of the scale and focus note encoders in the shift layer. */
    private final StepPressTracker presses = new StepPressTracker(16);
    
    private final Map<SequencerMode, Layer> modeLayers = new EnumMap<>(SequencerMode.class);
    /** What the step encoders do in each mode. */
    private final Map<SequencerMode, StepModeHandler> modeHandlers = new EnumMap<>(SequencerMode.class);
    private final StepModeContext stepContext;
    /** Shows the notes of a held step of the chord sequencer in place of the step cells. */
    private final ChordGridPanel chordPanel = new ChordGridPanel();
    private ChordGrid chordGrid;
    /** Copy mode, its buffer is shown in the header. */
    private CopyModeHandler copyHandler;
    private final TwoLineCellAddon scaleAddon = new TwoLineCellAddon();
    /** Marks the steps with notes in a lane. */
    private final StepBarCellAddon[] stepBars = new StepBarCellAddon[16];
    /** Melody or lane sequencer, a lane only shows and edits the focus note. */
    private final ValueObject<SequencerType> sequencerType = new ValueObject<>(SequencerType.MELODY);
    /** Melody or chord, the type an instrument without drum pads switches back to. */
    private SequencerType lastMelodicType = SequencerType.MELODY;
    /** True while a change of scale or root key made in Bitwig is applied. */
    private boolean projectScaleChange;
    /** The current mode and the modes shown by the mode encoders of the shift layer. */
    private final ModeSelection modes = new ModeSelection();
    private String trackName = "";
    private Layer currentSubLayer;
    private int pingValue;
    /** Degrees the page was transposed since shift was pressed. */
    private int transposeTotal;
    /** Steps the clip was shifted since shift was pressed. */
    private int clipShiftTotal;

    public static final String SCALE_MODE_CHROMATIC = "Chromatic";
    public static final String SCALE_MODE_SCALE = "Scale";

    public SequencerLayer(final Layers layers, OxiViewControl viewControl, final OxiHwElements hwElements,
        final OxiE16MidiProcessor midiProcessor, final LayerCollection layerCollection, Transport transport) {
        super(layers, "SEQUENCER_LAYER", layerCollection, midiProcessor.getScreen());
        this.viewControl = viewControl;
        midiProcessor.addPingListener(ping -> {
            pingValue = ping;
            if (chordGrid != null) {
                chordGrid.tick();
            }
        });
        screenConfig.setTitleAlignment(MatrixScreenConfiguration.TitleAlignment.TWO_ROWS_FRAMED);
        screenConfig.setCompactMatrix();
        for (int i = 0; i < stepBars.length; i++) {
            stepBars[i] = new StepBarCellAddon();
            screenConfig.getCell(i / 4, i % 4).addAddon(stepBars[i]);
        }
        shiftLayer.getScreenConfig().setTitleAlignment(MatrixScreenConfiguration.TitleAlignment.CENTER);
        shiftLayer.getScreenConfig().setTitle("Settings");
        for (final SequencerMode seqMode : SequencerMode.values()) {
            modeLayers.put(seqMode, new Layer(layers, seqMode.name()));
        }
        final OxiButton shiftButton = hwElements.getShiftButton();
        shiftButton.bindDelayedHold(this, this::initiateModeChange, this::handleShiftPressed, OxiButton.HOLD_TIME);
        drumPadNames = viewControl.getDrumPadNames();
        drumPadNames.setChangeListener(this::handlePadNamesChanged);
        sequencer = new OxiSequencer(viewControl, 16);
        sequencerScale = sequencer.getScale();
        valueEditor = sequencer.getValueEditor();
        initScaleModeSetting(midiProcessor.getHost());
// The chord grid shows the values of its edits, their overlays would hide it
        final ScreenOverlay stepOverlay = rows -> {
            if (!chordPanel.isVisible()) {
                notifyOverlay(rows);
            }
        };
        stepContext = new StepModeContext(sequencer, valueEditor, sequencer.getNoteSettings(), sequencerScale,
            stepOverlay, presses, drumPadNames, focusNote, sequencerType, () -> pingValue);
        createModeHandlers(layers);
        sequencer.setStepChangeListener(this::updateStepDisplay);
        sequencer.setClipInfoListener(this::updateHeader);
        viewControl.getCursorTrack().name().addValueObserver(name -> {
            trackName = name;
            updateHeader();
        });
        sequencer.getLoopLength().addValueObserver(this::handleLoopLenChanged);
        sequencer.getPagePosition().addValueObserver(page -> updatePagePosition());
        sequencer.getPageCount().addValueObserver(pages -> updatePagePosition());
        sequencer.getGridValue().addValueObserver(grid -> updatePagePosition());
        
        for (int i = 0; i < 16; i++) {
            final int index = i;
            final OxiEncoder encoder = hwElements.getEncoders().get(index);
            encoder.getPushButton().bindPressed(this, () -> stepContext.placeStep(index));
            encoder.bindLight(this, () -> stepContext.stepLight(index));
            modeHandlers.forEach((seqMode, handler) -> handler.bind(encoder, index, modeLayers.get(seqMode)));
            // The slots of the chord grid, used by all modes of the chord sequencer
            chordGrid.bind(encoder, index);
        }
        currentSubLayer = modeLayers.get(modes.getMode());
        configureShiftLayer(hwElements, viewControl);
        bindProjectScale(transport);
        updatePagePosition();
    }

    /**
     * Creates the handlers of the modes, after the mode layers so the recurrence slot layers override them.
     */
    private void createModeHandlers(final Layers layers) {
        final StepNavigation navigation = new StepNavigation(stepContext, this::scrollPage);
        copyHandler = new CopyModeHandler(stepContext, navigation, this::updateHeader);
        screenConfig.setChordGridPanel(chordPanel);
        chordGrid = new ChordGrid(stepContext, layers, chordPanel, this);
        for (final SequencerMode seqMode : SequencerMode.values()) {
            final StepModeHandler handler = switch (seqMode) {
                case NOTE -> new NoteModeHandler(stepContext, navigation, chordGrid);
                case COPY -> copyHandler;
                case RECURRENCE -> new RecurrenceModeHandler(stepContext, layers);
                case REPEAT -> new RepeatModeHandler(stepContext);
                case OCCURRENCE -> new OccurrenceModeHandler(stepContext);
                default -> NoteValueModeHandler.create(stepContext, seqMode);
            };
            final boolean ownGrid = seqMode == SequencerMode.NOTE || seqMode == SequencerMode.COPY;
            modeHandlers.put(seqMode, ownGrid ? handler : new ChordStepHandler(stepContext, handler, chordGrid));
        }
    }

    /**
     * The document setting of chromatic or scale mode, it follows the scale filter of the sequencer and the play mode
     * and sets it when the project is loaded.
     */
    private void initScaleModeSetting(final ControllerHost host) {
        final SettableEnumValue scaleMode = host.getDocumentState().getEnumSetting(
            "Scale mode", "Scale", new String[] {SCALE_MODE_CHROMATIC, SCALE_MODE_SCALE}, SCALE_MODE_CHROMATIC);
        scaleMode.addValueObserver(value -> sequencerScale.getFilterOn().set(SCALE_MODE_SCALE.equals(value)));
        sequencerScale.getFilterOn().addValueObserver(on -> {
            final String value = on ? SCALE_MODE_SCALE : SCALE_MODE_CHROMATIC;
            if (!value.equals(scaleMode.get())) {
                scaleMode.set(value);
            }
        });
    }

    /**
     * Ends the edits in progress of all modes.
     */
    private void resetModeHandlers() {
        modeHandlers.values().forEach(StepModeHandler::reset);
    }
    
    private void handleShiftPressed(boolean shiftPressed) {
        // A release while shift is held does not reach the note mode layer
        presses.clear();
        resetModeHandlers();
        if (shiftPressed) {
            transposeTotal = 0;
            clipShiftTotal = 0;
        }
        // The sub layers are created after the shift layer and would override its bindings
        currentSubLayer.setIsActive(!shiftPressed);
        shiftLayer.setIsActive(shiftPressed);
        shiftLayer.getScreenConfig().setActive(shiftPressed);
        screenConfig.setActive(!shiftPressed);
    }
    
    /**
     * A melody step shows its note, a chord step its name or lowest note with a dot. A lane step would show the same note
     * on every step, so a step with the focus note shows a filled bar instead, a step with only other notes an
     * outlined bar and an empty step nothing.
     */
    private void updateStepDisplay(final int index) {
        final boolean lane = sequencerType.get() == SequencerType.LANE;
        final String label = sequencerType.get() == SequencerType.CHORD
            ? sequencer.getChordLabel(index)
            : sequencer.getStepLabel(index);
        final StepBarCellAddon.Bar bar;
        if (!lane) {
            bar = StepBarCellAddon.Bar.NONE;
        } else if (!label.isEmpty()) {
            bar = StepBarCellAddon.Bar.FILLED;
        } else {
            bar = sequencer.hasOtherNotes(index) ? StepBarCellAddon.Bar.OUTLINE : StepBarCellAddon.Bar.NONE;
        }
        stepBars[index].setBar(bar);
        screenConfig.setValue(index / 4, index % 4, lane ? "" : label);
        chordGrid.refresh(index);
    }
    
    private void handleLoopLenChanged(final double length) {
        updatePagePosition();
        // Only show the overlay for changes made with the encoder, not when another clip gets selected
        if (System.currentTimeMillis() - loopLengthEditTime < 500) {
            notifyOverlay("Clip Length", viewControl.formatBeatTime(length, false));
        }
    }
    
    private void configureShiftLayer(final OxiHwElements hwElements, final OxiViewControl viewControl) {
        configureModeSelection(hwElements);
        final OxiEncoder trackEncoder = hwElements.getEncoders().get(TRACK_ENCODER);
        setUpTrackNavigation(shiftLayer, trackEncoder, viewControl, true);
        trackEncoder.getPushButton().bindPressed(shiftLayer, () -> {
        });
        shiftLayer.getScreenConfig().setIcon(TRACK_ENCODER / 4, TRACK_ENCODER % 4, OxiStaticImages.TRK_NAV_ICON);
        configureScaleSelection(hwElements);
        configureGridSelection(hwElements);
        configureClipNavigation(hwElements);
        configureSceneNavigation(hwElements);
        configureUndoEncoder(shiftLayer, hwElements.getEncoders().get(UNDO_ENCODER), UNDO_ENCODER,
            viewControl.getApplication());
        updateModeDisplay();
    }

    /**
     * The slot encoder, see {@link OxiLayer#configureSlotEncoder}.
     */
    private void configureSceneNavigation(final OxiHwElements hwElements) {
        configureSlotEncoder(shiftLayer, hwElements.getEncoders().get(SCENE_ENCODER), SCENE_ENCODER, sequencer,
            viewControl, () -> pingValue);
    }

    /**
     * Encoders 9-16 select a mode by pressing, pressing the encoder of the current mode steps to its next mode.
     * Turning an encoder changes the values of all notes in the mode it shows, the current mode stays.
     */
    private void configureModeSelection(final OxiHwElements hwElements) {
        for (int i = 0; i < modes.size(); i++) {
            final int modeIndex = i;
            final OxiEncoder encoder = hwElements.getEncoders().get(FIRST_MODE_ENCODER + i);
            encoder.bindIncrement(shiftLayer, inc -> {
                final boolean pressed = presses.isPressedTurn(FIRST_MODE_ENCODER + modeIndex);
                final SequencerMode shown = modes.getShown(modeIndex);
                switch (shown) {
                    case NOTE -> {
                        if (!stepContext.isLane()) {
                            transposePage(inc, pressed);
                        }
                    }
                    case OFFSET -> shiftClip(inc);
                    case DURATION -> changeAllDurations(inc, pressed);
                    case RANDOM -> changeAllChances(inc);
                    case VELOCITY, RELEASE_VELOCITY, VELOCITY_SPREAD -> changeAllVelocities(shown, inc);
                    case TIMBRE, PRESSURE -> changeAllExpressions(shown, inc);
                    case REPEAT -> changeAllRepeatValues(inc, pressed);
                    case REPEAT_CURVE, REPEAT_VELOCITY, REPEAT_VELOCITY_CURVE -> changeAllBipolar(shown, inc);
                    default -> {
                        // Copy, recurrence and occurrence have no change of all notes
                    }
                }
            });
            // A tap (press and release within the click time) selects the mode
            encoder.getPushButton().bindIsPressed(shiftLayer, pressed -> {
                if (presses.isClickRelease(pressed, FIRST_MODE_ENCODER + modeIndex)) {
                    setMode(modes.press(modeIndex));
                }
            });
            encoder.bindLight(shiftLayer, () -> {
                final SequencerMode seqMode = modes.getShown(modeIndex);
                return seqMode == modes.getMode() ? seqMode.getColor() : seqMode.getDimColor();
            });
        }
    }

    /**
     * Transposes all notes of the page by scale degrees, while pressed by octaves. The overlay shows the amount.
     */
    private void transposePage(final int inc, final boolean octaves) {
        if (sequencer.transposePage(inc, octaves)) {
            // An octave counts as the number of degrees of the scale
            transposeTotal += octaves ? inc * Integer.bitCount(sequencer.getScale().getMask()) : inc;
            notifyOverlay("Transpose", "%+d".formatted(transposeTotal));
        }
    }

    /**
     * Shifts all notes of the clip by steps, in a lane the notes of the focus note. The overlay shows the steps since
     * shift was pressed.
     */
    private void shiftClip(final int inc) {
        if (sequencer.shiftClip(inc)) {
            clipShiftTotal += inc;
            notifyOverlay("Shift Steps", clipShiftTotal == 0 ? "0" : "%+d".formatted(clipShiftTotal));
        }
    }

    /**
     * Changes the duration of all notes of the page, in a lane the notes of the focus note. The overlay shows the
     * range of the new durations, a single value if they are all the same.
     *
     * @param fine true while the encoder is pressed, changes in 1/32 steps instead of quarter steps
     */
    private void changeAllDurations(final int inc, final boolean fine) {
        final double[] range = valueEditor.changeAllDurations(inc, fine);
        if (range != null) {
            notifyOverlay("All Lengths",
                OverlayText.durationRange(range[0], range[1], sequencer.getGridValue().getDisplayValue()));
        }
    }
    
    /**
     * Changes the chance of all notes of the page, in a lane the notes of the focus note. The overlay shows the
     * range of the new chances, a single value if they are all the same.
     */
    private void changeAllChances(final int inc) {
        final double[] range = valueEditor.changeAllChances(inc);
        if (range != null) {
            notifyOverlay("All Chance", OverlayText.percentRange(range[0], range[1]));
        }
    }
    
    /**
     * Changes the repeats of all notes of the page or the clip, in a lane the notes of the focus note. The overlay
     * shows the range of the new repeats, a single value if they are all the same.
     *
     * @param fast true while the encoder is pressed, changes in bigger steps
     */
    private void changeAllRepeatValues(final int inc, final boolean fast) {
        final double[] range = valueEditor.changeAllRepeatValues(inc, fast);
        if (range != null) {
            final String low = NoteSettings.repeatText((int) Math.round(range[0]));
            final String high = NoteSettings.repeatText((int) Math.round(range[1]));
            notifyOverlay("All Repeats", low.equals(high) ? low : "%s - %s".formatted(low, high));
        }
    }

    /**
     * Changes a bipolar value (the repeat curves and the repeat velocity end) of all notes of the page or the clip,
     * in a lane the notes of the focus note. The overlay shows the range of the new values in signed percent.
     */
    private void changeAllBipolar(final SequencerMode mode, final int inc) {
        final double[] range = valueEditor.changeAllValues(mode.getNoteValue(), inc);
        if (range != null) {
            notifyOverlay("All " + mode.getOverlayName(), signedRange(range));
        }
    }

    private static String signedRange(final double[] range) {
        final String low = OverlayText.signedPercent(range[0]);
        final String high = OverlayText.signedPercent(range[1]);
        return low.equals(high) ? low : "%s - %s".formatted(low, high);
    }

    /**
     * Changes the timbre or the pressure of all notes of the page or the clip, in a lane the notes of the focus
     * note. The overlay shows the range of the new values in percent, the timbre with its sign, a single value if
     * they are all the same.
     */
    private void changeAllExpressions(final SequencerMode mode, final int inc) {
        final double[] range = valueEditor.changeAllValues(mode.getNoteValue(), inc);
        if (range != null) {
            final String text = mode == SequencerMode.TIMBRE
                ? signedRange(range)
                : OverlayText.percentRange(range[0], range[1]);
            notifyOverlay("All " + mode.getOverlayName(), text);
        }
    }

    /**
     * Changes the velocity of all notes of the page, in a lane the notes of the focus note. The overlay shows the
     * range of the new velocities (1-127), a single value if they are all the same.
     */
    private void changeAllVelocities(final SequencerMode mode, final int inc) {
        final double[] range = valueEditor.changeAllValues(mode.getNoteValue(), inc);
        if (range != null) {
            final long low = Math.max(1, Math.round(range[0] * 127));
            final long high = Math.max(1, Math.round(range[1] * 127));
            notifyOverlay("All " + mode.getOverlayName(), low == high ? Long.toString(low) : "%d - %d".formatted(low, high));
        }
    }
    
    private void configureScaleSelection(final OxiHwElements hwElements) {
        final OxiEncoder scaleEncoder = hwElements.getEncoders().get(SCALE_ENCODER);
        scaleEncoder.bindIncrement(shiftLayer, this::changeScaleOrRoot);
        scaleEncoder.getPushButton().bindIsPressed(shiftLayer, pressed -> {
            if (presses.isClickRelease(pressed, SCALE_ENCODER)) {
                sequencerScale.getFilterOn().toggle();
            }
        });
        // Bright with the scale filter on, dim with it off
        scaleEncoder.bindLight(shiftLayer, () -> {
            final boolean on = sequencerScale.getFilterOn().get();
            return new OxiRingScaleState(on ? OxiRgbColor.WHITE : OxiRgbColor.WHITE_DIM,
                on ? OxiRgbColor.ORANGE : OxiRgbColor.ORANGE_DIM, sequencerScale.getMask(),
                sequencerScale.getRootKey().get());
        });
        configureFocusNote(hwElements);

        shiftLayer.getScreenConfig().getCell(SCALE_ENCODER / 4, SCALE_ENCODER % 4).addAddon(scaleAddon);
        sequencerScale.getScale().addValueObserver(scale -> handleScaleChanged());
        sequencerScale.getFilterOn().addValueObserver(on -> handleScaleChanged());
        sequencerScale.getRootKey().addValueObserver(this::handleRootKeyChanged);
        updateScaleCell();
    }
    
    /**
     * Scale and root key follow the ones of the project in Bitwig and change them. Bitwig has no chromatic scale, so
     * the scale filter of the sequencer is not part of the project.
     */
    private void bindProjectScale(final Transport transport) {
        final SettableRangedValue scaleValue = transport.scale().value();
        final SettableRangedValue rootValue = transport.rootKey().value();
        scaleValue.addValueObserver(BitwigScale.COUNT,
            index -> fromProject(() -> sequencerScale.getScale().set(BitwigScale.fromIndex(index))));
        rootValue.addValueObserver(12,
            key -> fromProject(() -> sequencerScale.getRootKey().set(Math.floorMod(key, 12))));
        // A value that came from the project is not written back, the echo could chase a newer change forever
        sequencerScale.getScale().addValueObserver(scale -> {
            if (!projectScaleChange) {
                scaleValue.set(scale.ordinal(), BitwigScale.COUNT);
            }
        });
        sequencerScale.getRootKey().addValueObserver(key -> {
            if (!projectScaleChange) {
                rootValue.set(key, 12);
            }
        });
    }

    /**
     * Applies a change of scale or root key made in Bitwig, see {@link #showScaleChange()}.
     */
    private void fromProject(final Runnable change) {
        projectScaleChange = true;
        try {
            change.run();
        } finally {
            projectScaleChange = false;
        }
    }
    
    /**
     * @return false for a change made in Bitwig while the scale is off, it does not affect the sequencer
     */
    private boolean showScaleChange() {
        return !projectScaleChange || sequencerScale.getFilterOn().get();
    }
    
    /**
     * Selects the sequencer type only, the focus note is selected elsewhere. Turning steps through the types once
     * per turn, see {@link TurnGesture}, a press steps to the next. The ring is fully lit in the color of the type,
     * the cell shows the name of the type above its icon.
     */
    private void configureFocusNote(final OxiHwElements hwElements) {
        final OxiEncoder focusEncoder = hwElements.getEncoders().get(FOCUS_NOTE_ENCODER);
        final TurnGesture typeGesture = new TurnGesture();
        focusEncoder.bindIncrement(shiftLayer, inc -> {
            final int direction = typeGesture.turn(inc, System.currentTimeMillis());
            if (direction != 0) {
                stepSequencerType(direction);
            }
        });
        focusEncoder.getPushButton().bindPressed(shiftLayer, () -> stepSequencerType(1));
        focusEncoder.bindLight(shiftLayer, () -> sequencerType.get().getColor());
        focusNote.addValueObserver(this::handleFocusNoteChanged);
        sequencerType.addValueObserver(this::handleSequencerTypeChanged);
        // A drum machine as first instrument switches to the lane sequencer, any other instrument back to the last
        // melodic type. The type can still be changed by hand until the next change.
        viewControl.getPrimaryDevice().hasDrumPads()
            .addValueObserver(hasPads -> sequencerType.set(hasPads ? SequencerType.LANE : lastMelodicType));
        updateFocusCell();
        updateSequencerTypeDisplay();
    }

    private void stepSequencerType(final int direction) {
        final SequencerType[] types = SequencerType.values();
        final int index = Math.floorMod(sequencerType.get().ordinal() + direction, types.length);
        sequencerType.set(types[index]);
    }

    /**
     * @return the shortened name of the pad of the focus note, the key name for an empty pad or without drum device
     */
    private String focusLabel(final int maxLength) {
        return drumPadNames.getLabel(focusNote.get(), maxLength);
    }
    
    private void handlePadNamesChanged() {
        updateFocusCell();
        updatePagePosition();
    }
    
    private void handleFocusNoteChanged(final int key) {
        updateFocusCell();
        updatePagePosition();
        updateLaneKey();
    }

    private void handleSequencerTypeChanged(final SequencerType type) {
        if (type.isMelodic()) {
            lastMelodicType = type;
        }
        resetModeHandlers();
        updateLaneKey();
        for (int i = 0; i < stepBars.length; i++) {
            updateStepDisplay(i);
        }
        updateSequencerTypeDisplay();
        notifyOverlay("Type", type.getDisplayName());
    }

    /**
     * The lane follows the focus note.
     */
    private void updateLaneKey() {
        sequencer.setLaneKey(sequencerType.get() == SequencerType.LANE ? focusNote.get() : -1);
    }

    /**
     * The focus cell and both title bars show the icon of the sequencer type.
     */
    private void updateSequencerTypeDisplay() {
        final SequencerType type = sequencerType.get();
        screenConfig.setTitleIconLeft(type.getIcon());
        updateHeader();
        updateFocusCell();
    }

    private void updateFocusCell() {
        shiftLayer.getScreenConfig()
            .setIcon(FOCUS_NOTE_ENCODER / 4, FOCUS_NOTE_ENCODER % 4, sequencerType.get().getIcon());
    }

    /**
     * Turning changes the scale, turning while pressed the root key. With the scale filter off, turning first turns
     * it on with the current scale.
     */
    private void changeScaleOrRoot(final int inc) {
        if (presses.isPressedTurn(SCALE_ENCODER)) {
            sequencerScale.getRootKey().increment(inc);
        } else if (!sequencerScale.getFilterOn().get()) {
            sequencerScale.getFilterOn().set(true);
        } else {
            sequencerScale.getScale().increment(inc);
        }
    }
    
    private void configureGridSelection(final OxiHwElements hwElements) {
        final ValueSet gridValue = sequencer.getGridValue();
        final OxiEncoder gridEncoder = hwElements.getEncoders().get(GRID_ENCODER);
        gridEncoder.bindIncrement(shiftLayer, gridValue::increment);
        gridEncoder.getPushButton().bindPressed(shiftLayer, () -> {
        });
        gridEncoder.bindLight(
            shiftLayer, () -> new OxiRingPositionState(OxiRgbColor.OFF, OxiRgbColor.WHITE,
                (double) gridValue.getSelectedIndex() / gridValue.size()));
        gridValue.addValueObserver(this::handleGridChanged);
        updateGridCell(gridValue.getDisplayValue());
    }
    
    /**
     * The loop length encoder changes the length by bars, turning while pressed by beats, a click doubles the clip.
     * The page encoder scrolls the pages, pressing moves to the next page and from the last back to the first.
     */
    private void configureClipNavigation(final OxiHwElements hwElements) {
        final OxiEncoder loopLengthEncoder = hwElements.getEncoders().get(LOOP_LENGTH_ENCODER);
        loopLengthEncoder.bindIncrement(shiftLayer, this::changeLoopLength);
        loopLengthEncoder.getPushButton().bindIsPressed(shiftLayer, pressed -> {
            if (presses.isClickRelease(pressed, LOOP_LENGTH_ENCODER)) {
                doubleClipContent();
            }
        });
        // Dim white, bright while pressed
        loopLengthEncoder.bindLight(shiftLayer,
            () -> presses.pressedTime(LOOP_LENGTH_ENCODER) >= 0 ? OxiRgbColor.WHITE : OxiRgbColor.WHITE_DIM);
        
        final OxiEncoder pageEncoder = hwElements.getEncoders().get(PAGE_ENCODER);
        pageEncoder.bindIncrement(shiftLayer, this::scrollPage);
        pageEncoder.getPushButton().bindPressed(shiftLayer, this::nextPage);
        shiftLayer.addBinding(new EncoderRingScrollBinding(
            pageState, pageEncoder.getRingLED(), new ValueObject<>(OxiRgbColor.WHITE_MID), OxiRgbColor.WHITE_DIM,
            EncoderRingScrollBinding.Mode.SCROLL, 1));
    }
    
    private void changeLoopLength(final int inc) {
        loopLengthEditTime = System.currentTimeMillis();
        if (presses.isPressedTurn(LOOP_LENGTH_ENCODER)) {
            sequencer.incrementLoopLength(inc);
        } else {
            sequencer.incrementLoopLengthBars(inc);
        }
    }
    
    private void doubleClipContent() {
        // The resulting length change shows the new length in the overlay
        loopLengthEditTime = System.currentTimeMillis();
        sequencer.duplicateContent();
    }
    
    private void scrollPage(final int inc) {
        final int page = sequencer.getPagePosition().get();
        sequencer.scrollPage(inc);
        notifyPageChange(page);
    }
    
    private void nextPage() {
        final int page = sequencer.getPagePosition().get();
        sequencer.nextPageWrapping();
        notifyPageChange(page);
    }
    
    private void notifyPageChange(final int oldPage) {
        if (oldPage != sequencer.getPagePosition().get()) {
            notifyOverlay("Position", viewControl.formatBeatTime(sequencer.getPageStart(), true));
        }
    }
    
    /**
     * Title bars show the focus note and grid resolution centered and the current page of the clip, the clip navigation cells the clip
     * length in pages and the page. Beat times are only shown in the overlays.
     */
    private void updatePagePosition() {
        final int pages = Math.max(1, sequencer.getPageCount().get());
        final int page = sequencer.getPagePosition().get() + 1;
        pageState.set(new PageState(page - 1, pages));
        updateHeader();
        final MatrixScreenConfiguration shiftScreen = shiftLayer.getScreenConfig();
        shiftScreen.setValue(LOOP_LENGTH_ENCODER / 4, LOOP_LENGTH_ENCODER % 4, "P:%d".formatted(pages));
        shiftScreen.setValue(PAGE_ENCODER / 4, PAGE_ENCODER % 4, "%d/%d".formatted(page, pages));
    }
    
    /**
     * The two header rows of the sequencer screen: focus note, grid and page above, mode and track with clip below.
     * In copy mode a full buffer takes the place of the mode name.
     */
    private void updateHeader() {
        final int pages = Math.max(1, sequencer.getPageCount().get());
        final int page = sequencer.getPagePosition().get() + 1;
        final SequencerMode mode = modes.getMode();
        final String bufferLabel = copyHandler.getBufferLabel();
        final String modeText = mode == SequencerMode.COPY && bufferLabel != null
            ? "Buf:" + bufferLabel
            : mode.getHeaderName();
        // Row 1: sequencer type icon, edit mode text, edit mode icon
        screenConfig.setHeaderRow(0, "", modeText, "");
        // Row 2: position/page, focus note, base note and scale (grid resolution in lane mode)
        final String right = sequencerType.get() == SequencerType.LANE
            ? sequencer.getGridValue().getDisplayValue()
            : scaleLabel();
        screenConfig.setHeaderRow(1, "%d/%d".formatted(page, pages), focusLabel(TITLE_PAD_LENGTH), right);
    }
    
    /**
     * @return the base note and the short scale name, "Chrom" with the scale filter off
     */
    private String scaleLabel() {
        if (!sequencerScale.getFilterOn().get()) {
            return "Chrom";
        }
        return "%s %s".formatted(
            SequencerScale.noteName(sequencerScale.getRootKey().get(), sequencerScale.usesFlats()),
            sequencerScale.getScale().get().getShortName());
    }

    private void handleGridChanged(final String grid) {
        updateGridCell(grid);
        notifyOverlay("Grid", grid);
    }
    
    private void updateGridCell(final String grid) {
        shiftLayer.getScreenConfig().setValue(GRID_ENCODER / 4, GRID_ENCODER % 4, grid);
    }
    
    private void handleScaleChanged() {
        updateScaleCell();
        if (showScaleChange()) {
            notifyOverlay("Scale", sequencerScale.getName());
        }
    }

    private void handleRootKeyChanged(final int rootKey) {
        updateScaleCell();
        if (showScaleChange()) {
            notifyOverlay("Root Key", SequencerScale.noteName(rootKey));
        }
    }

    /**
     * The scale cell shows the root key above the short name of the scale, only "Chromatic" over both lines with the
     * scale filter off.
     */
    private void updateScaleCell() {
        if (sequencerScale.getFilterOn().get()) {
            scaleAddon.setLines(SequencerScale.noteName(sequencerScale.getRootKey().get()),
                sequencerScale.getScale().get().getShortName());
        } else {
            scaleAddon.setLines("Chro", "matic");
        }
        updateHeader();
        shiftLayer.getScreenConfig().markDirty();
    }

    private void setMode(final SequencerMode newMode) {
        final SequencerMode oldMode = modes.getMode();
        if (!modes.select(newMode)) {
            return;
        }
        resetModeHandlers();
        modeHandlers.get(oldMode).exit();
        // While shift is held the mode layer stays inactive, it is activated on release
        currentSubLayer = modeLayers.get(newMode);
        updateModeDisplay();
        notifyOverlay("Edit", newMode.getOverlayName());
    }
    
    /**
     * The title bars show the current mode, the shift grid shows the shown mode of each mode encoder and inverts it
     * if it is the current mode.
     */
    private void updateModeDisplay() {
        final MatrixScreenConfiguration shiftScreen = shiftLayer.getScreenConfig();
        final SequencerMode mode = modes.getMode();
        updateHeader();
        screenConfig.setTitleIconSecond(mode.getTitleIcon());
        for (int i = 0; i < modes.size(); i++) {
            final int index = FIRST_MODE_ENCODER + i;
            final SequencerMode seqMode = modes.getShown(i);
            shiftScreen.setIcon(index / 4, index % 4, seqMode.getIcon());
            shiftScreen.getCell(index / 4, index % 4).setSelectionHeight(seqMode.getIcon().heightPixel());
            shiftScreen.getCell(index / 4, index % 4).setSelected(seqMode == mode);
        }
        shiftScreen.markDirty();
    }
    
    /**
     * @return the sequencer, its scale follows the scale and root key of the project
     */
    public OxiSequencer getSequencer() {
        return sequencer;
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
        resetModeHandlers();
        currentSubLayer.setIsActive(false);
        shiftLayer.setIsActive(false);
    }
}
