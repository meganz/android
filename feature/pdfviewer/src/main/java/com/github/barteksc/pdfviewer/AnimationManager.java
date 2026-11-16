/**
 * Copyright 2016 Bartosz Schiller
 * <p/>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p/>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p/>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.github.barteksc.pdfviewer;

import android.animation.Animator;
import android.animation.Animator.AnimatorListener;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.animation.ValueAnimator.AnimatorUpdateListener;
import android.graphics.PointF;
import android.view.animation.DecelerateInterpolator;
import android.widget.OverScroller;

import timber.log.Timber;

/**
 * This manager is used by the PDFView to launch animations.
 * It uses the ValueAnimator appeared in API 11 to start
 * an animation, and call moveTo() on the PDFView as a result
 * of each animation update.
 */
class AnimationManager {

    private PDFView pdfView;

    private ValueAnimator animation;

    private OverScroller scroller;

    private boolean flinging = false;

    private float flingVelocityX = 0f;
    private float flingVelocityY = 0f;

    public AnimationManager(PDFView pdfView) {
        Timber.d("AnimationManager");
        this.pdfView = pdfView;
        scroller = new OverScroller(pdfView.getContext());
    }

    public void startXAnimation(float xFrom, float xTo) {
        Timber.d("startXAnimation");
        stopAll();
        animation = ValueAnimator.ofFloat(xFrom, xTo);
        animation.setInterpolator(new DecelerateInterpolator());
        animation.addUpdateListener(new XAnimation());
        animation.addListener(new PageLoadOnAnimationEnd(pdfView));
        animation.setDuration(400);
        animation.start();
    }

    public void startYAnimation(float yFrom, float yTo) {
        Timber.d("startYAnimation");
        stopAll();
        animation = ValueAnimator.ofFloat(yFrom, yTo);
        animation.setInterpolator(new DecelerateInterpolator());
        animation.addUpdateListener(new YAnimation());
        animation.addListener(new PageLoadOnAnimationEnd(pdfView));
        animation.setDuration(400);
        animation.start();
    }

    public void startZoomAnimation(float centerX, float centerY, float zoomFrom, float zoomTo) {
        Timber.d("startZoomAnimation");
        stopAll();
        animation = ValueAnimator.ofFloat(zoomFrom, zoomTo);
        animation.setInterpolator(new DecelerateInterpolator());
        ZoomAnimation zoomAnim = new ZoomAnimation(centerX, centerY);
        animation.addUpdateListener(zoomAnim);
        animation.addListener(zoomAnim);
        animation.setDuration(400);
        animation.start();
    }

    public void startFlingAnimation(int startX, int startY, int velocityX, int velocityY, int minX, int maxX, int minY, int maxY) {
        Timber.d("startFlingAnimation");
        stopAll();
        flinging = true;
        flingVelocityX = velocityX;
        flingVelocityY = velocityY;
        scroller.fling(startX, startY, velocityX, velocityY, minX, maxX, minY, maxY);
    }

    void computeFling() {
        Timber.d("computeFling");
        if (scroller.computeScrollOffset()) {
            pdfView.moveTo(scroller.getCurrX(), scroller.getCurrY());
            pdfView.loadPageByOffset();
        } else if (flinging) { // fling finished
            flinging = false;
            pdfView.loadPages();
            hideHandle();
        }
    }

    public void stopAll() {
        Timber.d("stopAll");
        if (animation != null) {
            animation.cancel();
            animation = null;
        }
        stopFling();
    }

    public void stopFling() {
        Timber.d("stopFling");
        flinging = false;
        scroller.forceFinished(true);
    }

    public boolean isFlinging() {
        return flinging;
    }

    /** The release speed of the running fling along the scroll axis in px/s, or 0. */
    float getFlingSpeed(boolean isVertical) {
        if (!flinging) {
            return 0f;
        }
        return Math.abs(isVertical ? flingVelocityY : flingVelocityX);
    }

    class XAnimation implements AnimatorUpdateListener {

        @Override
        public void onAnimationUpdate(ValueAnimator animation) {
            Timber.d("onAnimationUpdate");
            float offset = (Float) animation.getAnimatedValue();
            pdfView.moveTo(offset, pdfView.getCurrentYOffset());
        }

    }

    class YAnimation implements AnimatorUpdateListener {

        @Override
        public void onAnimationUpdate(ValueAnimator animation) {
            Timber.d("onAnimationUpdate");
            float offset = (Float) animation.getAnimatedValue();
            pdfView.moveTo(pdfView.getCurrentXOffset(), offset);
        }

    }

    class ZoomAnimation implements AnimatorUpdateListener, AnimatorListener {

        private final float centerX;
        private final float centerY;

        public ZoomAnimation(float centerX, float centerY) {
            Timber.d("ZoomAnimation");
            this.centerX = centerX;
            this.centerY = centerY;
        }

        @Override
        public void onAnimationUpdate(ValueAnimator animation) {
            Timber.d("onAnimationUpdate");
            float zoom = (Float) animation.getAnimatedValue();
            pdfView.zoomCenteredTo(zoom, new PointF(centerX, centerY));
        }

        @Override
        public void onAnimationCancel(Animator animation) {
            Timber.d("onAnimationCancel");
        }

        @Override
        public void onAnimationEnd(Animator animation) {
            Timber.d("onAnimationEnd");
            pdfView.loadPages();
            hideHandle();
        }

        @Override
        public void onAnimationRepeat(Animator animation) {
            Timber.d("onAnimationRepeat");
        }

        @Override
        public void onAnimationStart(Animator animation) {
            Timber.d("onAnimationStart");
        }

    }

    // Triggers loadPages() when a page-jump animation ends naturally so that the pages
    // at the final scroll position are rendered. Skipped on cancel because the next
    // animation will trigger its own load when it completes. isCancelled is cleared in
    // onAnimationStart so the same listener instance remains correct if reused.
    static class PageLoadOnAnimationEnd extends AnimatorListenerAdapter {

        private final PDFView pdfView;
        private boolean isCancelled = false;

        PageLoadOnAnimationEnd(PDFView pdfView) {
            this.pdfView = pdfView;
        }

        @Override
        public void onAnimationStart(Animator animation) {
            isCancelled = false;
        }

        @Override
        public void onAnimationCancel(Animator animation) {
            isCancelled = true;
        }

        @Override
        public void onAnimationEnd(Animator animation) {
            if (!isCancelled) {
                pdfView.loadPages();
            }
        }
    }

    private void hideHandle() {
        Timber.d("hideHandle");
        if (pdfView.getScrollHandle() != null) {
            pdfView.getScrollHandle().hideDelayed();
        }
    }
}
