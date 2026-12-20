package com.bitwig.extensions.controllers.oxi.e16;

import java.util.Collections;

import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.LauncherColumnBank;
import com.bitwig.extension.controller.api.LauncherColumnBankItem;
import com.bitwig.extension.controller.api.TrackBank;
import com.bitwig.extensions.controllers.oxi.e16.values.ObserveList;
import com.bitwig.extensions.controllers.oxi.e16.values.PageState;
import com.bitwig.extensions.framework.values.ValueObject;

/**
 * Scrolls the launcher columns, which have the automation lanes unfolded in the mixer between the tracks.
 * <p>
 * Without lanes the n-th column is the n-th track and the columns follow the track bank. With lanes the positions
 * differ and there are more columns than tracks, so the columns are scrolled on their own.
 */
public class LauncherColumnNavigation {
    
    /** Number of columns searched for lanes. */
    private static final int MAX_COLUMNS = 128;
    
    private final TrackBank trackBank;
    private final LauncherColumnBank columnBank;
    private final boolean[] columnExists = new boolean[MAX_COLUMNS];
    private final boolean[] columnIsLane = new boolean[MAX_COLUMNS];
    private final ValueObject<PageState> scroll = new ValueObject<>(new PageState(0, 0));
    private final ObserveList<String> names;
    /** True once the user scrolled the columns among lanes, unfolding more lanes then leaves the position alone. */
    private boolean scrolledByUser = false;
    
    public LauncherColumnNavigation(final ControllerHost host, final TrackBank trackBank,
        final LauncherColumnBank columnBank) {
        this.trackBank = trackBank;
        this.columnBank = columnBank;
        names = new ObserveList<>(Collections.nCopies(columnBank.getSizeOfBank(), ""));
        columnBank.scrollPosition().addValueObserver(position -> scroll.set(scroll.get().setIndex(position)));
        for (int i = 0; i < columnBank.getSizeOfBank(); i++) {
            final int index = i;
            columnBank.getItemAt(i).name().addValueObserver(name -> names.set(index, name));
        }
        
        // Never scrolled, shows where the lanes are in the whole launcher
        final LauncherColumnBank allColumns = host.createLauncherColumnBank(MAX_COLUMNS, 0, 1);
        for (int i = 0; i < MAX_COLUMNS; i++) {
            final int index = i;
            final LauncherColumnBankItem column = allColumns.getItemAt(i);
            column.exists().addValueObserver(exists -> {
                columnExists[index] = exists;
                handleLayoutChange();
            });
            column.isAutomationLane().addValueObserver(isLane -> {
                columnIsLane[index] = isLane;
                handleLayoutChange();
            });
        }
        columnBank.itemCount().addValueObserver(count -> {
            scroll.set(scroll.get().setSize(count));
            handleLayoutChange();
        });
        trackBank.scrollPosition().addValueObserver(position -> {
            // With lanes the column bank follows the cursor track by itself, see followCursorTrack
            if (!hasLanes()) {
                scrollTo(position);
            }
        });
    }
    
    public void scrollBy(final int amount) {
        if (hasLanes()) {
            scrolledByUser = true;
            columnBank.scrollBy(amount);
        } else {
            trackBank.scrollBy(amount);
        }
    }
    
    public ValueObject<PageState> getScroll() {
        return scroll;
    }
    
    /**
     * @return the names of the visible columns, for a lane the name of the parameter it automates
     */
    public ObserveList<String> getNames() {
        return names;
    }
    
    private void handleLayoutChange() {
        if (!hasLanes()) {
            scrolledByUser = false;
        }
        if (!scrolledByUser) {
            scrollTo(columnOfTrack(columnExists, columnIsLane, trackBank.scrollPosition().get()));
        }
    }
    
    private boolean hasLanes() {
        for (int i = 0; i < MAX_COLUMNS; i++) {
            if (columnExists[i] && columnIsLane[i]) {
                return true;
            }
        }
        return false;
    }
    
    private void scrollTo(final int position) {
        if (columnBank.scrollPosition().get() != position) {
            columnBank.scrollPosition().set(position);
        }
    }
    
    /**
     * @return the column of the track, for a track that has none (effect tracks, master) its position moved by the
     * number of lanes
     */
    static int columnOfTrack(final boolean[] exists, final boolean[] isLane, final int trackPosition) {
        int tracks = 0;
        int lanes = 0;
        for (int i = 0; i < exists.length; i++) {
            if (!exists[i]) {
                continue;
            }
            if (isLane[i]) {
                lanes++;
            } else if (tracks++ == trackPosition) {
                return i;
            }
        }
        return trackPosition + lanes;
    }
}
