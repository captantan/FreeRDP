/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: a connection's window comes back where and how large it was (roadmap 6.1).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Display;
import android.view.WindowManager;

import androidx.annotation.RequiresApi;
import androidx.preference.PreferenceManager;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.domain.BookmarkBase;
import com.freerdp.freerdpcore.domain.ConnectionReference;
import com.freerdp.freerdpcore.presentation.SessionActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * Remembers the bounds of a connection's desktop window and opens its next window there (package
 * 6.1), on each display (6.2).
 *
 * <p><b>What is stored</b>, per saved bookmark, as the state value
 * {@link ConnectionPrefs#STATE_WINDOW_BOUNDS}, and for the session window app-wide
 * ({@link #PREF_TAB_WINDOW}):
 * <ul>
 * <li>Format version 2 (package 6.2):
 * {@code 2;<left>,<top>,<right>,<bottom>;<w>x<h>;<dpi>[;<left>,<top>,<right>,<bottom>;<w>x<h>;<dpi>...]}:
 * one entry per display, the one written last first, at most {@link #MAX_DISPLAYS}. An entry is
 * the window's bounds in pixels of the display (the task's bounds, caption bar included), and the
 * size in pixels and the density of the display they were taken on. A display is known by that
 * size and density, not by its id: an external display gets a new id each time it is plugged in
 * (seen in package 6.2's first run).</li>
 * <li>Format version 1 (package 6.1, released in 3.33.1-captantan.11 and before):
 * {@code 1;<left>,<top>,<right>,<bottom>;<w>x<h>;<dpi>}, one entry. Still read, as an entry of
 * version 2; the next write turns it into version 2 and keeps it, unless the same display's
 * bounds replace it.</li>
 * </ul>
 * It is written when a desktop window that shows the bookmark's session stops (closed, minimised,
 * hidden behind another app) and when it lets go of the session (a switch, "Leave running"), and
 * only if it changed. Not stored: a window outside desktop windowing (full screen, split screen),
 * a window that covers the whole display (maximised by the system's caption button, which on the
 * tablet takes the whole display and hides the caption, or in full screen: the bounds from before
 * stay, so the next window opens at its normal size), a quick connect or a {@code freerdp://} link
 * (no bookmark; they open where the system puts them), and below API 30 (no window metrics).
 *
 * <p><b>When it is used.</b> A launch that opens a new window while the launching activity is in
 * desktop windowing ({@link SessionLauncher}) passes the entry of the display the window opens on
 * as launch bounds. There is none, with the reason in the log, when: no entry has that display's
 * size and density (another display, a rotated one, a changed display size); or the window is
 * larger than the display or smaller than the minimum window size of the manifest
 * ({@code captantan_window_min_*}). A window that fits but lies partly off the display is moved
 * onto it. The format version lets a later format ignore this one.
 *
 * <p><b>The display</b> (package 6.2): every launch here names its display in its options, so a
 * new window opens on the display it was asked for (the list's, the one picked with "Open on",
 * the one of the window a tab is ejected from) and not where the system would put it.
 *
 * <p><b>Log</b> (tag {@code captantan.session}, INFO): {@code window bounds stored: ...},
 * {@code window bounds not stored: ...}, {@code window bounds used: ...},
 * {@code window bounds ignored: ...}, {@code window bounds: none stored ...}.
 */
public final class WindowBounds
{
	private static final String TAG = SessionRegistry.TAG;
	private static final String VERSION_1 = "1";
	private static final String VERSION = "2";
	/** Package 6.2: the most displays a value remembers bounds for. */
	static final int MAX_DISPLAYS = 4;
	/**
	 * ActivityOptions' bundle key for the launch display (its private KEY_LAUNCH_DISPLAY_ID, the
	 * same since API 26). A dot after "android", unlike most of its keys: package 6.2 found that
	 * "android:activity.launchDisplayId", read here until then, is never set, so the display
	 * picked in upstream's question was dropped whenever stored bounds were used.
	 */
	static final String KEY_LAUNCH_DISPLAY_ID = "android.activity.launchDisplayId";
	/**
	 * Package 6.1b: the session window's bounds (the window with the tabs), app-wide state in the
	 * app's default preferences, in the format of {@link ConnectionPrefs#STATE_WINDOW_BOUNDS}.
	 * Since package 6.2 each display has a session window of its own; they share this value, an
	 * entry per display. Permanent once released.
	 */
	static final String PREF_TAB_WINDOW = "captantan_tab_window_bounds";

	private WindowBounds()
	{
	}

	/** One display's entry: the bounds, and the size and density of the display. */
	private static final class Entry
	{
		final Rect bounds;
		final int width, height, dpi;

		Entry(Rect bounds, int width, int height, int dpi)
		{
			this.bounds = bounds;
			this.width = width;
			this.height = height;
			this.dpi = dpi;
		}

		boolean sameDisplay(Entry o)
		{
			return width == o.width && height == o.height && dpi == o.dpi;
		}

		String display()
		{
			return width + "x" + height + " at " + dpi + " dpi";
		}

		String text()
		{
			return bounds.left + "," + bounds.top + "," + bounds.right + "," + bounds.bottom + ";" +
			    width + "x" + height + ";" + dpi;
		}
	}

	/** The entries of a stored value, the one written last first; null if it is not readable. */
	private static List<Entry> parse(String stored)
	{
		if (stored == null)
			return new ArrayList<>();
		final String[] part = stored.split(";");
		final List<Entry> entries = new ArrayList<>();
		try
		{
			final boolean v1 = VERSION_1.equals(part[0]) && part.length == 4;
			final boolean v2 = VERSION.equals(part[0]) && part.length >= 4 && (part.length - 1) % 3 == 0;
			if (!v1 && !v2)
				throw new NumberFormatException("format");
			for (int i = 1; i + 2 < part.length; i += 3)
			{
				final String[] r = part[i].split(",");
				final String[] size = part[i + 1].split("x");
				entries.add(new Entry(new Rect(Integer.parseInt(r[0]), Integer.parseInt(r[1]),
				                               Integer.parseInt(r[2]), Integer.parseInt(r[3])),
				                      Integer.parseInt(size[0]), Integer.parseInt(size[1]),
				                      Integer.parseInt(part[i + 2])));
			}
		}
		catch (RuntimeException e)
		{
			return null;
		}
		return entries;
	}

	/** {@code old} with {@code now} as its first entry, in place of the same display's. */
	private static String merged(String old, Entry now)
	{
		final List<Entry> entries = parse(old);
		final StringBuilder sb = new StringBuilder(VERSION).append(';').append(now.text());
		int n = 1;
		if (entries != null)
		{
			for (Entry e : entries)
			{
				if (n >= MAX_DISPLAYS)
					break;
				if (e.sameDisplay(now))
					continue;
				sb.append(';').append(e.text());
				n++;
			}
		}
		return sb.toString();
	}

	// ****************************************************************************
	// Storing

	/**
	 * Stores the window's bounds as the last bounds of {@code host}'s bookmark on the window's
	 * display, if the window is a desktop window (see the class comment). UI thread.
	 */
	static void remember(Activity activity, SessionHost host, String windowName, String why)
	{
		if (host == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R)
			return;
		final long id = bookmarkId(host.getBookmark());
		if (id <= 0)
			return; // quick connect or link: nothing to store under
		final Entry now = current(activity, windowName + " " + host, why);
		if (now == null)
			return;
		final String old = ConnectionPrefs.getState(activity, id, ConnectionPrefs.STATE_WINDOW_BOUNDS);
		final String value = merged(old, now);
		if (value.equals(old))
			return;
		ConnectionPrefs.putState(activity, id, ConnectionPrefs.STATE_WINDOW_BOUNDS, value);
		Log.i(TAG, "window bounds stored: " + windowName + " " + host + " (bookmark " + id + ") " +
		               value + " (" + why + "; " + Displays.of(activity) + ", " + now.display() +
		               ")");
	}

	/**
	 * Package 6.1b: stores the bounds of a session window, one that a plain launch reaches and
	 * that holds the tabs, as the app's ({@link #PREF_TAB_WINDOW}), not a bookmark's: whichever
	 * of its tabs it shows, it is the same window, and it opens again where it was. Same format
	 * and rules as {@link #remember}, an entry per display. UI thread.
	 */
	static void rememberTabWindow(Activity activity, String windowName, String why)
	{
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R)
			return;
		final Entry now = current(activity, windowName + " (the session window)", why);
		if (now == null)
			return;
		final SharedPreferences prefs = prefs(activity);
		final String old = prefs.getString(PREF_TAB_WINDOW, null);
		final String value = merged(old, now);
		if (value.equals(old))
			return;
		prefs.edit().putString(PREF_TAB_WINDOW, value).apply();
		Log.i(TAG, "window bounds stored: " + windowName + " (the session window, for the app) " +
		               value + " (" + why + "; " + Displays.of(activity) + ", " + now.display() +
		               ")");
	}

	/** The entry for the window's bounds now, or null if they are not to be stored. */
	@RequiresApi(Build.VERSION_CODES.R)
	private static Entry current(Activity activity, String what, String why)
	{
		if (!SessionLauncher.isDesktopWindowing(activity))
			return null; // only desktop windows have bounds worth opening at
		final WindowManager wm = activity.getWindowManager();
		final Rect bounds = wm.getCurrentWindowMetrics().getBounds();
		final Rect display = wm.getMaximumWindowMetrics().getBounds();
		if (bounds.isEmpty())
			return null;
		if (bounds.contains(display))
		{
			Log.i(TAG, "window bounds not stored: " + what + " covers the whole " +
			               "display " + display.width() + "x" + display.height() +
			               " (maximised or full screen; the bounds before are kept) (" + why + ")");
			return null;
		}
		return new Entry(new Rect(bounds), display.width(), display.height(),
		                 activity.getResources().getConfiguration().densityDpi);
	}

	private static SharedPreferences prefs(Context context)
	{
		return PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
	}

	// ****************************************************************************
	// Using

	/**
	 * The options for a launch of a new window for {@code intent}'s connection on
	 * {@code display} (Display.INVALID_DISPLAY: where the system puts it): that display, plus
	 * the connection's stored bounds for it if {@code withBounds} (the launch is from a desktop
	 * window or the list in desktop windowing) and they suit it. Null if there is neither.
	 */
	static Bundle forLaunch(Activity from, Intent intent, int display, boolean withBounds)
	{
		final String ref = intent.getStringExtra(SessionActivity.PARAM_CONNECTION_REFERENCE);
		final long id = (ref != null && ConnectionReference.isBookmarkReference(ref))
		                    ? ConnectionReference.getBookmarkId(ref)
		                    : ConnectionPrefs.NO_BOOKMARK;
		return forLaunch(from, id, display, withBounds);
	}

	/** As {@link #forLaunch(Activity, Intent, int, boolean)}, for a live session. */
	static Bundle forLaunch(Activity from, SessionHost host, int display, boolean withBounds)
	{
		return forLaunch(from, bookmarkId(host.getBookmark()), display, withBounds);
	}

	private static Bundle forLaunch(Activity from, long id, int display, boolean withBounds)
	{
		if (!withBounds || Build.VERSION.SDK_INT < Build.VERSION_CODES.R)
			return options(null, display);
		if (id <= 0)
		{
			Log.i(TAG, "window bounds: none stored (no saved bookmark); the system places the " +
			               "window");
			return options(null, display);
		}
		final String stored =
		    ConnectionPrefs.getState(from, id, ConnectionPrefs.STATE_WINDOW_BOUNDS);
		if (stored == null)
		{
			Log.i(TAG, "window bounds: none stored for bookmark " + id + "; the system places " +
			               "the window");
			return options(null, display);
		}
		return options(usable(from, "bookmark " + id, stored, displayOf(from, display)), display);
	}

	/**
	 * Package 8.3: the options for a new window for a live session whose top left corner goes to
	 * {@code at} (display pixels; a tab let go there): the size of the connection's stored bounds
	 * for that display if they suit it, else the size of the window it comes from, kept on the
	 * display. Desktop windowing only.
	 */
	static Bundle forLaunchAt(Activity from, SessionHost host, int display, Point at)
	{
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R)
			return options(null, display);
		final long id = bookmarkId(host.getBookmark());
		final String stored = (id > 0) ? ConnectionPrefs.getState(from, id,
		                                                          ConnectionPrefs.STATE_WINDOW_BOUNDS)
		                               : null;
		final Display d = displayOf(from, display);
		final Rect size = (stored != null) ? usable(from, "bookmark " + id, stored, d) : null;
		final Rect window = from.getWindowManager().getCurrentWindowMetrics().getBounds();
		final int w = (size != null) ? size.width() : window.width();
		final int h = (size != null) ? size.height() : window.height();
		final Context dc = (d != null) ? from.createDisplayContext(d) : from;
		final WindowManager wm = dc.getSystemService(WindowManager.class);
		final Rect area = (wm != null) ? wm.getMaximumWindowMetrics().getBounds() : window;
		final Rect used = new Rect(at.x, at.y, at.x + Math.min(w, area.width()),
		                           at.y + Math.min(h, area.height()));
		used.offset(Math.max(0, area.left - used.left), Math.max(0, area.top - used.top));
		used.offset(Math.min(0, area.right - used.right), Math.min(0, area.bottom - used.bottom));
		Log.i(TAG, "window bounds at the drop point " + at.x + "," + at.y + ": " + describe(used) +
		               " (the size of " + (size != null ? "bookmark " + id + "'s stored bounds"
		                                                : "the window it comes from") +
		               (used.left != at.x || used.top != at.y ? ", moved onto the display" : "") +
		               ")");
		return options(used, display);
	}

	/**
	 * Package 6.1b: the options for a launch that makes a session window on {@code display}:
	 * that display, plus the session window's stored bounds for it ({@link #rememberTabWindow})
	 * if {@code withBounds} and they suit it.
	 */
	static Bundle forTabWindowLaunch(Activity from, int display, boolean withBounds)
	{
		if (!withBounds || Build.VERSION.SDK_INT < Build.VERSION_CODES.R)
			return options(null, display);
		final String stored = prefs(from).getString(PREF_TAB_WINDOW, null);
		if (stored == null)
		{
			Log.i(TAG, "window bounds: none stored for the session window; the system places it");
			return options(null, display);
		}
		return options(usable(from, "the session window", stored, displayOf(from, display)),
		               display);
	}

	/** One ActivityOptions with the launch bounds and display, or null if there is neither. */
	private static Bundle options(Rect bounds, int display)
	{
		if (bounds == null && display == Display.INVALID_DISPLAY)
			return null;
		final ActivityOptions o = ActivityOptions.makeBasic();
		if (bounds != null)
			o.setLaunchBounds(bounds);
		if (display != Display.INVALID_DISPLAY)
			o.setLaunchDisplayId(display);
		return o.toBundle();
	}

	/** The stored bounds for this display, moved onto it if need be; null if there are none. */
	@RequiresApi(Build.VERSION_CODES.R) private static Rect usable(Activity from, String whose, String stored, Display display)
	{
		final List<Entry> entries = parse(stored);
		if (entries == null || entries.isEmpty())
		{
			Log.i(TAG, "window bounds ignored for " + whose + ": not readable (\"" + stored +
			               "\")");
			return null;
		}
		if (display == null)
		{
			Log.i(TAG, "window bounds ignored for " + whose + ": the display is not known");
			return null;
		}
		// The display's own context: its size, density and the minimum window size in its pixels.
		final Context dc = from.createDisplayContext(display);
		final WindowManager wm = dc.getSystemService(WindowManager.class);
		if (wm == null)
			return null;
		final Rect area = wm.getMaximumWindowMetrics().getBounds();
		final Entry here = new Entry(new Rect(), area.width(), area.height(),
		                             dc.getResources().getConfiguration().densityDpi);
		Entry match = null;
		final StringBuilder others = new StringBuilder();
		for (Entry e : entries)
		{
			if (match == null && e.sameDisplay(here))
				match = e;
			else
				others.append(others.length() > 0 ? ", " : "").append(e.display());
		}
		if (match == null)
		{
			Log.i(TAG, "window bounds ignored for " + whose + ": none stored for display " +
			               display.getDisplayId() + " (" + here.display() + "); stored for " +
			               others);
			return null;
		}
		final Rect bounds = match.bounds;
		final String was = "stored " + describe(bounds) + " on a " + match.display() + " display";
		final int minW = dc.getResources().getDimensionPixelSize(R.dimen.captantan_window_min_width);
		final int minH = dc.getResources().getDimensionPixelSize(R.dimen.captantan_window_min_height);
		if (bounds.width() > area.width() || bounds.height() > area.height() ||
		    bounds.width() < minW || bounds.height() < minH)
		{
			Log.i(TAG, "window bounds ignored for " + whose + ": " + was + "; the size does " +
			               "not fit between the minimum " + minW + "x" + minH + " and the display");
			return null;
		}
		final Rect used = new Rect(bounds);
		used.offset(Math.max(0, area.left - used.left), Math.max(0, area.top - used.top));
		used.offset(Math.min(0, area.right - used.right), Math.min(0, area.bottom - used.bottom));
		Log.i(TAG, "window bounds used for " + whose + ": " + describe(used) +
		               (used.equals(bounds) ? "" : " (" + was + ", moved onto the display)") +
		               ", display " + display.getDisplayId() + " (" + here.display() + ", " +
		               entries.size() + " display(s) remembered)");
		return used;
	}

	/** The display a launch goes to: {@code display} if it exists, else the launching activity's. */
	@RequiresApi(Build.VERSION_CODES.R) private static Display displayOf(Activity from, int display)
	{
		if (display != Display.INVALID_DISPLAY)
		{
			final DisplayManager dm = from.getSystemService(DisplayManager.class);
			final Display d = (dm != null) ? dm.getDisplay(display) : null;
			if (d != null)
				return d;
		}
		return from.getDisplay();
	}

	private static long bookmarkId(BookmarkBase bookmark)
	{
		return (bookmark != null && bookmark.getId() > 0) ? bookmark.getId()
		                                                   : ConnectionPrefs.NO_BOOKMARK;
	}

	static String describe(Rect r)
	{
		return r.width() + "x" + r.height() + " at " + r.left + "," + r.top;
	}
}
