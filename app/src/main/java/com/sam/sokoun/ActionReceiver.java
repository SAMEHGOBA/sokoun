package com.sam.sokoun;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Notification actions. */
public class ActionReceiver extends BroadcastReceiver {
    public static final String ACTION_STOP = "com.sam.sokoun.STOP";

    @Override public void onReceive(Context context, Intent intent) {
        String a = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(a)) {
            SessionCtl.stopSession(context);
        }
    }
}
