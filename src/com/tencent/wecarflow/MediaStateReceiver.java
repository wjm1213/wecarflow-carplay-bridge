package com.tencent.wecarflow;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.tencent.wecarflow.launcherwidget.UpdateWidgetService;

/**
 * 接收 OpenCamryPlay 的实时媒体状态广播与系统开机广播，转发给 UpdateWidgetService。
 */
public class MediaStateReceiver extends BroadcastReceiver {
    public static final String ACTION_MEDIA_STATE = "com.opencamry.carplay.ACTION_MEDIA_STATE";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        String action = intent.getAction();
        try {
            if (ACTION_MEDIA_STATE.equals(action)) {
                Intent svc = new Intent(context, UpdateWidgetService.class);
                svc.setAction(ACTION_MEDIA_STATE);
                if (intent.getExtras() != null) {
                    svc.putExtras(intent.getExtras());
                }
                context.startService(svc);
            } else if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
                Intent svc = new Intent(context, UpdateWidgetService.class);
                context.startService(svc);
                context.sendBroadcast(new Intent(UpdateWidgetService.ACTION_MEDIA_SERVICE_STARTED));
            }
        } catch (Throwable ignored) {
        }
    }
}
