package com.bitwig.extensions.controllers.oxi.e16.values;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

public class ObserveList<T> {
    
    private final List<T> list;
    
    private List<Consumer<List<T>>> changeObservers = new ArrayList<>();
    
    public ObserveList(final Collection<T> list) {
        this.list = new ArrayList<>(list);
    }
    
    public void addChangeListener(Consumer<List<T>> listener) {
        this.changeObservers.add(listener);
    }
    
    public void setList(List<T> list) {
        for (int i = 0; i < Math.min(list.size(), this.list.size()); i++) {
            this.list.set(i, list.get(i));
        }
        changeObservers.forEach(l -> l.accept(this.list));
    }
    
    public void set(int index, T element) {
        this.list.set(index, element);
        changeObservers.forEach(l -> l.accept(this.list));
    }
}
