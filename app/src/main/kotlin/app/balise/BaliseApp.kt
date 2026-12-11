package app.balise

import android.app.Application

class BaliseApp : Application() {
    /** Manual DI: one graph for the whole app, built on first use. */
    val graph by lazy { AppGraph(this) }
}
