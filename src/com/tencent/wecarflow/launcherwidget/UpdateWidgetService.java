package com.tencent.wecarflow.launcherwidget;

import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;

import com.tencent.wecarflow.MediaStateReceiver;

import java.util.ArrayList;
import java.util.List;

/**
 * 实现先锋车机 ThirdPartyService / FlowPlayControl (ver 1.0.1.205) 完整 Messenger 协议：
 * - 接收 OpenCamryPlay 推送的实时 CarPlay 曲目/歌手/专辑/播放状态/时长，回推给原厂桌面卡片；
 * - 将卡片上的播放/暂停/停止/上一曲/下一曲点击指令透传给 OpenCamryPlay。
 */
public class UpdateWidgetService extends Service {
    public static final String ACTION_MEDIA_SERVICE_STARTED = "com.tencent.wecarflow.MEDIA_SERVICE_STARTED";
    public static final String ACTION_MEDIA_CONTROL = "com.opencamry.carplay.ACTION_MEDIA_CONTROL";
    public static final String CARPLAY_PKG = "com.gtmc.app.fengyunyx.b819";

    // FlowPlayControl MessageConstant（从原厂 ThirdPartyService.dex 核实）
    private static final int CONTROL_NEXT = 1001;
    private static final int CONTROL_PRE = 1002;
    private static final int CONTROL_PLAY = 1003;
    private static final int CONTROL_PAUSE = 1004;
    private static final int CONTROL_STOP = 1005;
    private static final int CONTROL_PLAYING = 1006;
    private static final int CONTROL_CURRENT = 1007;
    private static final int CONTROL_GET_CURRENT = 1014;
    private static final int CONTROL_IS_FIRST = 1019;
    private static final int CONTROL_IS_LAST = 1020;
    private static final int CONTROL_IS_PLAYABLE = 1024;
    private static final int CONTROL_REQUEST_PLAY_STATE = 1028;

    private static final int FEEDBACK_ON_PLAY = 2003;
    private static final int FEEDBACK_ON_PAUSE = 2004;
    private static final int FEEDBACK_ON_STOP = 2005;
    private static final int FEEDBACK_IS_PLAYING = 2007;
    private static final int FEEDBACK_CURRENT = 2008;
    private static final int FEEDBACK_MEDIA_CHANGE = 2010;
    private static final int FEEDBACK_GET_CURRENT = 2011;
    private static final int FEEDBACK_IS_FIRST = 2016;
    private static final int FEEDBACK_IS_LAST = 2017;
    private static final int FEEDBACK_IS_PLAYABLE = 2020;
    private static final int FEEDBACK_PLAY_STATE = 2023;

    private static final int CONNECTION_ADD = 3001;
    private static final int CONNECTION_REMOVE = 3002;

    private final List<Messenger> clients = new ArrayList<>();

    private boolean connected = false;
    private boolean playing = false;
    private String title = "";
    private String artist = "";
    private String album = "";
    private long durationMs = 0L;
    private long elapsedMs = 0L;
    private String imageUrl = "";

    private final Handler incomingHandler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message msg) {
            if (msg == null) {
                return;
            }
            switch (msg.what) {
                case CONNECTION_ADD:
                    if (msg.replyTo != null && !containsClient(msg.replyTo)) {
                        clients.add(msg.replyTo);
                    }
                    sendToClient(msg.replyTo, FEEDBACK_MEDIA_CHANGE, buildMediaBundle());
                    sendToClient(msg.replyTo, currentPlayStateWhat(), buildMediaBundle());
                    sendCommandToCarPlay("query");
                    break;
                case CONNECTION_REMOVE:
                    if (msg.replyTo != null) {
                        removeClient(msg.replyTo);
                    }
                    break;
                case CONTROL_PLAYING: {
                    Bundle b = new Bundle();
                    b.putBoolean("media_playing", playing);
                    sendToClient(msg.replyTo, FEEDBACK_IS_PLAYING, b);
                    break;
                }
                case CONTROL_CURRENT:
                    sendToClient(msg.replyTo, FEEDBACK_CURRENT, buildMediaBundle());
                    break;
                case CONTROL_GET_CURRENT:
                    sendToClient(msg.replyTo, FEEDBACK_GET_CURRENT, buildMediaBundle());
                    break;
                case CONTROL_IS_FIRST: {
                    Bundle b = new Bundle();
                    b.putBoolean("is_first", false);
                    sendToClient(msg.replyTo, FEEDBACK_IS_FIRST, b);
                    break;
                }
                case CONTROL_IS_LAST: {
                    Bundle b = new Bundle();
                    b.putBoolean("is_last", false);
                    sendToClient(msg.replyTo, FEEDBACK_IS_LAST, b);
                    break;
                }
                case CONTROL_IS_PLAYABLE: {
                    Bundle b = new Bundle();
                    b.putBoolean("media_playable", true);
                    sendToClient(msg.replyTo, FEEDBACK_IS_PLAYABLE, b);
                    break;
                }
                case CONTROL_REQUEST_PLAY_STATE: {
                    Bundle b = new Bundle();
                    // FlowPlayControl: 1=PLAYING, 2=PAUSED
                    b.putInt("play_state", playing ? 1 : 2);
                    sendToClient(msg.replyTo, FEEDBACK_PLAY_STATE, b);
                    break;
                }
                case CONTROL_NEXT:
                    sendCommandToCarPlay("next");
                    break;
                case CONTROL_PRE:
                    sendCommandToCarPlay("prev");
                    break;
                case CONTROL_PLAY:
                    sendCommandToCarPlay("play");
                    break;
                case CONTROL_PAUSE:
                    sendCommandToCarPlay("pause");
                    break;
                case CONTROL_STOP:
                    sendCommandToCarPlay("stop");
                    break;
                default:
                    break;
            }
        }
    };

    private final Messenger messenger = new Messenger(incomingHandler);

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            sendBroadcast(new Intent(ACTION_MEDIA_SERVICE_STARTED));
        } catch (Throwable ignored) {
        }
        sendCommandToCarPlay("query");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && MediaStateReceiver.ACTION_MEDIA_STATE.equals(intent.getAction())) {
            boolean prevConnected = connected;
            boolean prevPlaying = playing;
            String prevDisplay = buildDisplayTitle();
            String prevImageUrl = imageUrl;

            connected = intent.getBooleanExtra("connected", connected);
            playing = intent.getBooleanExtra("playing", playing);
            if (intent.hasExtra("title")) {
                title = safe(intent.getStringExtra("title"));
            }
            if (intent.hasExtra("artist")) {
                artist = safe(intent.getStringExtra("artist"));
            }
            if (intent.hasExtra("album")) {
                album = safe(intent.getStringExtra("album"));
            }
            if (intent.hasExtra("duration_ms")) {
                durationMs = Math.max(0L, intent.getLongExtra("duration_ms", 0L));
            }
            if (intent.hasExtra("elapsed_ms")) {
                elapsedMs = Math.max(0L, intent.getLongExtra("elapsed_ms", 0L));
            }
            if (intent.hasExtra("image_url")) {
                imageUrl = safe(intent.getStringExtra("image_url"));
            }

            String curDisplay = buildDisplayTitle();
            Bundle mediaBundle = buildMediaBundle();
            if (!curDisplay.equals(prevDisplay)
                    || !imageUrl.equals(prevImageUrl)
                    || intent.getBooleanExtra("force_push", false)) {
                broadcastToClients(FEEDBACK_MEDIA_CHANGE, mediaBundle);
            }
            if (playing != prevPlaying || connected != prevConnected || intent.getBooleanExtra("force_push", false)) {
                broadcastToClients(currentPlayStateWhat(), mediaBundle);
            }
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return messenger.getBinder();
    }

    private int currentPlayStateWhat() {
        if (!connected) {
            return FEEDBACK_ON_STOP;
        }
        return playing ? FEEDBACK_ON_PLAY : FEEDBACK_ON_PAUSE;
    }

    private String buildDisplayTitle() {
        if (!title.isEmpty()) {
            return artist.isEmpty() ? title : (title + " - " + artist);
        }
        return connected ? "CarPlay 已连接" : "等待 CarPlay 连接";
    }

    private Bundle buildMediaBundle() {
        Bundle b = new Bundle();
        String display = buildDisplayTitle();
        b.putBoolean("media_is_null", false);
        b.putInt("media_index", 0);
        b.putString("media_uuid", "carplay-" + display.hashCode());
        b.putString("media_name", display);
        b.putString("media_author", artist);
        b.putString("media_group_name", album);
        b.putString("media_image", imageUrl);
        b.putString("media_type", "song");
        b.putLong("media_duration", durationMs);
        b.putLong("media_duration_current", elapsedMs);
        b.putBoolean("media_is_favorable", false);
        b.putBoolean("media_is_favored", false);
        b.putInt("media_playmode", 0);
        b.putBoolean("change_by_play", true);
        b.putBoolean("media_share_enable", false);
        return b;
    }

    private void sendCommandToCarPlay(String cmd) {
        try {
            Intent i = new Intent(ACTION_MEDIA_CONTROL);
            i.setPackage(CARPLAY_PKG);
            i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
            i.putExtra("cmd", cmd);
            sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }

    private boolean containsClient(Messenger m) {
        IBinder target = m.getBinder();
        for (Messenger c : clients) {
            if (c.getBinder().equals(target)) {
                return true;
            }
        }
        return false;
    }

    private void removeClient(Messenger m) {
        IBinder target = m.getBinder();
        for (int i = clients.size() - 1; i >= 0; i--) {
            if (clients.get(i).getBinder().equals(target)) {
                clients.remove(i);
            }
        }
    }

    private void sendToClient(Messenger client, int what, Bundle data) {
        if (client == null) {
            return;
        }
        try {
            Message msg = Message.obtain(null, what);
            if (data != null) {
                msg.setData(data);
            }
            client.send(msg);
        } catch (RemoteException e) {
            removeClient(client);
        } catch (Throwable ignored) {
        }
    }

    private void broadcastToClients(int what, Bundle data) {
        for (int i = clients.size() - 1; i >= 0; i--) {
            Messenger c = clients.get(i);
            try {
                Message msg = Message.obtain(null, what);
                if (data != null) {
                    msg.setData(new Bundle(data));
                }
                c.send(msg);
            } catch (RemoteException e) {
                clients.remove(i);
            } catch (Throwable ignored) {
            }
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
