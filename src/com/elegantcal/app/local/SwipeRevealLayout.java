package com.elegantcal.app.local;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

public class SwipeRevealLayout extends FrameLayout {
    private View content;
    private View actions;
    private float downX, downY, startTx;
    private boolean dragging;
    private int maxReveal;
    private final int touchSlop;

    public SwipeRevealLayout(Context context) {
        super(context);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClipToPadding(true);
        setClipChildren(true);
    }

    public void setViews(View content, View actions, int maxRevealPx) {
        this.content = content;
        this.actions = actions;
        this.maxReveal = maxRevealPx;
        removeAllViews();
        FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT);
        ap.gravity = android.view.Gravity.END | android.view.Gravity.CENTER_VERTICAL;
        actions.setVisibility(View.INVISIBLE);
        addView(actions, ap);
        addView(content, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (content == null) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getRawX(); downY = ev.getRawY();
                startTx = content.getTranslationX();
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = ev.getRawX() - downX;
                float dy = ev.getRawY() - downY;
                if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                    dragging = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (content == null) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getRawX(); downY = ev.getRawY();
                startTx = content.getTranslationX();
                dragging = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = ev.getRawX() - downX;
                float dy = ev.getRawY() - downY;
                if (!dragging && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                    dragging = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (dragging) {
                    if (actions != null && actions.getVisibility() != View.VISIBLE) actions.setVisibility(View.VISIBLE);
                    float tx = startTx + dx;
                    if (tx > 0) tx = 0;
                    if (tx < -maxReveal) tx = -maxReveal;
                    content.setTranslationX(tx);
                    return true;
                }
                return false;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    float tx = content.getTranslationX();
                    boolean open = tx < -maxReveal / 3f;
                    if (actions != null) actions.setVisibility(open ? View.VISIBLE : View.INVISIBLE);
                    content.animate().translationX(open ? -maxReveal : 0).setDuration(150).start();
                    dragging = false;
                    return true;
                }
                if (content.getTranslationX() < 0) {
                    if (actions != null) actions.setVisibility(View.INVISIBLE);
                    content.animate().translationX(0).setDuration(150).start();
                    return true;
                }
                return false;
        }
        return false;
    }

    public void close() { if (actions != null) actions.setVisibility(View.INVISIBLE); if (content != null) content.animate().translationX(0).setDuration(150).start(); }
}
