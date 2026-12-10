package com.bitwig.extensions.controllers.oxi.e16.values;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

public class DualCellList {
    
    private String[] values1;
    private String[] values2;
    private boolean[] layer2Active;
    
    private List<BiConsumer<Integer, String>> listeners = new ArrayList<>();
    
    public DualCellList(int size) {
        this.values1 = new String[size];
        this.values2 = new String[size];
        this.layer2Active = new boolean[size];
        Arrays.fill(this.values1, "");
        Arrays.fill(this.values2, "");
    }
    
    public void addListener(BiConsumer<Integer, String> listener) {
        this.listeners.add(listener);
    }
    
    public void setLayer2Active(int cellIndex, boolean active) {
        this.layer2Active[cellIndex] = active;
        
        if (this.layer2Active[cellIndex]) {
            triggerUpdate(cellIndex, this.values2[cellIndex]);
        } else {
            triggerUpdate(cellIndex, this.values1[cellIndex]);
        }
    }
    
    private void triggerUpdate(int index, String s) {
        listeners.forEach(l -> l.accept(index, s));
    }
    
    public void setSet1(final int cellIndex, final String value) {
        this.values1[cellIndex] = value;
        if (!this.layer2Active[cellIndex]) {
            triggerUpdate(cellIndex, this.values1[cellIndex]);
        }
    }
    
    public void setSet2(final int cellIndex, final String value) {
        this.values2[cellIndex] = value;
        if (this.layer2Active[cellIndex]) {
            triggerUpdate(cellIndex, this.values2[cellIndex]);
        }
    }
    
    public String getSet1(int cellIndex) {
        return this.values1[cellIndex];
    }
    
    public String getSet2(int cellIndex) {
        return this.values2[cellIndex];
    }
}
