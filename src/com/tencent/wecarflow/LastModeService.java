package com.tencent.wecarflow;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

import com.tencent.wecarflow.launcherwidget.UpdateWidgetService;

/**
 * 兼容原厂 FlowPlayControl.launchPlayService() 发送的 LAST_MODE Intent。
 */
public class LastModeService extends Service {
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            Intent svc = new Intent(this, UpdateWidgetService.class);
            startService(svc);
            sendBroadcast(new Intent(UpdateWidgetService.ACTION_MEDIA_SERVICE_STARTED));
        } catch (Throwable ignored) {
        }
        stopSelf(startId);
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
