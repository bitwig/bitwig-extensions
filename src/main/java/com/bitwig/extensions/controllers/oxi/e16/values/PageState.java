package com.bitwig.extensions.controllers.oxi.e16.values;

public record PageState(int index, int size) {
    public PageState setSize(final int trackItems) {
        return new PageState(this.index, trackItems);
    }
    
    public PageState setIndex(final int index) {
        return new PageState(index, this.size);
    }
}
