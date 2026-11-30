/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: "Close all sessions?" after the last session window closed (roadmap 8.1).
 */

package com.freerdp.freerdpcore.captantan;

import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.freerdp.freerdpcore.R;

import java.util.List;

/**
 * The question after the last session window closed while sessions run ({@link ClosePrompts}): a
 * dialog with no window behind it (a translucent theme), "Leave running" or "Disconnect all".
 * Leaving it any other way (Back, a tap outside) leaves the sessions running. It names the sessions
 * running when it appears; if none are, it closes at once.
 */
public final class ClosePromptActivity extends AppCompatActivity
{
	private static final String TAG = SessionRegistry.TAG;
	/** When it last appeared (uptime ms), for ClosePrompts' check. */
	static long lastShown;

	@Override protected void onCreate(Bundle savedInstanceState)
	{
		super.onCreate(savedInstanceState);
		lastShown = SystemClock.uptimeMillis();
		SessionNotifications.cancelCloseAll(this);
		final List<SessionHost> all = ClosePrompts.running(SessionRegistry.getSessions());
		if (all.isEmpty())
		{
			Log.i(TAG, "close: \"Close all sessions?\" not needed any more, nothing runs");
			finish();
			return;
		}
		// Package 8.3: how long Android took, for the notification's fallback time.
		final long after = (ClosePrompts.lastAsked > 0) ? lastShown - ClosePrompts.lastAsked : -1;
		Log.i(TAG, "close: \"Close all sessions?\" shown " +
		               (after >= 0 ? after + " ms after it was asked for " : "") + "(" +
		               Displays.of(this) + "): " + all);
		new MaterialAlertDialogBuilder(this)
		    .setTitle(R.string.captantan_close_all_title)
		    .setMessage(getResources().getQuantityString(R.plurals.captantan_close_all_message,
		                                                 all.size(), ClosePrompts.names(all)))
		    .setPositiveButton(R.string.captantan_back_leave,
		                       (d, w) -> Log.i(TAG, "close: all: leave running " + all))
		    .setNegativeButton(R.string.captantan_action_disconnect_all,
		                       (d, w) -> {
			                       final List<SessionHost> now =
			                           ClosePrompts.running(SessionRegistry.getSessions());
			                       Log.i(TAG, "close: all: disconnect " + now);
			                       for (SessionHost h : now)
				                       h.disconnect("asked for after the last window closed");
		                       })
		    .setOnDismissListener(d -> finish())
		    .show();
	}

	@Override public void finish()
	{
		super.finish();
		overridePendingTransition(0, 0);
	}
}
