/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: sends again a new-window launch that Android handed to a session window
 * (roadmap 8.1).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;

import java.util.HashSet;
import java.util.Set;

/**
 * A launch meant to make a new session window ("Open in new window", a connection opened in a new
 * window, a display's first session window) can reach an existing one instead: the session
 * activity is singleTop, and Android hands a launch to the top activity when it is of the same
 * class. {@link SessionLauncher}'s FLAG_ACTIVITY_PREVIOUS_IS_TOP keeps that from the window that
 * asks, but in desktop windowing with two windows the launch went to the other one (seen on the
 * tablet in the 8.1 review: the second "Open in new window" moved the tab into the first ejected
 * window). Such a launch is recognised in that window ({@link #misdelivered}) and sent again from
 * this activity (no UI, theme {@code Theme.NoDisplay}, a task of its own): it is the top then and
 * not a session window, so the launch makes its new task.
 *
 * <p>A launch is recognised by the time it was asked for ({@link #EXTRA_ASKED_AT}): one that no
 * window was made by, and asked for in the last seconds. A window's own launch handed back to it
 * (the system bringing its task back) was made a window by, or is old.
 */
public final class NewWindowActivity extends Activity
{
	private static final String TAG = SessionRegistry.TAG;
	/** The launch's options (bounds, display), to send it again as it was. */
	static final String EXTRA_OPTIONS = "com.freerdp.freerdpcore.captantan.new_window_options";
	/** When it was asked for (elapsedRealtime ms). */
	static final String EXTRA_ASKED_AT = "com.freerdp.freerdpcore.captantan.new_window_at";
	private static final String EXTRA_FORWARD = "com.freerdp.freerdpcore.captantan.forward";
	private static final String EXTRA_FORWARDED = "com.freerdp.freerdpcore.captantan.forwarded";
	/** A launch handed to a window later than this is not a fresh one. */
	private static final long FRESH_MS = 5000;

	/**
	 * The launches that made a window (their EXTRA_ASKED_AT), from the last {@link #FRESH_MS}:
	 * an older launch is not fresh whether it made a window or not, so it is dropped (package
	 * 8.3; before, the set only grew). UI thread.
	 */
	private static final Set<Long> made = new HashSet<>();

	/** A session window was made by {@code launch}. */
	static void opened(Intent launch)
	{
		final long now = SystemClock.elapsedRealtime();
		made.removeIf(at -> now - at > FRESH_MS || at > now);
		if (launch != null && launch.hasExtra(EXTRA_ASKED_AT))
			made.add(launch.getLongExtra(EXTRA_ASKED_AT, 0));
	}

	/**
	 * {@code intent} reached {@code window} through onNewIntent. If it is a fresh new-window
	 * launch that made no window, it is sent again from here and true is returned (the window
	 * keeps what it shows).
	 */
	static boolean misdelivered(SessionWindow window, Intent intent)
	{
		if (intent == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_MULTIPLE_TASK) == 0 ||
		    !intent.hasExtra(EXTRA_ASKED_AT))
			return false;
		final long at = intent.getLongExtra(EXTRA_ASKED_AT, 0);
		final long age = SystemClock.elapsedRealtime() - at;
		if (made.contains(at) || age < 0 || age > FRESH_MS)
			return false;
		if (intent.getBooleanExtra(EXTRA_FORWARDED, false))
		{
			Log.w(TAG, "launch: a new-window launch reached " + window.getName() +
			               " again after it was sent again; it is shown there");
			return false;
		}
		final Activity from = window.getActivity();
		Log.i(TAG, "launch: a new-window launch reached " + window.getName() + " (" +
		               Displays.of(from) + ", " + age + " ms after it was asked for): sent " +
		               "again from a window of no session");
		final Intent again = new Intent(intent);
		again.putExtra(EXTRA_FORWARDED, true);
		// From here the launching activity is not a session window: nothing to step over.
		again.setFlags(again.getFlags() & ~Intent.FLAG_ACTIVITY_PREVIOUS_IS_TOP);
		final Intent trampoline = new Intent(from, NewWindowActivity.class)
		                              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
		                                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK |
		                                        Intent.FLAG_ACTIVITY_NO_ANIMATION)
		                              .putExtra(EXTRA_FORWARD, again);
		final ActivityOptions o = ActivityOptions.makeBasic();
		final int display = Displays.idOf(from);
		if (display >= 0)
			o.setLaunchDisplayId(display);
		from.startActivity(trampoline, o.toBundle());
		return true;
	}

	@Override protected void onCreate(Bundle savedInstanceState)
	{
		super.onCreate(savedInstanceState);
		final Intent again = getIntent().getParcelableExtra(EXTRA_FORWARD);
		if (again != null)
		{
			final Bundle options = again.getBundleExtra(EXTRA_OPTIONS);
			try
			{
				startActivity(again, options);
			}
			catch (RuntimeException e)
			{
				Log.w(TAG, "launch: the new-window launch could not be sent again", e);
			}
		}
		finish();
		overridePendingTransition(0, 0);
	}
}
