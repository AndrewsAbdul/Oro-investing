package com.andrews.oro;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

/** Widget grande: precio, cambio y tus Pagas máx. */
public class OroWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        OroNative.pintarWidgets(c);
        OroNative.programar(c);
        OroNative.refrescarYa(c);
    }
    @Override
    public void onEnabled(Context c) { OroNative.programar(c); OroNative.refrescarYa(c); }
}
