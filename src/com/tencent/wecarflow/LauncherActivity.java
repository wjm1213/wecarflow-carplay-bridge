package com.tencent.wecarflow;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * 透明跳转入口：
 * - 让原厂 FlowPlayControl.isAqtInstalled() 判定 com.tencent.wecarflow 已安装；
 * - 点击原厂桌面卡片空白处或从启动器打开时，直接跳入 OpenCamryPlay (com.gtmc.app.fengyunyx.b819)。
 */
public class LauncherActivity extends Activity {
    private static final String CARPLAY_PKG = "com.gtmc.app.fengyunyx.b819";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(CARPLAY_PKG);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(launch);
            }
        } catch (Throwable ignored) {
        }
        finish();
    }
}
