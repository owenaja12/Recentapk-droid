package com.example.customrecents

import android.accessibilityservice.AccessibilityService
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class RecentsService : AccessibilityService() {

    data class AppItem(val pkg: String, val label: String, val icon: Drawable)

    private var overlay: View? = null
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val cls = e.className?.toString() ?: return
        // Lihat Logcat (tag CustomRecents) kalau di HP kamu tidak terdeteksi
        Log.d("CustomRecents", "${e.packageName} / $cls")
        if (cls.contains("Recents", ignoreCase = true) && overlay == null) {
            showOverlay()
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        hideOverlay()
        super.onDestroy()
    }

    private fun showOverlay() {
        val apps = loadRecentApps()
        if (apps.isEmpty()) {
            Toast.makeText(this, "Beri izin Usage Access dulu di app Custom Recents", Toast.LENGTH_LONG).show()
        }

        val view = LayoutInflater.from(this).inflate(R.layout.overlay_recents, null)
        view.findViewById<RecyclerView>(R.id.list).apply {
            layoutManager = GridLayoutManager(this@RecentsService, 3)
            adapter = AppAdapter(apps) { item ->
                hideOverlay()
                packageManager.getLaunchIntentForPackage(item.pkg)?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(it)
                }
            }
        }
        view.findViewById<Button>(R.id.btnClose).setOnClickListener {
            hideOverlay()
            performGlobalAction(GLOBAL_ACTION_HOME)
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(view, lp)
        overlay = view
    }

    private fun hideOverlay() {
        overlay?.let { runCatching { wm.removeView(it) } }
        overlay = null
    }

    private fun loadRecentApps(): List<AppItem> {
        val usm = getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 86_400_000L, now)
            ?: return emptyList()

        val home = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName

        return stats.sortedByDescending { it.lastTimeUsed }
            .map { it.packageName }
            .distinct()
            .filter { it != packageName && it != home }
            .mapNotNull { pkg ->
                if (packageManager.getLaunchIntentForPackage(pkg) == null) return@mapNotNull null
                runCatching {
                    val info = packageManager.getApplicationInfo(pkg, 0)
                    AppItem(pkg, packageManager.getApplicationLabel(info).toString(),
                        packageManager.getApplicationIcon(info))
                }.getOrNull()
            }
            .take(12)
    }

    private class AppAdapter(
        private val items: List<AppItem>,
        private val onClick: (AppItem) -> Unit
    ) : RecyclerView.Adapter<AppAdapter.VH>() {

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val icon: ImageView = v.findViewById(R.id.icon)
            val label: TextView = v.findViewById(R.id.label)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))

        override fun onBindViewHolder(h: VH, i: Int) {
            val item = items[i]
            h.icon.setImageDrawable(item.icon)
            h.label.text = item.label
            h.itemView.setOnClickListener { onClick(item) }
        }

        override fun getItemCount() = items.size
    }
}
