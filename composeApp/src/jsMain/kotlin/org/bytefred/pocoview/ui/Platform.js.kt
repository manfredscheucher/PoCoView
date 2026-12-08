package org.bytefred.pocoview.ui

import kotlinx.browser.window

actual val isWeb: Boolean = true

actual val platformMenuGestures = MenuGestures(rightClick = true, longPress = true)

actual fun pageQuery(): String = window.location.search

actual fun replacePageQuery(query: String) {
    val l = window.location
    window.history.replaceState(null, "", l.pathname + query + l.hash)
}
