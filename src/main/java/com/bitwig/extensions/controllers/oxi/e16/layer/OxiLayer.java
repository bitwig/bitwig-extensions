package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

import com.bitwig.extension.controller.api.Application;
import com.bitwig.extension.controller.api.CursorTrack;
import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extension.controller.api.SceneBank;
import com.bitwig.extension.controller.api.SettableBooleanValue;
import com.bitwig.extension.controller.api.TrackBank;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderRingScrollBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.MatrixCell;
import com.bitwig.extensions.controllers.oxi.e16.display.MatrixScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiImage;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiScreen;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.controllers.oxi.e16.display.SlotLaunchCellAddon;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.OxiSequencer;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SlotLaunchState;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingDirectionalFillState;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingFillState;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingPatternState;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.ValueObject;

public abstract class OxiLayer extends ScreenLayer implements ScreenOverlay {
    
    /** Maximum length of a clip name in the overlay of the slot selection. */
    private static final int SLOT_NAME_LENGTH = 16;
    private static final OxiRgbColor SLOT_PLAY_COLOR = OxiRgbColor.GREEN_MID;
    private static final OxiRgbColor SLOT_REC_COLOR = OxiRgbColor.RED_DIM;
    /** Semi bright orange of undo and redo, see {@link #undoLight}. */
    private static final OxiRgbColor UNDO_COLOR = new OxiRgbColor(22, 6, 0);
    private static final OxiRgbColor UNDO_UNAVAILABLE_COLOR = OxiRgbColor.ORANGE_DIM;

    /** True while undo is selected on the undo encoder of the shift layer, false for redo. */
    private boolean undoSelected = true;

    protected final LayerCollection layerCollection;
    protected long overlayEventTime = 0L;
    protected long overlayTrackEventTime = 0L;
    
    protected ScreenLayer shiftLayer;

    private static final int SELECT_ICON_OFFSET = 10;
    private static final int VIEW_ICON_OFFSET = 10;

    /**
     * Layers of the track encoders of the shift layers that are active while the encoder is pressed.
     */
    private final List<TrackViewLayer> trackViewLayers = new ArrayList<>();

    /**
     * @param layer the layer that is active while the track encoder is pressed
     * @param reset shows the icon of the track selection again
     */
    private record TrackViewLayer(Layer layer, Runnable reset) {
        void release() {
            layer.setIsActive(false);
            reset.run();
        }
    }
    
    public OxiLayer(final Layers layers, String name, LayerCollection layerCollection, OxiScreen screen) {
        super(layers, "%s_LAYER".formatted(name), screen);
        shiftLayer = new ScreenLayer(layers, "%_SHIFT_LAYER", screen);
        this.layerCollection = layerCollection;
    }
    
    protected void initiateModeChange() {
        layerCollection.returnToMode();
    }
    
    public void notifyOverlay(final List<String> elements) {
        getCurrentScreen().notifyOverlay(elements, elements.size() == 1);
    }
    
    public void notifyOverlay(final String... rows) {
        getCurrentScreen().notifyOverlay(List.of(rows), true);
    }
    
    public void notifyTitle(final String text) {
        getCurrentScreen().notifyTitlePopup(text);
    }

    public void holdTitle(final String text) {
        getCurrentScreen().holdTitlePopup(text);
    }

    public void clearTitle() {
        getCurrentScreen().clearTitlePopup();
    }

    protected ScreenConfiguration getCurrentScreen() {
        if (shiftLayer.isActive()) {
            return shiftLayer.getScreenConfig();
        }
        return screenConfig;
    }
    
    protected void updateTrackList(List<String> tracks) {
        if (System.currentTimeMillis() - overlayEventTime < 1000) {
            this.notifyOverlay(tracks);
        }
    }
    
    protected void updateCurrentTrack(String currentTrackName) {
        if (System.currentTimeMillis() - overlayTrackEventTime < 1000) {
            notifyOverlay("Selected Track", currentTrackName);
        }
    }
    
    protected void updateCurrentSceneName(String name) {
        if (!isActive()) {
            return;
        }
        if (System.currentTimeMillis() - overlayEventTime < 1000) {
            this.notifyOverlay("Scene", name);
        }
    }
    
    /**
     * The track encoder of a shift layer: turning selects the track, turning while pressed navigates the track
     * view. The cell shows the icon of what turning does.
     */
    protected void configureTrackEncoder(final ScreenLayer layer, final OxiEncoder encoder, final OxiViewControl viewControl,
        final MatrixCell cell, final OxiImage selectIcon, final OxiImage viewIcon) {
        configureTrackEncoder(layer, encoder, viewControl, (image, xOffset) -> {
            cell.setImage(image).setXOffset(xOffset);
            layer.getScreenConfig().markDirty();
        }, selectIcon, viewIcon);
    }

    /**
     * Like {@link #configureTrackEncoder(ScreenLayer, OxiEncoder, OxiViewControl, MatrixCell, OxiImage, OxiImage)}
     * for a shift layer whose page is shown by other screens: the icon is shown in the cell of the given row and
     * column of each of the screens.
     */
    protected void configureTrackEncoder(final Layer layer, final OxiEncoder encoder, final OxiViewControl viewControl,
        final List<MatrixScreenConfiguration> screens, final int row, final int col, final OxiImage selectIcon,
        final OxiImage viewIcon) {
        configureTrackEncoder(layer, encoder, viewControl, (image, xOffset) -> screens.forEach(screen -> {
            screen.getCell(row, col).setText(null).setImage(image).setXOffset(xOffset);
            screen.markDirty();
        }), selectIcon, viewIcon);
    }

    private interface IconDisplay {
        void show(OxiImage image, int xOffset);
    }

    private void configureTrackEncoder(final Layer layer, final OxiEncoder encoder, final OxiViewControl viewControl,
        final IconDisplay iconDisplay, final OxiImage selectIcon, final OxiImage viewIcon) {
        final Layer pressedLayer = new Layer(getLayers(), "%s_TRACK_VIEW".formatted(layer.getName()));
        final Runnable showSelect = () -> iconDisplay.show(selectIcon, SELECT_ICON_OFFSET);
        final TrackViewLayer trackViewLayer = new TrackViewLayer(pressedLayer, showSelect);
        trackViewLayers.add(trackViewLayer);
        showSelect.run();
        setUpTrackNavigation(layer, encoder, viewControl, true);
        setUpTrackBankNavigation(pressedLayer, viewControl, encoder);
        encoder.getPushButton().bindIsPressed(layer, pressed -> {
            if (pressed) {
                pressedLayer.setIsActive(true);
                iconDisplay.show(viewIcon, VIEW_ICON_OFFSET);
            } else {
                trackViewLayer.release();
            }
        });
    }

    /** Releases the pressed track encoders of the shift layers, see {@link #configureTrackEncoder}. */
    protected void releaseTrackViewLayers() {
        trackViewLayers.forEach(TrackViewLayer::release);
    }

    protected void setUpTrackNavigation(Layer layer, OxiEncoder enc4, OxiViewControl viewControl, boolean useOverlay) {
        final CursorTrack cursorTrack = viewControl.getCursorTrack();
        if (useOverlay) {
            cursorTrack.name().addValueObserver(this::updateCurrentTrack);
            enc4.bindIncrement(layer, inc -> scrollCursorTrack(inc, cursorTrack));
        } else {
            enc4.bindIncrement(
                layer, inc -> {
                    if (inc > 0) {
                        cursorTrack.selectNext();
                    } else {
                        cursorTrack.selectPrevious();
                    }
                    updateCurrentTrack(cursorTrack.name().get());
                });
        }
        layer.addBinding(new EncoderRingScrollBinding(
            viewControl.getTrackScroll(), enc4.getRingLED(), viewControl.getCursorTrackColor(), OxiRgbColor.WHITE_DIM,
            EncoderRingScrollBinding.Mode.POINT, 1));
    }
    
    private void scrollCursorTrack(final int inc, final CursorTrack cursorTrack) {
        if (inc > 0) {
            cursorTrack.selectNext();
        } else {
            cursorTrack.selectPrevious();
        }
        clockOverlayTime();
        updateCurrentTrack(cursorTrack.name().get());
    }
    
    private void clockOverlayTime() {
        overlayTrackEventTime = System.currentTimeMillis();
    }
    
    protected void setUpTrackBankNavigation(Layer layer, OxiViewControl viewControl, OxiEncoder trackNavEncoder) {
        viewControl.getTrackNameList().addChangeListener(this::updateTrackList);
        final TrackBank trackBank = viewControl.getTrackBank();
        
        trackNavEncoder.bindIncrement(layer, inc -> scrollTrackBank(inc, trackBank));
        
        layer.addBinding(new EncoderRingScrollBinding(
            viewControl.getTrackBankScroll(), trackNavEncoder.getRingLED(), new ValueObject<>(OxiRgbColor.BLUE_DIM),
            OxiRgbColor.WHITE_DIM, EncoderRingScrollBinding.Mode.SCROLL, 4));
    }
    
    protected void setSceneNavigation(Layer layer, OxiEncoder sceneNavEncoder, OxiViewControl viewControl,
        boolean showOverlay) {
        viewControl.getSceneState().addValueObserver(this::updateCurrentSceneName);
        
        final SceneBank sceneBank = viewControl.getFocusTrackBank().sceneBank();
        sceneNavEncoder.bindIncrement(
            layer, inc -> {
                sceneBank.scrollBy(inc);
                if (showOverlay) {
                    overlayEventTime = System.currentTimeMillis();
                }
            });
        sceneNavEncoder.getPushButton().bindPressed(
            layer, () -> {
                viewControl.launchFocusScene();
                overlayEventTime = System.currentTimeMillis();
                notifyOverlay("Launch Scene", viewControl.getSceneState().get());
            });
        layer.addBinding(new EncoderRingScrollBinding(
            viewControl.getSceneScroll(), sceneNavEncoder.getRingLED(), new ValueObject<>(OxiRgbColor.ORANGE_DIM),
            OxiRgbColor.WHITE_DIM, EncoderRingScrollBinding.Mode.SCROLL, 4)
            .withFlash(viewControl.getSceneLaunchFlash(), OxiRgbColor.GREEN));
    }
    
    private void scrollTrackBank(final int inc, final TrackBank trackBank) {
        trackBank.scrollBy(inc);
        overlayEventTime = System.currentTimeMillis();
    }
    
    protected void mapOverdubFunction(OxiEncoder encoder, OxiViewControl viewControl, final ScreenLayer layer,
        int xOffset) {
        MatrixScreenConfiguration screenConfig = layer.getScreenConfig();
        SettableBooleanValue clipLauncherOverdubEnabled = viewControl.getTransport().isClipLauncherOverdubEnabled();
        
        encoder.getPushButton().bindPressed(layer, () -> clipLauncherOverdubEnabled.toggle());
        encoder.bindLight(layer, () -> clipLauncherOverdubEnabled.get() ? OxiRgbColor.RED : OxiRgbColor.RED_DIM);
        MatrixCell cell = screenConfig.getCell(2, 2).setImage(OxiStaticImages.OVERDUB_BUTTON).setXOffset(xOffset);
        clipLauncherOverdubEnabled.addValueObserver(active -> {
            cell.setImage(active ? OxiStaticImages.OVERDUB_BUTTON_SELECT : OxiStaticImages.OVERDUB_BUTTON);
            screenConfig.markDirty();
        });
    }
    
    protected void mapPlayFunction(OxiEncoder encoder, OxiViewControl viewControl, final ScreenLayer layer,
        int xOffset) {
        mapPlayFunction(encoder, viewControl, layer, 2, 3, xOffset);
    }

    /**
     * The play encoder: pressing starts the transport, the ring is green while it plays. The cell of the given row
     * and column shows the play icon.
     */
    protected void mapPlayFunction(OxiEncoder encoder, OxiViewControl viewControl, final ScreenLayer layer,
        final int row, final int col, int xOffset) {
        encoder.getPushButton().bindPressed(layer, () -> viewControl.getTransport().play());
        encoder.bindLight(
            layer, () -> viewControl.getTransport().isPlaying().get() ? OxiRgbColor.GREEN : OxiRgbColor.GREEN_DIM);
        layer.getScreenConfig().getCell(row, col).setImage(OxiStaticImages.PLAY_BUTTON).setXOffset(xOffset);
    }

    /**
     * The slot encoder of the shift layers: turning moves back and forth through the slots of the track, empty ones
     * included. Pressing stops a playing clip and launches the selected slot otherwise, an empty slot gets an empty
     * clip of one bar that is launched. The ring shows the state like the clip launcher, a playing clip as progress
     * ring, see {@link #slotProgressLight}. The icon shows the symbol of what pressing does.
     */
    protected void configureSlotEncoder(final ScreenLayer layer, final OxiEncoder encoder, final int index,
        final OxiSequencer sequencer, final OxiViewControl viewControl, final IntSupplier ping) {
        encoder.bindIncrement(layer, inc -> selectClip(sequencer, inc));
        encoder.getPushButton().bindPressed(layer, sequencer::toggleClipPlaying);
        encoder.bindLight(layer, () -> slotProgressLight(sequencer, viewControl, ping.getAsInt()));
        final MatrixCell cell = layer.getScreenConfig().getCell(index / 4, index % 4);
        cell.addAddon(new SlotLaunchCellAddon(() -> sequencer.getLaunchState().isRunning()));
        layer.getScreenConfig().setValue(index / 4, index % 4, "");
        sequencer.addLaunchStateListener(layer.getScreenConfig()::markDirty);
    }

    /**
     * Like {@link #slotLight}, but a clip playing with the transport running fills the ring in green from the top
     * with its progress over the dimmed clip color, like the clip launcher.
     */
    protected static InternalHardwareLightState slotProgressLight(final OxiSequencer sequencer,
        final OxiViewControl viewControl, final int ping) {
        if (sequencer.getLaunchState() == SlotLaunchState.PLAYING && viewControl.getTransport().isPlaying().get()) {
            return new OxiRingFillState(sequencer.getSlotColor().dim(), SLOT_PLAY_COLOR,
                viewControl.getCursorClipProgress(), OxiRingFillState.TOP_LED);
        }
        return slotLight(sequencer, viewControl, ping);
    }

    /**
     * The state of the focused slot like the clip launcher: the color of the clip, blinking while a launch or stop
     * is queued, green while playing, red while recording.
     */
    protected static OxiRgbColor slotLight(final OxiSequencer sequencer, final OxiViewControl viewControl,
        final int ping) {
        final OxiRgbColor color = sequencer.getSlotColor();
        final boolean first = ping % 8 < 4;
        final boolean fastFirst = ping % 4 < 2;
        return switch (sequencer.getLaunchState()) {
            case EMPTY, IDLE -> color;
            case QUEUED -> fastFirst ? color : OxiRgbColor.OFF;
            case STOP_QUEUED -> fastFirst ? SLOT_PLAY_COLOR : color;
            case STOPPING -> SLOT_PLAY_COLOR;
            case PLAYING -> viewControl.getTransport().isPlaying().get() && !first ? color : SLOT_PLAY_COLOR;
            case RECORD_QUEUED -> first ? SLOT_REC_COLOR : OxiRgbColor.OFF;
            case RECORDING -> first ? SLOT_REC_COLOR : color;
        };
    }

    /**
     * The undo encoder of the shift layers: turning left selects undo, turning right redo, without executing. A tap
     * executes the selected one. The cell shows the icon of the selected one, the ring its half, see
     * {@link #undoLight}.
     */
    protected void configureUndoEncoder(final ScreenLayer layer, final OxiEncoder encoder, final int index,
        final Application application) {
        encoder.bindIncrement(layer, inc -> {
            if (inc != 0) {
                undoSelected = inc < 0;
                updateUndoIcon(layer, index);
            }
        });
        encoder.getPushButton().bindPressed(layer, () -> {
            if (undoSelected) {
                undo(application);
            } else {
                redo(application);
            }
        });
        encoder.bindLight(layer, () -> undoLight(application, undoSelected));
        updateUndoIcon(layer, index);
    }

    private void updateUndoIcon(final ScreenLayer layer, final int index) {
        layer.getScreenConfig().setIcon(index / 4, index % 4,
            undoSelected ? OxiStaticImages.UNDO_ICON : OxiStaticImages.REDO_ICON);
    }

    /**
     * The left half of the ring for undo, the right half for redo, in orange, the other half off. Semi bright while
     * there is something to undo or redo, dim if not.
     */
    protected static InternalHardwareLightState undoLight(final Application application, final boolean undo) {
        final boolean available = undo ? application.canUndo().get() : application.canRedo().get();
        final OxiRgbColor color = available ? UNDO_COLOR : UNDO_UNAVAILABLE_COLOR;
        final int half = OxiRingPatternState.RING_LEDS / 2;
        return new OxiRingDirectionalFillState(OxiRgbColor.OFF, color, undo ? -half : half);
    }

    protected void undo(final Application application) {
        if (application.canUndo().get()) {
            application.undo();
            notifyOverlay("Undo");
        }
    }

    protected void redo(final Application application) {
        if (application.canRedo().get()) {
            application.redo();
            notifyOverlay("Redo");
        }
    }

    private void selectClip(final OxiSequencer sequencer, final int inc) {
        final int slot = sequencer.selectClip(inc);
        if (slot != -1) {
            final String name = sequencer.getSlotClipName(slot);
            if (name.isEmpty()) {
                notifyOverlay("Clip", "Slot %d%s".formatted(slot + 1, sequencer.isSlotEmpty(slot) ? " - empty" : ""));
            } else {
                notifyOverlay("Slot %d".formatted(slot + 1), StringUtil.shorten(name, SLOT_NAME_LENGTH));
            }
        }
    }
}
