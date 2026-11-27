package com.atiurin.sampleapp.tests.espresso

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.widget.TextView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import com.atiurin.sampleapp.R
import com.atiurin.sampleapp.activity.MainActivity
import com.atiurin.sampleapp.pages.FriendsListPage
import com.atiurin.sampleapp.tests.BaseTest
import com.atiurin.ultron.core.espresso.EspressoOperationResult
import com.atiurin.ultron.core.espresso.UltronEspressoOperation
import com.atiurin.ultron.core.espresso.action.EspressoActionType
import com.atiurin.ultron.core.espresso.recyclerview.UltronRecyclerView
import com.atiurin.ultron.extensions.dismiss
import com.atiurin.ultron.extensions.doesNotExist
import com.atiurin.ultron.extensions.execute
import com.atiurin.ultron.extensions.isDisplayed
import com.atiurin.ultron.extensions.isSuccess
import com.atiurin.ultron.extensions.perform
import com.atiurin.ultron.extensions.scrollDown
import com.atiurin.ultron.extensions.scrollUp
import com.atiurin.ultron.extensions.withResultHandler
import com.atiurin.ultron.extensions.withTimeout
import com.atiurin.ultron.testlifecycle.activity.UltronActivityRule
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeViewActionsTest : BaseTest() {
    private val list = withId(R.id.recycler_friends)

    init {
        ruleSequence.addLast(UltronActivityRule(MainActivity::class.java))
    }

    private fun firstVisiblePosition(): Int = list.execute { _, view ->
        ((view as RecyclerView).layoutManager as LinearLayoutManager).findFirstVisibleItemPosition()
    }

    private fun lastVisiblePosition(): Int = list.execute { _, view ->
        ((view as RecyclerView).layoutManager as LinearLayoutManager).findLastCompletelyVisibleItemPosition()
    }

    private fun itemCount(): Int = list.execute { _, view -> (view as RecyclerView).adapter!!.itemCount }

    @Test
    fun scrollDown_scrollUp_viewInteraction() {
        onView(list).scrollDown()
        val afterDown = firstVisiblePosition()
        assertTrue("List wasn't scrolled down", afterDown > 0)
        onView(list).scrollUp()
        assertTrue("List wasn't scrolled up", firstVisiblePosition() < afterDown)
    }

    @Test
    fun scrollDown_untilBottomBoundary_thenFails() {
        var position = firstVisiblePosition()
        var steps = 0
        while (list.isSuccess { withTimeout(1000).scrollDown() }) {
            val current = firstVisiblePosition()
            assertTrue("Step ${steps + 1} didn't move the list: $position -> $current", current > position)
            position = current
            steps++
            assertTrue("List has no bottom boundary after $steps steps", steps < 100)
        }
        assertTrue("List wasn't scrolled at all", steps > 0)
        assertEquals(itemCount() - 1, lastVisiblePosition())
        val exception = assertThrows(Throwable::class.java) { list.withTimeout(1000).scrollDown() }
        assertTrue(exception.stackTraceToString(), exception.stackTraceToString().contains("cannot scroll vertically"))
    }

    @Test
    fun scroll_operationNameAndType() {
        var result: EspressoOperationResult<UltronEspressoOperation>? = null
        list.withResultHandler { result = it }.scrollDown()
        assertTrue(result!!.success)
        assertEquals(EspressoActionType.SCROLL, result!!.operation.type)
        assertTrue(result!!.operation.name, result!!.operation.name.startsWith("ScrollDown"))
        list.withResultHandler { result = it }.scrollUp()
        assertTrue(result!!.success)
        assertEquals(EspressoActionType.SCROLL, result!!.operation.type)
        assertTrue(result!!.operation.name, result!!.operation.name.startsWith("ScrollUp"))
    }

    @Test
    fun dismiss_operationNameAndType() {
        var result: EspressoOperationResult<UltronEspressoOperation>? = null
        list.withTimeout(500).withResultHandler { result = it }.dismiss()
        assertEquals(EspressoActionType.DISMISS, result!!.operation.type)
        assertTrue(result!!.operation.name, result!!.operation.name.startsWith("Dismiss"))
    }

    @Test
    fun ultronRecyclerView_usesItsOperationsTimeout() {
        val timeout = 700L
        var result: EspressoOperationResult<UltronEspressoOperation>? = null
        UltronRecyclerView(list.withResultHandler { result = it }, operationTimeoutMs = timeout).scrollUp()
        assertTrue("scrollUp at the top boundary has to fail", !result!!.success)
        assertEquals(timeout, result!!.operation.timeoutMs)
    }

    @Test
    fun dismiss_bottomSheet() {
        val text = "Native dismiss sheet"
        list.perform { _, view ->
            BottomSheetDialog(view.context).apply {
                setContentView(TextView(view.context).apply { this.text = text })
                show()
            }
        }
        withText(text).isDisplayed()
        withId(com.google.android.material.R.id.design_bottom_sheet).dismiss()
        withText(text).doesNotExist()
        list.isDisplayed()
    }

    @Test
    fun scrollDown_scrollUp_matcher() {
        list.scrollDown()
        val afterDown = firstVisiblePosition()
        assertTrue("List wasn't scrolled down", afterDown > 0)
        list.scrollUp()
        assertTrue("List wasn't scrolled up", firstVisiblePosition() < afterDown)
    }

    @Test
    fun scrollDown_scrollUp_ultronRecyclerView() {
        FriendsListPage.recycler.scrollDown()
        val afterDown = firstVisiblePosition()
        assertTrue("List wasn't scrolled down", afterDown > 0)
        FriendsListPage.recycler.scrollUp()
        assertTrue("List wasn't scrolled up", firstVisiblePosition() < afterDown)
    }

    @Test
    fun scrollUp_atTopBoundary_fails() {
        val exception = assertThrows(Throwable::class.java) { list.withTimeout(1000).scrollUp() }
        assertTrue(exception.stackTraceToString(), exception.stackTraceToString().contains("cannot scroll vertically"))
    }

    @Test
    fun scrollDown_onListItem_doesNotScrollParentList() {
        val exception = assertThrows(Throwable::class.java) {
            FriendsListPage.recycler.firstItem().withTimeout(1000).scrollDown()
        }
        assertTrue(exception.stackTraceToString(), exception.stackTraceToString().contains("cannot scroll vertically"))
        assertEquals(0, firstVisiblePosition())
    }

    @Test
    fun dismiss_snackbar() {
        val text = "Native dismiss"
        list.perform { _, view -> Snackbar.make(view, text, Snackbar.LENGTH_INDEFINITE).show() }
        withText(text).isDisplayed()
        isAssignableFrom(Snackbar.SnackbarLayout::class.java).dismiss()
        withText(text).doesNotExist()
    }

    @Test
    fun dismiss_viewWithoutDismissAction_fails() {
        val exception = assertThrows(Throwable::class.java) { list.withTimeout(1000).dismiss() }
        assertTrue(exception.stackTraceToString(), exception.stackTraceToString().contains("does not expose accessibility action"))
    }
}
