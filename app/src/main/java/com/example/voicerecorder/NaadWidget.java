package com.example.voicerecorder;

import android.Manifest;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.widget.RemoteViews;

/**
 * Home-screen widget: one tap to start or stop recording (with live streaming if it is on),
 * a running timer, and pause/resume while recording. Tapping the rest opens the app.
 */
public class NaadWidget extends AppWidgetProvider {

    // last state pushed by the recording service
    private static volatile boolean rec, paused;
    private static volatile long elapsedMs, pushedAt;
    private static volatile String streamLabel = "";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        render(c);
    }

    /** Called by RecorderService whenever recording or stream state changes. */
    public static void push(Context c, boolean recording, boolean isPaused, long elapsed, String stream) {
        rec = recording;
        paused = isPaused;
        elapsedMs = elapsed;
        pushedAt = SystemClock.elapsedRealtime();
        streamLabel = stream == null ? "" : stream;
        render(c);
    }

    static void render(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, NaadWidget.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_naad);

        PendingIntent open = PendingIntent.getActivity(c, 10, new Intent(c, MainActivity.class)
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.wRoot, open);

        if (rec) {
            long base = SystemClock.elapsedRealtime() - elapsedMs
                    - (paused ? 0 : SystemClock.elapsedRealtime() - pushedAt);
            v.setChronometer(R.id.wTimer, base, null, !paused);
            v.setTextViewText(R.id.wState, (paused ? "Paused" : "● REC") + streamLabel);
            v.setInt(R.id.wRec, "setBackgroundResource", R.drawable.widget_btn_rec);
            v.setImageViewResource(R.id.wRec, R.drawable.ic_stop);
            v.setContentDescription(R.id.wRec, "Stop and save");
            v.setOnClickPendingIntent(R.id.wRec, service(c, RecorderService.ACTION_STOP, 11));
            v.setViewVisibility(R.id.wPauseBox, android.view.View.VISIBLE);
            v.setImageViewResource(R.id.wPause, paused ? R.drawable.ic_notif_play : R.drawable.ic_notif_pause);
            v.setContentDescription(R.id.wPause, paused ? "Resume" : "Pause");
            v.setOnClickPendingIntent(R.id.wPause, service(c,
                    paused ? RecorderService.ACTION_RESUME : RecorderService.ACTION_PAUSE, 12));
        } else {
            v.setChronometer(R.id.wTimer, SystemClock.elapsedRealtime(), null, false);
            boolean live = Storage.prefs(c).getBoolean("streamNext", false) && Storage.hasStreamTarget(c);
            v.setTextViewText(R.id.wState, "Naad  ·  " + (live ? "Ready, Live on" : "Ready"));
            v.setInt(R.id.wRec, "setBackgroundResource", R.drawable.widget_btn_idle);
            v.setImageViewResource(R.id.wRec, R.drawable.ic_mic);
            v.setContentDescription(R.id.wRec, "Record");
            v.setViewVisibility(R.id.wPauseBox, android.view.View.GONE);
            boolean canRecord = c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED;
            // without the microphone permission, open the app so it can ask
            v.setOnClickPendingIntent(R.id.wRec, canRecord ? PendingIntent.getForegroundService(c, 13,
                    new Intent(c, RecorderService.class).setAction(RecorderService.ACTION_WIDGET_START),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE) : open);
        }
        m.updateAppWidget(ids, v);
    }

    private static PendingIntent service(Context c, String action, int code) {
        return PendingIntent.getService(c, code, new Intent(c, RecorderService.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
