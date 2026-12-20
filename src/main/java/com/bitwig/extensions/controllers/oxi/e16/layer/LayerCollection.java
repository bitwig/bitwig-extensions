package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.HashMap;
import java.util.Map;

import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.di.Activate;
import com.bitwig.extensions.framework.di.Component;

@Component
public class LayerCollection {
    
    private Map<OxiLayerId, Layer> layerMap = new HashMap<>();
    private OxiLayerId currentLayer = OxiLayerId.MODE;
    private final OxiE16MidiProcessor midiProcessor;
    
    public LayerCollection(final Layers layers, OxiViewControl viewControl, OxiHwElements hwElements,
        OxiE16MidiProcessor midiProcessor) {
        this.midiProcessor = midiProcessor;
        final ModeControlLayer modeLayer = new ModeControlLayer(layers, hwElements, midiProcessor, this);
        layerMap.put(OxiLayerId.MODE, modeLayer);
        layerMap.put(OxiLayerId.MIXER, new MixerLayer(layers, viewControl, hwElements, midiProcessor, this));
        layerMap.put(
            OxiLayerId.TRACK_REMOTES,
            new TrackRemoteControlLayer(layers, viewControl, hwElements, midiProcessor, this));
        layerMap.put(OxiLayerId.REMOTES, new RemoteControlLayer(layers, viewControl, hwElements, midiProcessor, this));
        layerMap.put(OxiLayerId.LAUNCHER, new ClipLaunchingLayer(layers, viewControl, hwElements, midiProcessor, this));
        final SequencerLayer sequencerLayer =
            new SequencerLayer(layers, viewControl, hwElements, midiProcessor, this, viewControl.getTransport());
        layerMap.put(OxiLayerId.SEQUENCER, sequencerLayer);
        // Shares the scale with the sequencer, which keeps it in sync with the project, and edits the same clip
        layerMap.put(OxiLayerId.PLAY,
            new PlayLayer(layers, viewControl, hwElements, midiProcessor, this, sequencerLayer.getSequencer()));
        layerMap.put(OxiLayerId.STEM, new StemLayer(layers, viewControl, hwElements, midiProcessor, this));
    }
    
    @Activate
    public void activate() {
        switchLayer(OxiLayerId.MIXER);
    }
    
    public void switchLayer(OxiLayerId layerId) {
        if (currentLayer == layerId) {
            return;
        }
        final Layer selected = layerMap.get(currentLayer);
        selected.setIsActive(false);
        final Layer newLayer = layerMap.get(layerId);
        currentLayer = layerId;
        newLayer.setIsActive(true);
    }
    
    public void returnToMode() {
        switchLayer(OxiLayerId.MODE);
    }
    
    public void exitDawMode() {
        midiProcessor.exitDawMode();
    }
}
