package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.List;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extension.controller.api.Stem;
import com.bitwig.extension.controller.api.StemBank;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.display.StemCell;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingBipolarState;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingFillState;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.BasicStringValue;

/**
 * The stems of the project, one per encoder from the top left to the bottom right: turning changes the volume,
 * pressing mutes and pressing with SHIFT soloes the stem.
 */
public class StemLayer extends OxiLayer {
    
    private static final int COLUMNS = 4;
    /** The encoder that scrolls the stems while SHIFT is held. */
    private static final int SCROLL_ENCODER = 3;
    /** Maximum length of a stem name in the overlay. */
    private static final int OVERLAY_NAME_LENGTH = 14;
    private static final String TITLE = "Stem";
    private static final String SOLO_TITLE = "Stem Solo";
    
    private final StemBank stemBank;
    /** Active while SHIFT is held. */
    private final Layer soloLayer;
    
    public StemLayer(final Layers layers, final OxiViewControl viewControl, final OxiHwElements hwElements,
        final OxiE16MidiProcessor midiProcessor, final LayerCollection layerCollection) {
        super(layers, "STEM", layerCollection, midiProcessor.getScreen());
        soloLayer = new Layer(layers, "STEM_SOLO_LAYER");
        stemBank = viewControl.getStemBank();
        screenConfig.setTitle(TITLE);
        screenConfig.setTitleIcon(OxiStaticImages.MINI_STEM);
        
        hwElements.getShiftButton()
            .bindDelayedHold(this, this::initiateModeChange, this::handleShiftPressed, OxiButton.HOLD_TIME);
        
        final List<OxiEncoder> encoders = hwElements.getEncoders();
        for (int i = 0; i < stemBank.getSizeOfBank(); i++) {
            bindStem(stemBank.getItemAt(i), encoders.get(i), i);
        }
        
        stemBank.itemCount().markInterested();
        stemBank.scrollPosition().addValueObserver(this::showScrollPosition);
        encoders.get(SCROLL_ENCODER).bindIncrement(soloLayer, this::scrollStems);
    }
    
    private void bindStem(final Stem stem, final OxiEncoder encoder, final int index) {
        final StemCell cell = new StemCell(screenConfig.getCell(index / COLUMNS, index % COLUMNS));
        final BasicStringValue overlayName = new BasicStringValue("");
        stem.name().addValueObserver(name -> {
            cell.setName(name);
            overlayName.set(StringUtil.shorten(name, OVERLAY_NAME_LENGTH));
            screenConfig.markDirty();
        });
        stem.exists().addValueObserver(exists -> {
            cell.setExists(exists);
            screenConfig.markDirty();
        });
        stem.mute().addValueObserver(muted -> {
            cell.setMuted(muted);
            screenConfig.markDirty();
        });
        stem.solo().addValueObserver(soloed -> {
            cell.setSoloed(soloed);
            screenConfig.markDirty();
        });
        stem.volume().value().markInterested();
        stem.volume().value().getOrigin().markInterested();
        
        encoder.bindParameter(this, stem.volume(), overlayName, "Vol", this);
        encoder.bindLight(this, () -> getRingState(stem));
        encoder.getPushButton().bindPressed(this, () -> stem.mute().toggle());
        encoder.getPushButton().bindPressed(soloLayer, () -> stem.solo().toggle());
    }
    
    private static InternalHardwareLightState getRingState(final Stem stem) {
        if (!stem.exists().get()) {
            return OxiRgbColor.OFF;
        }
        return ringState(stem.volume().value().get(), stem.volume().value().getOrigin().get(), stem.mute().get(),
            stem.solo().get());
    }
    
    /**
     * The volume in orange while muted, yellow while soloed and cyan otherwise, over the same color dimmed, so that
     * the state shows at any volume.
     *
     * @param origin the normalized volume the ring fills from, shown at the top of the ring. Each side has half of
     *               the ring, also when the origin is not in the middle. 0 fills the ring from the start.
     */
    static InternalHardwareLightState ringState(final double volume, final double origin, final boolean muted,
        final boolean soloed) {
        final OxiRgbColor color = muted ? OxiRgbColor.ORANGE : soloed ? OxiRgbColor.YELLOW : OxiRgbColor.CYAN;
        final OxiRgbColor background =
            muted ? OxiRgbColor.ORANGE_DIM : soloed ? OxiRgbColor.YELLOW_DIM : OxiRgbColor.CYAN_DIM;
        if (origin <= 0 || origin >= 1) {
            return new OxiRingFillState(background, color, volume);
        }
        final double range = volume < origin ? origin : 1 - origin;
        return new OxiRingBipolarState(background, color, (volume - origin) / range);
    }
    
    /** Scrolls by rows, so that the stems stay in their columns. */
    private void scrollStems(final int inc) {
        if (stemBank.itemCount().get() > stemBank.getSizeOfBank()) {
            stemBank.scrollBy(inc * COLUMNS);
        }
    }
    
    private void showScrollPosition(final int position) {
        if (isActive()) {
            final int count = stemBank.itemCount().get();
            final int last = Math.min(position + stemBank.getSizeOfBank(), count);
            notifyOverlay("Stems", "%d-%d of %d".formatted(position + 1, last, count));
        }
    }
    
    private void handleShiftPressed(final boolean pressed) {
        soloLayer.setIsActive(pressed);
        screenConfig.setTitle(pressed ? SOLO_TITLE : TITLE);
    }
    
    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        handleShiftPressed(false);
    }
}
