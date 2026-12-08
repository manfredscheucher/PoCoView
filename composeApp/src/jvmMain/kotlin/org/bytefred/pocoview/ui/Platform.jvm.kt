package org.bytefred.pocoview.ui

actual val isWeb: Boolean = false

actual val platformMenuGestures = MenuGestures(rightClick = true, longPress = false)

actual fun pageQuery(): String = ""

actual fun replacePageQuery(query: String) {}
