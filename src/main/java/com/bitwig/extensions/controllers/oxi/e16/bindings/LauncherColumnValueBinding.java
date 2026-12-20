package com.bitwig.extensions.controllers.oxi.e16.bindings;

import com.bitwig.extension.controller.api.HardwareBinding;
import com.bitwig.extension.controller.api.LauncherColumnBankItem;
import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extension.controller.api.RelativeHardwareKnob;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.framework.Binding;

/**
 * Binds an encoder to the value of a launcher column: the volume while the column is a track, the automated parameter
 * while it is an automation lane. Turning shows the value in the overlay.
 */
public class LauncherColumnValueBinding extends Binding<RelativeHardwareKnob, LauncherColumnBankItem> {
    
    private static final int NAME_LENGTH = 14;
    
    private final ScreenOverlay overlay;
    private final Parameter volume;
    private final Parameter laneParameter;
    /** Null while the binding is inactive. */
    private HardwareBinding hwBinding;
    
    public LauncherColumnValueBinding(final RelativeHardwareKnob source, final LauncherColumnBankItem target,
        final ScreenOverlay overlay) {
        super(source, target);
        this.overlay = overlay;
        this.volume = target.track().volume();
        this.laneParameter = target.automationLane().parameter();
        target.name().markInterested();
        volume.displayedValue().markInterested();
        laneParameter.displayedValue().markInterested();
        target.isAutomationLane().addValueObserver(isLane -> {
            if (hwBinding != null) {
                bind(isLane);
            }
        });
        source.isUpdatingTargetValue().addValueObserver(this::handleUpdating);
    }
    
    private void handleUpdating(final boolean updating) {
        if (!updating || hwBinding == null) {
            return;
        }
        // The name of a lane is the name of its parameter
        final String name = StringUtil.shorten(getTarget().name().get(), NAME_LENGTH);
        if (getTarget().isAutomationLane().get()) {
            overlay.notifyOverlay(name, laneParameter.displayedValue().get());
        } else {
            overlay.notifyOverlay(name, "Vol", volume.displayedValue().get());
        }
    }
    
    private void bind(final boolean isLane) {
        unbind();
        hwBinding = (isLane ? laneParameter : volume).addBinding(getSource());
    }
    
    private void unbind() {
        if (hwBinding != null) {
            hwBinding.removeBinding();
            hwBinding = null;
        }
    }
    
    @Override
    protected void activate() {
        bind(getTarget().isAutomationLane().get());
    }
    
    @Override
    protected void deactivate() {
        unbind();
    }
}
