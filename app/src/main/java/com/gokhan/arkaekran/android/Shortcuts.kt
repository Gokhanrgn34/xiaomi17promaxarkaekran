package com.gokhan.arkaekran.android

import android.annotation.SuppressLint
import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import com.gokhan.arkaekran.R

/** Widget düğmelerinin açtığı görünmez ekran. */
class ActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent.action?.let { Actions.run(this, it) }
        finish()
    }
}

class PanelWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget)
        val buttons = listOf(
            R.id.w_toggle to "ac-kapat", R.id.w_mirror to "ayna", R.id.w_led to "sayfa:led",
            R.id.w_black to "karart", R.id.w_weather to "sayfa:hava", R.id.w_apps to "sayfa:launcher",
        )
        for ((i, pair) in buttons.withIndex()) {
            val intent = Intent(context, ActionActivity::class.java).setAction(pair.second).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            views.setOnClickPendingIntent(pair.first, PendingIntent.getActivity(context, i, intent, PendingIntent.FLAG_IMMUTABLE))
        }
        manager.updateAppWidget(ids, views)
    }
}

/** Hızlı ayarlar paneli kutucukları. */
abstract class RearTile(private val command: String) : TileService() {
    protected open fun active(): Boolean = false
    private fun refresh() {
        val tile = qsTile ?: return
        tile.state = if (active()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
    override fun onStartListening() = refresh()
    protected open fun clicked() = Actions.run(this, command)
    override fun onClick() {
        clicked()
        qsTile?.let {
            it.state = if (it.state == Tile.STATE_ACTIVE) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            it.updateTile()
        }
    }
}

class ToggleTile : RearTile("ac-kapat") {
    override fun active() = KeeperService.running

    /** Android, ön plan hizmetini kutucuktan doğrudan başlatmaya izin vermeyebilir; ekran üzerinden geçilir. */
    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    override fun clicked() {
        val intent = Intent(this, ActionActivity::class.java).setAction("ac-kapat").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 9, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}

class MirrorTile : RearTile("ayna") {
    override fun active() = Rear.lentTask != null
}
