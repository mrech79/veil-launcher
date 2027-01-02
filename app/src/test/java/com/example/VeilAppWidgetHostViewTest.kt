package com.example

import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.ListView
import androidx.test.core.app.ApplicationProvider
import com.example.data.LauncherWidgetHost
import com.example.data.VeilAppWidgetHost
import com.example.data.VeilAppWidgetHostView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VeilAppWidgetHostViewTest {

    private class RecordingParent(context: Context) : FrameLayout(context) {
        val disallowCalls = mutableListOf<Boolean>()
        var lastDisallow: Boolean = false
            private set

        override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
            disallowCalls.add(disallowIntercept)
            lastDisallow = disallowIntercept
            super.requestDisallowInterceptTouchEvent(disallowIntercept)
        }
    }

    private fun createHostedWidgetHierarchy(): Triple<RecordingParent, VeilAppWidgetHostView, Int> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parent = RecordingParent(context)
        val hostView = VeilAppWidgetHostView(context)
        val listView = ListView(context)
        hostView.addView(
            listView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        parent.addView(
            hostView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        val spec = View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY)
        parent.measure(spec, spec)
        parent.layout(0, 0, 400, 400)
        val slop = ViewConfiguration.get(context).scaledTouchSlop.coerceAtLeast(1)
        return Triple(parent, hostView, slop)
    }

    private fun motionEvent(downTime: Long, eventTime: Long, action: Int, x: Float, y: Float): MotionEvent =
        MotionEvent.obtain(downTime, eventTime, action, x, y, 0)

    @Test
    fun `LauncherWidgetHost uses VeilAppWidgetHost`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val launcherWidgetHost = LauncherWidgetHost(context)
        assertTrue(launcherWidgetHost.appWidgetHost is VeilAppWidgetHost)
    }

    @Test
    fun `vertical scroll inside hosted widget disallows parent intercept and resets on ACTION_UP`() {
        val (parent, hostView, slop) = createHostedWidgetHierarchy()
        var activeClaim = false
        hostView.onDisallowParentInterceptChanged = { activeClaim = it }

        val t0 = SystemClock.uptimeMillis()
        val down = motionEvent(t0, t0, MotionEvent.ACTION_DOWN, 200f, 200f)
        hostView.dispatchTouchEvent(down)
        down.recycle()

        val moveVertical = motionEvent(t0, t0 + 16L, MotionEvent.ACTION_MOVE, 200f, 200f - (slop * 3f))
        hostView.dispatchTouchEvent(moveVertical)
        moveVertical.recycle()

        assertTrue("Vertical scroll should disallow parent intercept", parent.lastDisallow)
        assertTrue("Active touch claim should be true during vertical scroll", activeClaim)

        val up = motionEvent(t0, t0 + 32L, MotionEvent.ACTION_UP, 200f, 200f - (slop * 4f))
        hostView.dispatchTouchEvent(up)
        up.recycle()

        assertFalse("ACTION_UP should re-allow parent intercept", parent.lastDisallow)
        assertFalse("Active touch claim should reset on ACTION_UP", activeClaim)
        assertEquals(false, parent.disallowCalls.last())
    }

    @Test
    fun `vertical scroll resets parent intercept cleanly on ACTION_CANCEL`() {
        val (parent, hostView, slop) = createHostedWidgetHierarchy()
        var activeClaim = false
        hostView.onDisallowParentInterceptChanged = { activeClaim = it }

        val t0 = SystemClock.uptimeMillis()
        val down = motionEvent(t0, t0, MotionEvent.ACTION_DOWN, 200f, 150f)
        hostView.dispatchTouchEvent(down)
        down.recycle()

        val moveDown = motionEvent(t0, t0 + 16L, MotionEvent.ACTION_MOVE, 200f, 150f + (slop * 3f))
        hostView.dispatchTouchEvent(moveDown)
        moveDown.recycle()

        assertTrue(parent.lastDisallow)
        assertTrue(activeClaim)

        val cancel = motionEvent(t0, t0 + 32L, MotionEvent.ACTION_CANCEL, 200f, 150f + (slop * 3f))
        hostView.dispatchTouchEvent(cancel)
        cancel.recycle()

        assertFalse("ACTION_CANCEL should re-allow parent intercept", parent.lastDisallow)
        assertFalse("Active touch claim should reset on ACTION_CANCEL", activeClaim)
    }

    @Test
    fun `horizontal swipe over vertically scrollable widget does not block parent pager`() {
        val (parent, hostView, slop) = createHostedWidgetHierarchy()

        val t0 = SystemClock.uptimeMillis()
        val down = motionEvent(t0, t0, MotionEvent.ACTION_DOWN, 200f, 200f)
        hostView.dispatchTouchEvent(down)
        down.recycle()

        val moveHorizontal = motionEvent(t0, t0 + 16L, MotionEvent.ACTION_MOVE, 200f + (slop * 3f), 200f)
        hostView.dispatchTouchEvent(moveHorizontal)
        moveHorizontal.recycle()

        assertFalse("Horizontal drag should not disallow parent pager intercept", parent.lastDisallow)

        val up = motionEvent(t0, t0 + 32L, MotionEvent.ACTION_UP, 200f + (slop * 4f), 200f)
        hostView.dispatchTouchEvent(up)
        up.recycle()

        assertFalse(parent.lastDisallow)
    }

    @Test
    fun `simple tap inside hosted widget preserves click delivery and leaves parent intercept allowed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parent = RecordingParent(context)
        val hostView = VeilAppWidgetHostView(context)
        var clicked = false
        val clickableChild = View(context).apply {
            isClickable = true
            setOnClickListener { clicked = true }
        }
        hostView.addView(
            clickableChild,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        parent.addView(
            hostView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        val spec = View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY)
        parent.measure(spec, spec)
        parent.layout(0, 0, 300, 300)

        val t0 = SystemClock.uptimeMillis()
        val down = motionEvent(t0, t0, MotionEvent.ACTION_DOWN, 150f, 150f)
        hostView.dispatchTouchEvent(down)
        down.recycle()

        val up = motionEvent(t0, t0 + 40L, MotionEvent.ACTION_UP, 150f, 150f)
        hostView.dispatchTouchEvent(up)
        up.recycle()

        assertTrue("Tap should still trigger child click", clicked)
        assertFalse("Parent intercept should remain allowed after tap", parent.lastDisallow)
    }
}
