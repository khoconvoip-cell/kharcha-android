package com.mdhossain.kharcha

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.floatingactionbutton.FloatingActionButton

class MainActivity : AppCompatActivity() {

    private lateinit var pager: ViewPager2
    private lateinit var bottom: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_host)

        pager = findViewById(R.id.pager)
        bottom = findViewById(R.id.bottom_nav)
        val fab = findViewById<FloatingActionButton>(R.id.fab_add)

        pager.adapter = Pages(this)
        pager.isUserInputEnabled = false
        bottom.setOnItemSelectedListener { item ->
            pager.currentItem = when (item.itemId) {
                R.id.nav_activity -> 1
                R.id.nav_insights -> 2
                R.id.nav_settings -> 3
                else -> 0
            }
            true
        }
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                bottom.selectedItemId = when (position) {
                    0 -> R.id.nav_home
                    1 -> R.id.nav_activity
                    2 -> R.id.nav_insights
                    else -> R.id.nav_settings
                }
            }
        })
        fab.setOnClickListener { openAddSheet() }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }
    }

    /** [id] of -1 means a new transaction; [presetType] pre-selects Expense or Income. */
    fun openAddSheet(id: Long = -1L, presetType: String? = null) {
        AddTransactionSheet.newInstance(id, presetType).show(supportFragmentManager, "add_tx")
    }

    fun selectTab(position: Int) { pager.currentItem = position }

    private class Pages(activity: FragmentActivity) : FragmentStateAdapter(activity) {
        override fun getItemCount(): Int = 4

        override fun createFragment(position: Int): Fragment = when (position) {
            0 -> HomeFragment()
            1 -> ActivityFragment()
            2 -> InsightsFragment()
            else -> SettingsFragment()
        }
    }
}
