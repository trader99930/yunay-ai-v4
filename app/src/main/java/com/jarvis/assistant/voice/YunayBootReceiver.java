package com.jarvis.assistant.voice;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

/* JADX INFO: loaded from: /data/user/0/ai.antigem/files/home/projects/yunay-ai-v2/classes3.dex */
public final class YunayBootReceiver extends BroadcastReceiver {
    private static final String TAG = "YunayBootReceiver";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (context != null && intent != null) {
            String action = intent.getAction();
            if ("android.intent.action.BOOT_COMPLETED".equals(action) || "android.intent.action.QUICKBOOT_POWERON".equals(action)) {
                try {
                    Intent intent2 = new Intent();
                    intent2.setClassName(context.getPackageName(), "com.jarvis.assistant.background.WakeWordForegroundService");
                    if (Build.VERSION.SDK_INT >= 26) {
                        context.startForegroundService(intent2);
                    } else {
                        context.startService(intent2);
                    }
                    Log.i(TAG, "WakeWordForegroundService started on boot");
                } catch (Throwable th) {
                    Log.e(TAG, "Failed to start WakeWordForegroundService on boot", th);
                }
            }
        }
    }
}
