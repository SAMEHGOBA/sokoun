package com.sam.sokoun;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fired at every window or session boundary. */
public class TickReceiver extends BroadcastReceiver {
    public static final String ACTION_TICK = "com.sam.sokoun.TICK";

    @Override public void onReceive(Context context, Intent intent) {
        SessionCtl.reconcile(context);
    }
}
