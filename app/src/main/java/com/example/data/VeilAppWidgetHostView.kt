package com.example.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.AdapterViewAnimator
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import androidx.core.view.ScrollingView
import kotlin.math.abs

/**
 * Custom [AppWidgetHost] that inflates [VeilAppWidgetHostView] so hosted Android widgets
 * can protect vertical scrolling gestures from being hijacked by parent launcher gestures.
 */
class VeilAppWidgetHost(
    context: Context,
    hostId: Int,
) : AppWidgetHost(context, hostId) {
    override fun onCreateView(
        context: Context,
        appWidgetId: Int,
        appWidget: AppWidgetProviderInfo?,
    ): AppWidgetHostView = VeilAppWidgetHostView(context)
}

/**
 * Custom [AppWidgetHostView] that coordinates parent touch interception for hosted Android widgets.
 *
 * - Leaves `ACTION_DOWN` and horizontal drags unobstructed so tap, long-press, edit/resize,
 *   and horizontal pager swipes (multi-page home screens and widget stacks) continue working.
 * - Once vertical touch slop is crossed (or a scrollable child explicitly requests disallow-intercept),
 *   calls `parent?.requestDisallowInterceptTouchEvent(true)` to prevent vertical launcher gestures
 *   from hijacking the widget scroll.
 * - Always calls `parent?.requestDisallowInterceptTouchEvent(false)` on `ACTION_UP`, `ACTION_CANCEL`,
 *   `cancelPendingInputEvents`, and detachment so normal home screen gestures resume cleanly.
 */
class VeilAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    private val touchSlop: Int = ViewConfiguration.get(context).scaledTouchSlop.coerceAtLeast(1)
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var hasScrollableVerticalChild: Boolean = false
    private var hasScrollableHorizontalChild: Boolean = false
    private var verticalGestureClaimed: Boolean = false
    private var horizontalGestureYielded: Boolean = false
    private var disallowParentInterceptActive: Boolean = false

    internal var onDisallowParentInterceptChanged: ((Boolean) -> Unit)? = null

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                verticalGestureClaimed = false
                horizontalGestureYielded = false
                hasScrollableVerticalChild = containsVerticallyScrollableChild(this)
                hasScrollableHorizontalChild = containsHorizontallyScrollableChild(this)
                setParentDisallowIntercept(false)
            }

            MotionEvent.ACTION_MOVE -> {
                if (!verticalGestureClaimed && !horizontalGestureYielded) {
                    val dx = abs(ev.x - downX)
                    val dy = abs(ev.y - downY)
                    if (dy >= touchSlop && dy >= dx) {
                        verticalGestureClaimed = true
                        setParentDisallowIntercept(true)
                    } else if (dx >= touchSlop && dx > dy && !hasScrollableHorizontalChild) {
                        horizontalGestureYielded = true
                        setParentDisallowIntercept(false)
                    }
                } else if (verticalGestureClaimed) {
                    setParentDisallowIntercept(true)
                }
            }
        }

        return try {
            super.dispatchTouchEvent(ev)
        } finally {
            when (ev.actionMasked) {
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL,
                -> resetTouchClaim()
            }
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (verticalGestureClaimed) {
                    setParentDisallowIntercept(true)
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> resetTouchClaim()
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (disallowIntercept) {
            if (!horizontalGestureYielded) {
                verticalGestureClaimed = true
                setParentDisallowIntercept(true)
            }
        } else {
            setParentDisallowIntercept(false)
        }
        super.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    override fun onCancelPendingInputEvents() {
        resetTouchClaim()
        super.onCancelPendingInputEvents()
    }

    override fun onDetachedFromWindow() {
        resetTouchClaim()
        super.onDetachedFromWindow()
    }

    internal fun clearParentDisallowIntercept() {
        resetTouchClaim()
    }

    private fun setParentDisallowIntercept(disallow: Boolean) {
        if (disallowParentInterceptActive != disallow) {
            disallowParentInterceptActive = disallow
            parent?.requestDisallowInterceptTouchEvent(disallow)
            onDisallowParentInterceptChanged?.invoke(disallow)
        } else if (disallow) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
    }

    private fun resetTouchClaim() {
        val wasActive = disallowParentInterceptActive
        verticalGestureClaimed = false
        horizontalGestureYielded = false
        hasScrollableVerticalChild = false
        hasScrollableHorizontalChild = false
        disallowParentInterceptActive = false
        parent?.requestDisallowInterceptTouchEvent(false)
        if (wasActive) {
            onDisallowParentInterceptChanged?.invoke(false)
        }
    }

    companion object {
        internal fun containsVerticallyScrollableChild(root: View): Boolean {
            if (root.visibility != View.VISIBLE) return false
            if (root !is AppWidgetHostView && isVerticallyScrollableView(root)) {
                return true
            }
            if (root is ViewGroup) {
                for (i in 0 until root.childCount) {
                    if (containsVerticallyScrollableChild(root.getChildAt(i))) {
                        return true
                    }
                }
            }
            return false
        }

        internal fun containsHorizontallyScrollableChild(root: View): Boolean {
            if (root.visibility != View.VISIBLE) return false
            if (root !is AppWidgetHostView && isHorizontallyScrollableView(root)) {
                return true
            }
            if (root is ViewGroup) {
                for (i in 0 until root.childCount) {
                    if (containsHorizontallyScrollableChild(root.getChildAt(i))) {
                        return true
                    }
                }
            }
            return false
        }

        private fun isVerticallyScrollableView(view: View): Boolean =
            view is AbsListView ||
                view is ScrollView ||
                view is AdapterViewAnimator ||
                view is ScrollingView ||
                view.isScrollContainer ||
                view.canScrollVertically(1) ||
                view.canScrollVertically(-1)

        private fun isHorizontallyScrollableView(view: View): Boolean =
            view is HorizontalScrollView ||
                view.canScrollHorizontally(1) ||
                view.canScrollHorizontally(-1)
    }
}
