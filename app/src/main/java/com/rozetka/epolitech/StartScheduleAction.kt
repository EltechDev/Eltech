package com.rozetka.epolitech
import android.content.Context
import android.content.Intent
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback

const val ACTION_OPEN_WIDGET_SCHEDULE = "com.rozetka.epolitech.OPEN_WIDGET_SCHEDULE"
fun scheduleWidgetIntent(context: Context): Intent = Intent(context, MainActivity::class.java).apply {
    action = ACTION_OPEN_WIDGET_SCHEDULE
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

class StartScheduleAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.startActivity(scheduleWidgetIntent(context))
    }
}
