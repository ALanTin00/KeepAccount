package com.example.keepaccount

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.keepaccount.data.BillType

class QuickEntryWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_quick_entry).apply {
                setOnClickPendingIntent(
                    R.id.widget_expense,
                    activityPendingIntent(context, REQUEST_EXPENSE, AddBillActivity.createQuickIntent(context, BillType.EXPENSE)),
                )
                setOnClickPendingIntent(
                    R.id.widget_income,
                    activityPendingIntent(context, REQUEST_INCOME, AddBillActivity.createQuickIntent(context, BillType.INCOME)),
                )
                setOnClickPendingIntent(
                    R.id.widget_template,
                    activityPendingIntent(context, REQUEST_TEMPLATE, TemplateActivity.createIntent(context)),
                )
            }
            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun activityPendingIntent(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private companion object {
        const val REQUEST_EXPENSE = 201
        const val REQUEST_INCOME = 202
        const val REQUEST_TEMPLATE = 203
    }
}

