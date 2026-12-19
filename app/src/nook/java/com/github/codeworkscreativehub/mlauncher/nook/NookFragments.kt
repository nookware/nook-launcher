package com.github.codeworkscreativehub.mlauncher.nook

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentFactory
import com.github.codeworkscreativehub.mlauncher.nook.home.NookHomeFragment

/**
 * Swaps nook's screens in for upstream's without touching upstream code or the nav graph:
 * when the nav graph asks for upstream's HomeFragment, it gets NookHomeFragment. The graph's
 * destination id (mainFragment) and its actions stay upstream's.
 *
 * The factory is set on each FragmentActivity right before its onCreate (the NavHostFragment's
 * child fragment manager falls back to the activity's factory). API 29+; on 28 upstream's home stays.
 */
object NookFragments {
    private val swaps = mapOf(
        "com.github.codeworkscreativehub.mlauncher.ui.HomeFragment" to NookHomeFragment::class.java.name,
    )

    private object Factory : FragmentFactory() {
        override fun instantiate(classLoader: ClassLoader, className: String): Fragment =
            super.instantiate(classLoader, swaps[className] ?: className)
    }

    fun register(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
                (activity as? FragmentActivity)?.supportFragmentManager?.fragmentFactory = Factory
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
