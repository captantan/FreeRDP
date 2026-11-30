/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: where a session opens (this window or a new one), and bringing a window to the
 * front.
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Display;

import androidx.preference.PreferenceManager;

import com.freerdp.freerdpcore.presentation.HomeActivity;
import com.freerdp.freerdpcore.presentation.SessionActivity;

import java.util.List;

/**
 * Every launch of a session window from inside the app goes through here (package 2.2), so that
 * the rules of package 2.1 (a session is shown in at most one window, a window shows one session)
 * and the app's "Open new connections" setting are kept in one place.
 *
 * <p><b>How windows are keyed.</b> A session window is a task of its own (SessionActivity has its
 * own task affinity). A window is not keyed by its connection: it shows whatever it was last
 * pointed at, and its activity's intent is kept naming that session ({@link #intentFor}: the
 * session's token, plus its connection reference or link). So:
 * <ul>
 * <li>A plain launch ({@link SessionWindow#LAUNCH_FLAGS}) reaches the session window that was used
 * last and re-points it ("this window").
 * <li>A new window is a new document task ({@link #NEW_WINDOW_FLAGS}): its own entry in Recents,
 * which goes away when the window closes (autoRemoveFromRecents).
 * <li>A window that the system recreates (a configuration change it handles by recreating, or a
 * restore after the process died) shows the session it showed last: {@link SessionWindow} saves
 * the intent of that session in its saved state. If the session still lives, it is attached; if
 * the process had died, the same connection is made again, as upstream does for a restored task.
 * </ul>
 */
public final class SessionLauncher
{
	/**
	 * A new session window: a new document task. FLAG_ACTIVITY_LAUNCH_ADJACENT asks for it to be
	 * put beside the window it was opened from; the system honours it in split screen (and on
	 * large screens where it offers split screen), and ignores it on a phone in full screen and in
	 * desktop windowing, where the window is placed as any new window.
	 */
	public static final int NEW_WINDOW_FLAGS =
	    SessionWindow.LAUNCH_FLAGS | Intent.FLAG_ACTIVITY_NEW_DOCUMENT |
	    Intent.FLAG_ACTIVITY_MULTIPLE_TASK | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT;

	/**
	 * The app-wide setting "Open new connections" (settings_app_ui.xml). The default is
	 * {@link #THIS_WINDOW} since package 6.1b (was {@link #NEW_WINDOW_IN_DESKTOP}).
	 */
	public enum Placement
	{
		/**
		 * The session window, which then lets go of the session it showed; that session goes on
		 * as a tab of the window (package 6.1b; its tab strip shows it in a desktop window).
		 */
		THIS_WINDOW("this_window"),
		/** Always a new window. */
		NEW_WINDOW("new_window"),
		/** A new window while the system is in desktop windowing, else the session window. */
		NEW_WINDOW_IN_DESKTOP("desktop");

		/** Stored in the app's settings. Never change. */
		final String stored;

		Placement(String stored)
		{
			this.stored = stored;
		}
	}

	/** Key of the setting; must equal @string/captantan_pref_key_new_connection_window. */
	static final String PREF_KEY = "captantan_new_connection_window";

	/**
	 * Package 6.1b, app-wide state: true once the old default was moved to the new one
	 * ({@link #migrateDefault}). Permanent once released.
	 */
	static final String PREF_DEFAULT_MOVED = "captantan_new_connection_default_moved";

	private static final String TAG = SessionRegistry.TAG;

	private SessionLauncher()
	{
	}

	// ****************************************************************************
	// The setting

	public static Placement getPlacement(Context context)
	{
		final SharedPreferences prefs =
		    PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
		final String stored = prefs.getString(PREF_KEY, Placement.THIS_WINDOW.stored);
		for (Placement p : Placement.values())
		{
			if (p.stored.equals(stored))
				return p;
		}
		return Placement.THIS_WINDOW;
	}

	/**
	 * Package 6.1b, once per install, at app start: the default of "Open new connections" moved
	 * from {@code desktop} to {@code this_window} (one window, sessions as its tabs). The app's
	 * settings screen stores a setting's default when the app first runs, so a stored
	 * {@code desktop} cannot be told from a choice: it becomes {@code this_window}. A stored
	 * {@code this_window} or {@code new_window} was chosen and is kept. Afterwards every value is
	 * kept, {@code desktop} too.
	 */
	public static void migrateDefault(Context context)
	{
		final SharedPreferences prefs =
		    PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
		if (prefs.getBoolean(PREF_DEFAULT_MOVED, false))
			return;
		final String was = prefs.getString(PREF_KEY, null);
		final SharedPreferences.Editor edit = prefs.edit().putBoolean(PREF_DEFAULT_MOVED, true);
		if (Placement.NEW_WINDOW_IN_DESKTOP.stored.equals(was))
			edit.putString(PREF_KEY, Placement.THIS_WINDOW.stored);
		edit.apply();
		Log.i(TAG, "open new connections: " +
		               (Placement.NEW_WINDOW_IN_DESKTOP.stored.equals(was)
		                    ? "desktop -> this_window (the new default, package 6.1b)"
		                    : "kept " + (was != null ? was : "the default (none stored)")));
	}

	/**
	 * True while the window of {@code activity} is in desktop windowing: Android's desktop
	 * windowing and Samsung DeX run apps in freeform windows, also when a window is maximised.
	 * Split screen and picture-in-picture are not desktop windowing. Android has no public call
	 * for the windowing mode; the activity's configuration prints it ("mWindowingMode=freeform",
	 * since Android 9). Older DeX has its own flag in the configuration, read where it exists.
	 */
	public static boolean isDesktopWindowing(Activity activity)
	{
		return describeWindowing(activity).startsWith("yes");
	}

	/**
	 * "yes (...)" or "no (...)", with what each test found (in the launch's log line, package
	 * 3.3): the freeform windowing mode, Samsung's DeX flag, and the multi-window state.
	 */
	static String describeWindowing(Activity activity)
	{
		if (activity == null)
			return "no (no activity)";
		final Configuration config = activity.getResources().getConfiguration();
		final String text = config.toString();
		final String mode = configValue(text, "mWindowingMode=");
		final boolean freeform = "freeform".equals(mode);
		String dex;
		boolean dexOn = false;
		try
		{
			final Class<?> type = config.getClass();
			final int enabled = type.getField("SEM_DESKTOP_MODE_ENABLED").getInt(type);
			final int value = type.getField("semDesktopModeEnabled").getInt(config);
			dexOn = (enabled == value);
			dex = String.valueOf(value) + (dexOn ? " (on)" : "");
		}
		catch (ReflectiveOperationException | RuntimeException e)
		{
			dex = "none"; // not a Samsung device, or not this version of DeX
		}
		return ((freeform || dexOn) ? "yes" : "no") + " (windowing mode " + mode + ", display's " +
		    configValue(text, "mDisplayWindowingMode=") + ", DeX flag " + dex + ", multi-window " +
		    activity.isInMultiWindowMode() + ")";
	}

	/** A value of the window configuration in Configuration.toString(), or "?". */
	static String configValue(String text, String name)
	{
		final int at = text.indexOf(name);
		return (at < 0) ? "?" : text.substring(at + name.length()).split("[ ,}]", 2)[0];
	}

	/** Whether a session opened now from {@code activity} gets a new window. */
	public static boolean opensInNewWindow(Activity activity)
	{
		switch (getPlacement(activity))
		{
			case NEW_WINDOW:
				return true;
			case THIS_WINDOW:
				return false;
			default:
				return isDesktopWindowing(activity);
		}
	}

	// ****************************************************************************
	// Intents

	/**
	 * An intent that names a live session: its token, and what it was launched with (connection
	 * reference or link), so that the same connection is made again if the session is gone by the
	 * time the intent is used. No flags.
	 */
	public static Intent intentFor(Context context, SessionHost host)
	{
		final Intent intent = new Intent(context, SessionActivity.class);
		intent.putExtra(SessionWindow.EXTRA_SESSION, host.getToken());
		final Uri link = host.getOpenUri();
		if (host.getBookmark() == null && link != null)
			intent.setData(link);
		else if (host.getLaunchKey() != null)
			intent.putExtra(SessionActivity.PARAM_CONNECTION_REFERENCE, host.getLaunchKey());
		return intent;
	}

	// ****************************************************************************
	// Launches

	/**
	 * Opens a connection that the connection list (or a shortcut, or a search) asks for. The
	 * intent names it by connection reference; it must have no flags yet. {@code options} may
	 * name the display it is for (upstream's display question, "Open on"); else it is for the
	 * display of {@code from}.
	 *
	 * <ul>
	 * <li>A live session that a window shows: that window comes to the front. Package 6.2 (the
	 * owner's choice): a launch from the connection list, or onto a display picked for it, brings
	 * a session shown on another display to this one instead.</li>
	 * <li>Otherwise the setting decides. A new window opens on the display, at the connection's
	 * bounds for it. "This window" is the session window of that display (package 6.2: each
	 * display has its own), else the window used last there, which becomes it: it is handed the
	 * launch ({@link SessionWindow#deliver}); a display with no window gets a new session window,
	 * a task of its own, at the session window's bounds for it.</li>
	 * </ul>
	 * Outside desktop windowing, a launch onto the launching activity's own display that no
	 * session window there takes is a plain launch, as before package 6.2.
	 */
	public static void launch(Activity from, Intent intent, Bundle options)
	{
		final int asked = Displays.askedId(options);
		final int display = (asked != Display.INVALID_DISPLAY) ? asked : Displays.idOf(from);
		// Package 8.1: a launch from a window's page (the connection list in the window), which
		// opens in that window as long as the setting is "this window" and it is for its display.
		final SessionWindow page = pageOf(from);
		final boolean moves =
		    (from instanceof HomeActivity) || page != null || asked != Display.INVALID_DISPLAY;
		final String fromText = from.getLocalClassName() + " on " + Displays.of(from);
		final SessionHost live = SessionRegistry.find(SessionWindow.launchKey(intent));
		final boolean newWindow = opensInNewWindow(from);
		boolean take = false;
		if (live != null && live.getWindow() != null)
		{
			final SessionWindow shownIn = live.getWindow();
			if (moves && !isOn(shownIn, display))
			{
				take = true;
				Log.i(TAG, "move: " + live + ", shown in " + shownIn.getName() + " on " +
				               Displays.of(shownIn.getActivity()) + ", goes to display " + display +
				               " (a launch from " + fromText + ")");
			}
			else if (bringToFront(shownIn, fromText))
				return;
		}
		// Package 6.1b: a session that is a tab of a window is shown in that window (unless the
		// setting asks for a new window, which then takes it, as before). Package 6.2: a window
		// on the display the launch is for.
		final SessionWindow tabOf =
		    (live != null && !newWindow && !take) ? SessionTabs.ownerOf(live) : null;
		if (tabOf != null && !tabOf.getActivity().isFinishing() &&
		    (!moves || isOn(tabOf, display)) &&
		    bringToFront(tabOf, fromText + " (" + live + " is its tab)"))
		{
			tabOf.switchTo(live, "a launch from " + from.getLocalClassName());
			return;
		}
		if (live != null)
			intent.putExtra(SessionWindow.EXTRA_SESSION, live.getToken());
		if (take)
			intent.putExtra(SessionWindow.EXTRA_TAKE, true);

		final boolean desktop = isDesktopWindowing(from);
		SessionWindow here = newWindow                              ? null
		                     : (page != null && isOn(page, display)) ? page
		                                                             : sessionWindowOn(display);
		// 7.2b (from the 6.2 review): a window whose task cannot be brought to the front is not
		// handed the launch, which would then happen out of sight; a new session window opens.
		final boolean unreachable = here != null && !bringToFront(here, fromText);
		if (unreachable)
		{
			Log.w(TAG, "launch not handed to " + here.getName() +
			               ": its task could not be brought to the front");
			here = null;
		}
		final boolean ownTask = !newWindow && here == null &&
		                        (unreachable || desktop || display != Displays.idOf(from));
		Log.i(TAG, "launch from " + fromText + (page != null ? " (its connection list)" : "") +
		               ": " + (live != null ? live.toString() : "new connection") + " opens in " +
		               (newWindow  ? "a new window"
		                : here == page && here != null ? "this window " + here.getName() + " (the tab of " +
		                                                     "its connection list)"
		                : here != null ? (here.isOwnWindow() ? "the window used last there, "
		                                                     : "the session window ") +
		                                     here.getName()
		                : ownTask      ? "a new session window"
		                               : "the session window") +
		               " on display " + display + " (setting " + getPlacement(from).stored +
		               ", desktop windowing " + describeWindowing(from) + ", asked display " +
		               Displays.asked(options) + ", session windows " + Displays.windows() + ")");
		if (here != null)
		{
			here.deliver(intent); // brought to the front above
			return;
		}
		if (newWindow)
		{
			// A new desktop window opens where the connection's last one was on that display
			// (packages 6.1, 6.2).
			intent.addFlags(newWindowFlags(from));
			startNewWindow(from, intent, WindowBounds.forLaunch(from, intent, display, desktop));
			// Package 8.1: the page that asked goes back to what its window showed (or closes).
			if (page != null)
				page.pageOpenedElsewhere();
			return;
		}
		if (ownTask)
		{
			// Package 6.2: a task of its own, so that the launch does not reach a window on
			// another display (a plain launch reaches the task Android finds first), where the
			// session window was last on that display (6.1b).
			intent.addFlags(newWindowFlags(from) & ~Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
			intent.putExtra(SessionWindow.EXTRA_SESSION_WINDOW, true);
			startNewWindow(from, intent, WindowBounds.forTabWindowLaunch(from, display, desktop));
			return;
		}
		intent.addFlags(SessionWindow.LAUNCH_FLAGS);
		from.startActivity(intent, options);
	}

	/** Package 8.1: the window of {@code from} if it shows its page (the connection list), else null. */
	private static SessionWindow pageOf(Activity from)
	{
		final SessionWindow w = SessionWindow.of(from);
		return (w != null && w.isPageShown()) ? w : null;
	}

	/**
	 * Package 8.1: a connection chosen on a window's page (a tap, Enter, the row menu's Connect).
	 * As a tap in the old list: a window that shows its session comes to the front (on another
	 * display the session comes here); a session that is a tab of this window is shown; else the
	 * setting decides, and "this window" is the page's own tab. The display question of upstream's
	 * list is not asked: another display is "Open on" in the row's menu.
	 */
	static void launchFromPage(SessionWindow page, String connectionReference, Bundle options)
	{
		launch(page.getActivity(), intentFor(page.getActivity(), connectionReference), options);
	}

	/** Whether the window is on {@code display}. */
	private static boolean isOn(SessionWindow window, int display)
	{
		return Displays.idOf(window.getActivity()) == display;
	}

	/**
	 * Package 6.2: the window a "this window" launch for {@code display} goes to: the display's
	 * session window (the one used last, if more); else, the owner's choice after the second run,
	 * the window used last on the display, a window of its own, which then becomes the display's
	 * session window ({@link SessionWindow#leaveFor}); null if the display has no window.
	 */
	private static SessionWindow sessionWindowOn(int display)
	{
		final List<SessionWindow> windows = SessionTabs.getWindows();
		SessionWindow own = null;
		for (int i = windows.size() - 1; i >= 0; i--)
		{
			final SessionWindow w = windows.get(i);
			if (w.getActivity().isFinishing() || !isOn(w, display))
				continue;
			if (!w.isOwnWindow())
				return w;
			if (own == null)
				own = w;
		}
		return own;
	}

	/**
	 * Package 6.2, a tap on a connection in the list (upstream's ExternalDisplayManager, before
	 * its display question). In desktop windowing (the owner's choice: no dialog) the connection
	 * opens for the list's display, by {@link #launch}; another display is picked with "Open on"
	 * in the connection's menu ({@link OpenOnMenu}). True then. Outside desktop windowing, as in
	 * package 6.1: a window that shows the connection's session comes to the front (true); else
	 * false, and upstream asks.
	 */
	public static boolean launchFromList(Activity from, String connectionReference)
	{
		if (!isDesktopWindowing(from))
			return bringToFrontIfShown(from, connectionReference);
		Log.i(TAG, "display question not asked (desktop windowing): for the list's " +
		               Displays.of(from) + "; others with Open on in the connection's menu");
		launch(from, intentFor(from, connectionReference), null);
		return true;
	}

	/** Package 6.2: "Open on" in a connection's menu: opens it for {@code display}. */
	static void launchOn(Activity from, String connectionReference, int display)
	{
		Log.i(TAG, "open on display " + display + ": " + connectionReference + " (asked from " +
		               from.getLocalClassName() + " on " + Displays.of(from) + ")");
		final ActivityOptions o = ActivityOptions.makeBasic();
		o.setLaunchDisplayId(display);
		launch(from, intentFor(from, connectionReference), o.toBundle());
	}

	private static Intent intentFor(Context context, String connectionReference)
	{
		final Intent intent = new Intent(context, SessionActivity.class);
		intent.putExtra(SessionActivity.PARAM_CONNECTION_REFERENCE, connectionReference);
		return intent;
	}

	/**
	 * A tap on a connection in the list whose live session a window shows (package 6.1): that
	 * window comes to the front, before anything else would be asked (upstream's display picker,
	 * shown when an external display is connected). False if no window shows a session of the
	 * connection; then the launch goes on as before.
	 */
	public static boolean bringToFrontIfShown(Activity from, String connectionReference)
	{
		final SessionHost live = SessionRegistry.find(connectionReference);
		final SessionWindow shownIn = (live != null) ? live.getWindow() : null;
		if (shownIn != null && bringToFront(shownIn, from.getLocalClassName() + " on " +
		                                                 Displays.of(from) + " (" + live +
		                                                 " is open there)"))
			return true;
		Displays.logPicker(from);
		return false;
	}

	/**
	 * Shows a live session from outside a session window (the switcher opened from the connection
	 * list): its window to the front if one shows it, else the setting decides where.
	 */
	public static void show(Activity from, SessionHost host)
	{
		if (host == null || !host.isLive())
			return;
		final SessionWindow shownIn = host.getWindow();
		if (shownIn != null && bringToFront(shownIn, from.getLocalClassName()))
			return;
		launch(from, intentFor(from, host), null);
	}

	/**
	 * A new window for a session. A session is shown in at most one window: if one shows it now,
	 * that window lets go of it and closes once the new one attaches (the switcher offers this
	 * only for a session that no window shows).
	 */
	public static void openInNewWindow(Activity from, SessionHost host, String askedFrom)
	{
		openInNewWindow(from, host, askedFrom, null);
	}

	/**
	 * {@link #openInNewWindow(Activity, SessionHost, String)} with the new window's top left
	 * corner at {@code at} (display pixels) in desktop windowing, or null for its connection's
	 * bounds (package 8.3: a tab dragged out and let go in its own window).
	 */
	static void openInNewWindow(Activity from, SessionHost host, String askedFrom,
	                            android.graphics.Point at)
	{
		if (host == null || !host.isLive())
			return;
		final Intent intent = intentFor(from, host);
		intent.addFlags(newWindowFlags(from));
		Log.i(TAG, "open in new window: " + host + " (asked from " + askedFrom + " on " +
		               Displays.of(from) + "; was " +
		               (host.getWindow() != null ? "in " + host.getWindow().getName()
		                                         : "in no window") +
		               ")");
		// A new desktop window opens where the connection's last one was (package 6.1), on the
		// display of the window it is opened from (6.2, the owner's choice for the eject).
		final boolean desktop = isDesktopWindowing(from);
		startNewWindow(from, intent,
		               (at != null && desktop)
		                   ? WindowBounds.forLaunchAt(from, host, Displays.idOf(from), at)
		                   : WindowBounds.forLaunch(from, host, Displays.idOf(from), desktop));
	}

	/**
	 * The flags of a new window launched from {@code from}. The session activity is singleTop, and
	 * Android delivers a launch to the top activity of the focused task when it is of the same
	 * class, even with FLAG_ACTIVITY_MULTIPLE_TASK (ActivityStarter.deliverToCurrentTopIfNeeded):
	 * from a session window, "open in new window" would only re-point that window (seen on a
	 * device). FLAG_ACTIVITY_PREVIOUS_IS_TOP tells Android not to count the launching activity as
	 * the top for that decision, so the launch makes its new task.
	 */
	private static int newWindowFlags(Activity from)
	{
		return (from instanceof SessionActivity)
		           ? NEW_WINDOW_FLAGS | Intent.FLAG_ACTIVITY_PREVIOUS_IS_TOP
		           : NEW_WINDOW_FLAGS;
	}

	/**
	 * Package 8.1: starts a launch meant to make a new window. Its options go with it, so that
	 * if Android hands it to a session window anyway, that window can send it again as it was
	 * ({@link NewWindowActivity}).
	 */
	private static void startNewWindow(Activity from, Intent intent, Bundle options)
	{
		if (options != null)
			intent.putExtra(NewWindowActivity.EXTRA_OPTIONS, options);
		intent.putExtra(NewWindowActivity.EXTRA_ASKED_AT, android.os.SystemClock.elapsedRealtime());
		from.startActivity(intent, options);
	}

	/**
	 * Brings the task of a session window to the front. False if the task was not found (then
	 * nothing happened).
	 */
	public static boolean bringToFront(SessionWindow window, String askedFrom)
	{
		final Activity activity = window.getActivity();
		final int taskId = activity.getTaskId();
		final ActivityManager am = activity.getSystemService(ActivityManager.class);
		final List<ActivityManager.AppTask> tasks = (am != null) ? am.getAppTasks() : null;
		if (tasks != null)
		{
			for (ActivityManager.AppTask task : tasks)
			{
				try
				{
					if (task.getTaskInfo().taskId != taskId)
						continue;
					task.moveToFront();
					Log.i(TAG, "bring to front: " + window.getName() + " (" +
					               (window.getHost() != null ? window.getHost().toString()
					                                         : "no session") +
					               ", task " + taskId + ", " + Displays.of(activity) +
					               "), asked from " + askedFrom);
					return true;
				}
				catch (IllegalArgumentException e)
				{
					// the task went away while we looked
				}
			}
		}
		Log.w(TAG, "bring to front: task " + taskId + " of " + window.getName() + " not found");
		return false;
	}

	/**
	 * The connection list (package 8.1: a session window's page). From a session window it is that
	 * window's page, whose session goes on as a tab ("+", the switcher's links). From anything
	 * else (a notification of a session that is gone, HomeActivity started over another app) the
	 * page of the session window on that display, which comes to the front, else of a new one.
	 * With {@code newConnection} its search opens, where a host name is typed for a quick connect
	 * or a connection is found.
	 */
	public static void showConnectionList(Activity from, boolean newConnection)
	{
		final String fromText = from.getLocalClassName() + " on " + Displays.of(from);
		final SessionWindow own = SessionWindow.of(from);
		if (own != null)
		{
			Log.i(TAG, "list asked for in " + own.getName() + (newConnection ? ", for a new connection"
			                                                                   : ""));
			own.showPage(newConnection ? "a new connection" : "the connection list asked for",
			             newConnection);
			return;
		}
		final int display = Displays.idOf(from);
		final SessionWindow here = sessionWindowOn(display);
		if (here != null && bringToFront(here, fromText + " (for the connection list)"))
		{
			Log.i(TAG, "list asked for from " + fromText + ": the page of " + here.getName() +
			               (newConnection ? ", for a new connection" : ""));
			here.showPage("asked for from " + from.getLocalClassName(), newConnection);
			return;
		}
		final Intent intent = SessionWindow.pageIntent(from, newConnection);
		final boolean desktop = isDesktopWindowing(from);
		Log.i(TAG, "list asked for from " + fromText + ": a new session window on display " +
		               display + (newConnection ? ", for a new connection" : "") +
		               " (desktop windowing " + desktop + ")");
		if (desktop)
		{
			// As a "this window" launch for a display with no session window (package 6.2): a
			// task of its own, where the session window was last on that display.
			intent.addFlags(newWindowFlags(from) & ~Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
			intent.putExtra(SessionWindow.EXTRA_SESSION_WINDOW, true);
			startNewWindow(from, intent, WindowBounds.forTabWindowLaunch(from, display, true));
			return;
		}
		intent.addFlags(SessionWindow.LAUNCH_FLAGS);
		final ActivityOptions o = ActivityOptions.makeBasic();
		o.setLaunchDisplayId(display);
		from.startActivity(intent, display != Display.INVALID_DISPLAY ? o.toBundle() : null);
	}
}
