package tools.fmc.companion

import android.content.Context

/** Fork builds must not report installations to the upstream analytics account. */
@Suppress("UNUSED_PARAMETER")
object Analytics {
    fun start(context: Context) = Unit
    fun track(name: String, props: Map<String, String> = emptyMap()) = Unit
}
