package app.dayflow.journal;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** "Left to spend today" home-screen widget for the Spend tracker. */
public class SpendWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context ctx, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, WidgetUtil.buildSpend(ctx));
    }
}
