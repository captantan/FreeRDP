/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: what closing a session window asks about its sessions (roadmap 8.1).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.freerdp.freerdpcore.R;

import java.util.ArrayList;
import java.util.List;

/**
 * The questions about running sessions when a session window closes (package 8.1, the owner's
 * wish: a closed window's sessions should not go on unnoticed, and closing the last window should
 * offer to close everything).
 *
 * <ul>
 * <li><b>Back on the connection list</b> closes the window (outside a desktop window with tabs):
 * if sessions would go on, it asks first ({@link #askBeforeClosing}): "Leave running",
 * "Disconnect" (the last window: "Disconnect all") or "Cancel".</li>
 * <li><b>The window is closed by the system</b> (its caption bar's ×, a swipe in Recents): the app
 * is not asked first, so the question comes after ({@link #afterClose}). The window's sessions have
 * gone to the session window used last on the same display (package 6.1b), which asks "Keep" or
 * "Disconnect"; with no such window, but one on another display, that one asks "Leave running" or
 * "Disconnect". In desktop windowing neither is asked (the owner, after the fourth test build:
 * too much there; the sessions stay as tabs). With no session window left, a small dialog of its own ({@link
 * ClosePromptActivity}) asks "Close all sessions?" if any session is still running. That one is
 * opened while the last window pauses on its way out ({@link #windowFinishing}): once it is gone,
 * Android does not let the app open it. If it does not appear, the question is an alert in the
 * notification shade ("Disconnect all").</li>
 * </ul>
 * A window closed after its own question (or with nothing running) asks nothing more. UI thread.
 *
 * <p>Log (tag {@code captantan.session}, INFO): {@code close: ...}.
 */
final class ClosePrompts
{
	private static final String TAG = SessionRegistry.TAG;
	/**
	 * How long the "Close all sessions?" dialog may take to appear before it is asked in a
	 * notification instead. 8.1 guessed 2 s; package 8.3 logs how long it took
	 * ({@code close: "Close all sessions?" shown N ms after it was asked for}).
	 */
	private static final long SHOWN_CHECK_MS = 2000;
	/** When "Close all sessions?" was last asked for (uptime ms), for its log. */
	static long lastAsked;

	/** The question shown in a window after another one closed, and the sessions it names. */
	private static AlertDialog afterDialog;
	private static SessionWindow afterWindow;
	private static final List<SessionHost> afterSessions = new ArrayList<>();
	private static Handler handler;

	private ClosePrompts()
	{
	}

	/** The live sessions that are not ending, of {@code from}. */
	static List<SessionHost> running(List<SessionHost> from)
	{
		final List<SessionHost> out = new ArrayList<>();
		for (SessionHost h : from)
		{
			if (h.isLive() && !h.isEnding())
				out.add(h);
		}
		return out;
	}

	static String names(List<SessionHost> hosts)
	{
		final StringBuilder b = new StringBuilder();
		for (SessionHost h : hosts)
		{
			if (b.length() > 0)
				b.append(", ");
			b.append(h.getTitle());
		}
		return b.toString();
	}

	private static boolean isLastWindow(SessionWindow window)
	{
		for (SessionWindow w : SessionTabs.getWindows())
		{
			if (w != window && !w.getActivity().isFinishing())
				return false;
		}
		return true;
	}

	// ****************************************************************************
	// Back on the connection list

	/**
	 * Back on the page is about to close {@code window}. If sessions would go on (its tabs, or any
	 * session if it is the last window) this asks first and closes the window on "Leave running"
	 * or "Disconnect"; true if it asked. False: nothing runs, the caller closes as before.
	 */
	static boolean askBeforeClosing(SessionWindow window, Runnable close)
	{
		final Activity activity = window.getActivity();
		final boolean last = isLastWindow(window);
		final List<SessionHost> named =
		    running(last ? SessionRegistry.getSessions() : SessionTabs.tabsOf(window));
		if (named.isEmpty())
			return false;
		Log.i(TAG, "close: Back on " + window.getName() + "'s connection list asks first (" +
		               (last ? "the last window" : "its tabs") + ": " + named + ")");
		final int n = named.size();
		final String list = names(named);
		new MaterialAlertDialogBuilder(activity)
		    .setTitle(last ? R.string.captantan_close_all_title
		                   : R.string.captantan_close_window_title)
		    .setMessage(activity.getResources().getQuantityString(
		        last ? R.plurals.captantan_close_all_message
		             : R.plurals.captantan_close_window_message,
		        n, list))
		    .setPositiveButton(R.string.captantan_back_leave,
		                       (d, w) -> {
			                       Log.i(TAG, "close: " + window.getName() + ": leave running " +
			                                      named);
			                       window.closeAsked = true;
			                       close.run();
		                       })
		    .setNegativeButton(last ? R.string.captantan_action_disconnect_all
		                            : R.string.captantan_back_disconnect,
		                       (d, w) -> {
			                       Log.i(TAG, "close: " + window.getName() + ": disconnect " +
			                                      named);
			                       window.closeAsked = true;
			                       for (SessionHost h : running(named))
				                       h.disconnect("asked for when " + window.getName() +
				                                    " closed");
			                       close.run();
		                       })
		    .setNeutralButton(android.R.string.cancel,
		                      (d, w) -> Log.i(TAG, "close: " + window.getName() + ": cancelled"))
		    .show();
		return true;
	}

	// ****************************************************************************
	// After the system closed a window

	/**
	 * {@code closed} closed (finishing, not recreated); its tabs {@code left} went to {@code heir}
	 * (null: to no window). Asks what to do with them, unless the window asked already.
	 */
	static void afterClose(SessionWindow closed, SessionWindow heir, List<SessionHost> left)
	{
		if (closed.closeAsked)
			return;
		final List<SessionHost> moved = running(left);
		final List<SessionWindow> open = new ArrayList<>();
		for (SessionWindow w : SessionTabs.getWindows())
		{
			if (w != closed && !w.getActivity().isFinishing() && !w.getActivity().isDestroyed())
				open.add(w);
		}
		if (open.isEmpty())
		{
			final List<SessionHost> all = running(SessionRegistry.getSessions());
			if (all.isEmpty())
				return;
			askCloseAll(closed, all, "closed");
			return;
		}
		if (moved.isEmpty())
			return;
		final SessionWindow asker = (heir != null && open.contains(heir))
		                                ? heir
		                                : open.get(open.size() - 1);
		// In desktop windowing the other windows are on screen beside it, with their tabs: the
		// owner found a question each time too much. Its sessions go on as tabs of the heir (6.1b);
		// "Move to window" and dragging a tab (TabDrag) move them. "Close all sessions?" still
		// comes when the last window closes.
		if (SessionLauncher.isDesktopWindowing(asker.getActivity()))
		{
			Log.i(TAG, "close: " + closed.getName() + " closed with " + moved.size() +
			               " session(s) running; desktop windowing, nothing asked (" +
			               (asker == heir ? "they are tabs of " + asker.getName()
			                              : "they are in no window") +
			               "): " + moved);
			// Package 8.3 (the owner's choice): the window that took them says so, without
			// coming to the front; minimised, it says so when it is shown again.
			if (asker == heir)
				heir.say(heir.getActivity().getResources().getQuantityString(
				             R.plurals.captantan_close_moved_here, moved.size(), names(moved)),
				         moved.size() + " tab(s) from " + closed.getName());
			return;
		}
		askInWindow(asker, closed, moved, asker == heir);
	}

	private static void askInWindow(SessionWindow asker, SessionWindow closed,
	                                List<SessionHost> moved, boolean here)
	{
		// A question already open there takes these sessions too.
		if (afterDialog != null && afterDialog.isShowing() && afterWindow == asker)
		{
			for (SessionHost h : moved)
			{
				if (!afterSessions.contains(h))
					afterSessions.add(h);
			}
			afterDialog.dismiss();
		}
		else
		{
			dismissAfter();
			afterSessions.clear();
			afterSessions.addAll(moved);
		}
		final List<SessionHost> named = running(afterSessions);
		if (named.isEmpty())
			return;
		final Activity activity = asker.getActivity();
		Log.i(TAG, "close: " + closed.getName() + " closed with " + named.size() +
		               " session(s) running; " + asker.getName() + " asks (" +
		               (here ? "they are its tabs now" : "they are in no window") + "): " + named);
		final String list = names(named);
		afterWindow = asker;
		afterDialog =
		    new MaterialAlertDialogBuilder(activity)
		        .setTitle(R.string.captantan_close_moved_title)
		        .setMessage(activity.getResources().getQuantityString(
		            here ? R.plurals.captantan_close_moved_message
		                 : R.plurals.captantan_close_background_message,
		            named.size(), list))
		        .setPositiveButton(here ? R.string.captantan_close_keep
		                                : R.string.captantan_back_leave,
		                           (d, w) -> Log.i(TAG, "close: keep " + running(named)))
		        .setNegativeButton(R.string.captantan_back_disconnect,
		                           (d, w) -> {
			                           Log.i(TAG, "close: disconnect " + running(named));
			                           for (SessionHost h : running(named))
				                           h.disconnect("asked for after " + closed.getName() +
				                                        " closed");
		                           })
		        .create();
		afterDialog.setOnDismissListener(d -> {
			if (afterDialog == d)
			{
				afterDialog = null;
				afterWindow = null;
				afterSessions.clear();
			}
		});
		afterDialog.show();
	}

	/** The window that shows the question closes too: the question goes. */
	static void windowClosing(SessionWindow window)
	{
		if (afterWindow == window)
			dismissAfter();
	}

	private static void dismissAfter()
	{
		final AlertDialog d = afterDialog;
		afterDialog = null;
		afterWindow = null;
		if (d != null && d.isShowing())
			d.dismiss();
	}

	/**
	 * {@code window} is pausing because it closes (its ×, a swipe in Recents), still on screen: if
	 * it is the last session window and sessions run, "Close all sessions?" opens now, while
	 * Android still lets the app open it (after the window is gone it does not: a first build
	 * asked from onDestroy and the dialog never came).
	 */
	static void windowFinishing(SessionWindow window)
	{
		if (window.closeAsked || !isLastWindow(window))
			return;
		final List<SessionHost> all = running(SessionRegistry.getSessions());
		if (all.isEmpty())
			return;
		window.closeAsked = true;
		askCloseAll(window, all, "is closing");
	}

	/** No session window is left and sessions run: "Close all sessions?" in a dialog of its own. */
	private static void askCloseAll(SessionWindow closed, List<SessionHost> all, String when)
	{
		final Activity from = closed.getActivity();
		final int display = Displays.idOf(from);
		Log.i(TAG, "close: " + closed.getName() + " " + when + ", the last session window; " +
		               all.size() + " session(s) still running: asking whether to close all (" +
		               Displays.of(from) + "): " + all);
		final Intent ask = new Intent(from, ClosePromptActivity.class)
		                       .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
		                                 Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
		final long asked = SystemClock.uptimeMillis();
		lastAsked = asked;
		try
		{
			final ActivityOptions options = ActivityOptions.makeBasic();
			if (display >= 0)
				options.setLaunchDisplayId(display);
			from.startActivity(ask, options.toBundle());
		}
		catch (RuntimeException e)
		{
			Log.w(TAG, "close: the \"Close all sessions?\" dialog could not be opened", e);
			return;
		}
		if (handler == null)
			handler = new Handler(Looper.getMainLooper());
		final android.content.Context app = from.getApplicationContext();
		handler.postDelayed(() -> {
			if (ClosePromptActivity.lastShown >= asked)
				return;
			final List<SessionHost> now = running(SessionRegistry.getSessions());
			if (now.isEmpty() || !SessionTabs.getWindows().isEmpty())
				return;
			final boolean posted = SessionNotifications.postCloseAll(app, now, names(now));
			Log.w(TAG, "close: the \"Close all sessions?\" dialog did not appear within " +
			               SHOWN_CHECK_MS + " ms (the system may not let the app open it now); " +
			               (posted ? "asked in a notification instead"
			                       : "notifications are off, the sessions go on") +
			               ": " + now);
		}, SHOWN_CHECK_MS);
	}
}
