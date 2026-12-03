package fm.corus.android.ui.screens.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.Saver

/** Recent is a navigation state, independent of whether the keyboard is open. */
internal class SearchInputState(showingRecents: Boolean = false) {
    var showingRecents by mutableStateOf(showingRecents)
        private set
    var focused by mutableStateOf(false)
        private set

    fun focusChanged(focused: Boolean) {
        this.focused = focused
        if (focused) showingRecents = true
    }

    fun dismissInput() {
        focused = false
    }

    fun dismissRecents() {
        focused = false
        showingRecents = false
    }

    companion object {
        val Saver = Saver<SearchInputState, Boolean>(
            save = { it.showingRecents },
            restore = { SearchInputState(showingRecents = it) },
        )
    }
}
