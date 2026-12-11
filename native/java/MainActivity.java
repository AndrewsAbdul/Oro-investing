package com.andrews.oro;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try { OroNative.programar(this); OroNative.refrescarYa(this); } catch (Exception ignored) {}
    }

    @Override
    public void onPause() {
        super.onPause();
        // la app guarda sus datos al salir; esperamos un momento y repintamos el widget
        final android.content.Context app = getApplicationContext();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() { try { OroNative.pintarWidgets(app); } catch (Exception ignored) {} }
        }, 1500);
    }
}
