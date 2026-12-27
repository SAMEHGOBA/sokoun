package com.sam.sokoun;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Puts the schedule back on its feet after a restart or a clock change. */
public class BootReceiver extends BroadcastReceiver {

    @Override public void onReceive(Context context, Intent intent) {
        SessionCtl.reconcile(context);
    }
}
