package com.bitwig.extensions.controllers.oxi.e16.controls;

import java.util.function.Consumer;

import com.bitwig.extension.controller.api.HardwareActionBindable;
import com.bitwig.extension.controller.api.HardwareButton;
import com.bitwig.extension.controller.api.HardwareSurface;
import com.bitwig.extension.controller.api.MidiIn;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.framework.Layer;

public class OxiButton {
    
    /**
     * Time in ms a button has to be held to count as hold, a release before is a tap. The E16 itself uses 200 ms.
     */
    public static final long HOLD_TIME = 180;
    
    private final HardwareButton hwButton;
    protected OxiE16MidiProcessor midiProcessor;
    /** Incremented on every press and release, a scheduled hold only fires if it still matches. */
    private int holdGeneration;
    /** Click of the delayed hold binding whose press waits for its hold time, null if none. */
    private Runnable pendingClick;
    /** Hold action of the delayed hold binding whose hold is active, null if none. */
    private Consumer<Boolean> activeHold;
    
    public OxiButton(int noteNr, HardwareSurface surface, OxiE16MidiProcessor midiProcessor) {
        this("OXI_BUTTON_%02d".formatted(noteNr + 1), noteNr, surface, midiProcessor);
    }
    
    public OxiButton(String name, int noteNr, HardwareSurface surface, OxiE16MidiProcessor midiProcessor) {
        final MidiIn midiIn = midiProcessor.getMidiIn();
        this.hwButton = surface.createHardwareButton(name);
        this.midiProcessor = midiProcessor;
        hwButton.pressedAction().setPressureActionMatcher(midiIn.createNoteOnVelocityValueMatcher(0, noteNr));
        hwButton.releasedAction().setActionMatcher(midiIn.createNoteOffActionMatcher(0, noteNr));
        // Delayed holds are resolved on any release, also if the layer that got the press is no longer active
        hwButton.isPressed().addValueObserver(pressed -> {
            if (!pressed) {
                handleDelayedRelease();
            }
        });
    }
    
    public void bindIsPressed(final Layer layer, final Consumer<Boolean> handler) {
        layer.bind(hwButton, hwButton.pressedAction(), () -> handler.accept(true));
        layer.bind(hwButton, hwButton.releasedAction(), () -> handler.accept(false));
    }
    
    public void bindPressed(final Layer layer, final Runnable action) {
        layer.bind(hwButton, hwButton.pressedAction(), action);
    }
    
    public void bindPressed(final Layer layer, final HardwareActionBindable action) {
        layer.bind(hwButton, hwButton.pressedAction(), action);
    }
    
    public void bindRelease(final Layer layer, final Runnable action) {
        layer.bind(hwButton, hwButton.releasedAction(), action);
    }
    
    /**
     * Models following behavior. Pressing and Releasing the button within the given delay time executes the click
     * event.
     * Long Pressing the button invokes the holdAction with true and then the same action with false once released.
     *
     * @param layer       the layer
     * @param clickAction the action invoked if the button is pressed and release in less than the given delay time
     * @param holdAction  action called with true when the delay time expires and with false if released under this
     *                    condition
     * @param delayTime   the delay time
     */
    public void bindDelayedHold(final Layer layer, final Runnable clickAction, final Consumer<Boolean> holdAction,
        final long delayTime) {
        layer.bind(hwButton, hwButton.pressedAction(), () -> initiateHold(layer, clickAction, holdAction, delayTime));
        // The release is handled by the pressed observer, the binding keeps the release from lower layers
        layer.bind(hwButton, hwButton.releasedAction(), () -> {
        });
    }
    
    /**
     * Schedules the hold directly with the host, the timed events of the midi processor were only processed every
     * 50 ms, which would delay the hold by up to 50 ms. A hold whose layer was deactivated in the meantime doesn't
     * fire, the release then is neither a hold end nor a click.
     */
    private void initiateHold(final Layer layer, final Runnable clickAction, final Consumer<Boolean> holdAction,
        final long delayTime) {
        final int generation = ++holdGeneration;
        activeHold = null;
        pendingClick = clickAction;
        midiProcessor.getHost().scheduleTask(
            () -> {
                if (generation == holdGeneration) {
                    pendingClick = null;
                    if (layer.isActive()) {
                        activeHold = holdAction;
                        holdAction.accept(true);
                    }
                }
            }, delayTime);
    }
    
    /**
     * Ends the hold or runs the click of the binding that got the press, whichever layer is active now. A release
     * whose press went to a binding without delayed hold is ignored.
     */
    private void handleDelayedRelease() {
        holdGeneration++;
        final Consumer<Boolean> hold = activeHold;
        final Runnable click = pendingClick;
        activeHold = null;
        pendingClick = null;
        if (hold != null) {
            hold.accept(false);
        } else if (click != null) {
            click.run();
        }
    }
    
}
