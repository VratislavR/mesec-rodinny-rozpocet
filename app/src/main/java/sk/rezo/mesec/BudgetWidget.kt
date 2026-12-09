package sk.rezo.mesec

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import sk.rezo.mesec.data.formatEur
import sk.rezo.mesec.data.summarize
import sk.rezo.mesec.ui.monthLabel
import java.time.YearMonth

/** Widget na ploche: rozdiel a výdavky tohto mesiaca, klepnutie otvorí appku, tlačidlo pridá pohyb. */
class BudgetWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val result = goAsync()
        MainScope().launch {
            try {
                render(context, manager, ids)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, BudgetWidget::class.java))
            if (ids.isNotEmpty()) MainScope().launch { render(context, manager, ids) }
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as MesecApp
            val month = YearMonth.now()
            val s = summarize(app.repository.month(month))
            val open = PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val add = PendingIntent.getActivity(
                context, 2,
                Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_ADD).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val views = RemoteViews(context.packageName, R.layout.widget_budget).apply {
                setTextViewText(R.id.widget_month, monthLabel(month))
                setTextViewText(R.id.widget_balance, (if (s.balance > 0) "+" else "") + formatEur(s.balance))
                setTextViewText(R.id.widget_expenses, context.getString(R.string.widget_expenses, formatEur(s.expenses)))
                setOnClickPendingIntent(R.id.widget_root, open)
                setOnClickPendingIntent(R.id.widget_add, add)
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
