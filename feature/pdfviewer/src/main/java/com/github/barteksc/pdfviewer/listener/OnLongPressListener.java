package com.github.barteksc.pdfviewer.listener;

import android.view.MotionEvent;

/**
 * Receives long-presses on a loaded document. It is not called while a pinch zoom is in progress.
 */
public interface OnLongPressListener {

    /**
     * @param e MotionEvent of the long-press, in view coordinates
     */
    void onLongPress(MotionEvent e);
}
