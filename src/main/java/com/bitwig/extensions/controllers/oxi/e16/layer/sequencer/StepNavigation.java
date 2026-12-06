package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import java.util.function.IntConsumer;

/**
 * Step encoders that navigate in the modes where turning does not edit a step: one scrolls the pages, in a lane
 * another changes the focus note within the scale. Pressed or not, each detent is a single step.
 */
public class StepNavigation {
    
    /** In a lane the encoder that changes the focus note. */
    public static final int FOCUS_ENCODER = 0;
    /** The encoder that scrolls the pages. */
    public static final int PAGE_ENCODER = 3;
    
    private final StepModeContext context;
    private final IntConsumer pageScroll;
    
    /**
     * @param pageScroll scrolls the given number of pages
     */
    public StepNavigation(final StepModeContext context, final IntConsumer pageScroll) {
        this.context = context;
        this.pageScroll = pageScroll;
    }
    
    /**
     * Scrolls or changes the focus note if the encoder navigates, the other encoders do nothing.
     */
    public void turn(final int index, final int inc) {
        if (index == FOCUS_ENCODER && context.isLane()) {
            context.changeFocusNote(context.scale().shiftKey(context.focusNote().get(), inc));
        } else if (index == PAGE_ENCODER) {
            pageScroll.accept(inc);
        }
    }
}
