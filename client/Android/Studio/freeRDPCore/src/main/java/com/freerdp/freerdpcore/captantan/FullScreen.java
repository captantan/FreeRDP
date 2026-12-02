/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: full screen, app-wide or per desktop window (roadmap 6.1).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Activity;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;

import com.freerdp.freerdpcore.presentation.ApplicationSettingsActivity;

/**
 * Whether a session window hides the system bars (package 6.1). Upstream's
 * {@code SessionActivity} asks here instead of reading its two settings itself (marked edits in
 * {@code hideSystemBars} and {@code onWindowInsetsChanged}); the session bar's full-screen button
 * and Back change it through {@link SessionBar}.
 *
 * <ul>
 * <li><b>Outside desktop windowing</b> (a full window, split screen) full screen is upstream's
 * two app-wide settings, "Hide Status Bar" and "Hide Navigation Bar", as before (package 4.1).
 * <li><b>In a desktop window</b> full screen is the window's own, and the app-wide settings are
 * ignored: a desktop window opens out of full screen, and turning it on hides this window's
 * session bar and system bars only. The window keeps its bounds: on the tablet a desktop window
 * covers the whole display, without caption bar or taskbar, when it is maximised with the
 * caption bar's button, and full screen in a maximised window then also hides the bar. Other
 * windows are not touched. The owner chose a per-window full screen on 2026-11-26 (as a browser
 * has it); before, one window's choice hit every window.
 * <li>Measured on the tablet (2026-11-26), and why the window is not enlarged by the app:
 * hiding the system bars leaves a desktop window at its bounds with its caption bar, and
 * {@code Activity.requestFullscreenMode} takes the window out of desktop windowing into the
 * tablet's full-screen mode, after which asking to leave is refused ("denied by system policy")
 * and the window cannot go back; it was tried and removed.
 * <li>A window in its own full screen stays in it until the button or Back turns it off, even if
 * it leaves desktop windowing meanwhile (so the two rules cannot hand it back and forth).
 * <li>Package 8.1: a window that shows the connection list (no session) shows the system bars.
 * <li>Package 8.3, <b>the camera cut-out</b> (the owner's choice: a setting, default keep clear).
 * Upstream draws the session under the display cut-out ({@code LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS}):
 * with the status bar hidden it lies under the camera (it hid the remote top bar's clock on the
 * tablet), and in landscape beside it. The app-wide setting "Camera cut-out" (Settings, User
 * interface, {@link #PREF_CUTOUT}) keeps the remote desktop clear of it by default: upstream's
 * insets code pads the session for {@link #cutoutToKeepClear} as it pads for rounded corners, so
 * the remote desktop is sized to the rest and the strip under the cut-out stays black.
 * "whole_screen" is the full screen as before.
 * </ul>
 */
public final class FullScreen
{
	private static final String TAG = SessionResizeController.TAG;
	/** Key of the cut-out setting; must equal @string/captantan_pref_key_cutout. Permanent. */
	static final String PREF_CUTOUT = "captantan_cutout";
	/** Its stored values (@array/captantan_cutout_values). Permanent. */
	static final String CUTOUT_KEEP_CLEAR = "keep_clear";
	static final String CUTOUT_WHOLE_SCREEN = "whole_screen";
	/** Held here: SharedPreferences keeps its listeners only weakly. */
	private static SharedPreferences.OnSharedPreferenceChangeListener cutoutListener;
	private static String lastCutoutLog;

	private FullScreen()
	{
	}

	/** The setting: keep the remote desktop clear of the camera cut-out (the default). */
	static boolean keepsClearOfCutout(android.content.Context context)
	{
		final SharedPreferences prefs =
		    PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
		if (cutoutListener == null)
		{
			// A change in Settings applies at once to every session window.
			cutoutListener = (p, key) -> {
				if (!PREF_CUTOUT.equals(key))
					return;
				Log.i(TAG, "cut-out: setting now " + p.getString(PREF_CUTOUT, CUTOUT_KEEP_CLEAR) +
				               "; insets applied again in " + SessionTabs.getWindows().size() +
				               " window(s)");
				for (SessionWindow w : SessionTabs.getWindows())
				{
					final View decor = w.getActivity().getWindow().getDecorView();
					ViewCompat.requestApplyInsets(decor);
				}
			};
			prefs.registerOnSharedPreferenceChangeListener(cutoutListener);
		}
		return !CUTOUT_WHOLE_SCREEN.equals(prefs.getString(PREF_CUTOUT, CUTOUT_KEEP_CLEAR));
	}

	/**
	 * Hook in upstream's onWindowInsetsChanged, next to its rounded corners: how far the session
	 * is padded on each edge for the camera cut-out, in pixels from the window's edges (the root
	 * view's top padding, the status bar's when it shows, is taken off by the caller). None if the
	 * setting is "whole_screen", or for a window that shows no cut-out.
	 */
	public static Insets cutoutToKeepClear(Activity activity, WindowInsetsCompat insets)
	{
		final Insets cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
		final boolean keep = keepsClearOfCutout(activity);
		final String log = (cutout.equals(Insets.NONE))
		                       ? null
		                       : "cut-out " + cutout.left + "/" + cutout.top + "/" + cutout.right +
		                             "/" + cutout.bottom + ": " +
		                             (keep ? "the remote desktop keeps clear of it"
		                                   : "the remote desktop uses the whole screen");
		if (log != null && !log.equals(lastCutoutLog))
			Log.i(TAG, log);
		lastCutoutLog = log;
		return keep ? cutout : Insets.NONE;
	}

	/** Upstream's "hide status bar" for this window. {@code window} may be null (onCreate). */
	public static boolean hideStatusBar(Activity activity, SessionWindow window)
	{
		// Package 8.1: the connection list is a normal screen, with the system bars.
		if (showsPage(activity, window))
			return false;
		if (window != null && window.isOwnFullScreen())
			return true;
		if (SessionLauncher.isDesktopWindowing(activity))
			return false;
		return ApplicationSettingsActivity.getHideStatusBar(activity);
	}

	/** Upstream's "hide navigation bar" for this window. {@code window} may be null (onCreate). */
	public static boolean hideNavigationBar(Activity activity, SessionWindow window)
	{
		// Package 8.1: the connection list is a normal screen, with the system bars.
		if (showsPage(activity, window))
			return false;
		if (window != null && window.isOwnFullScreen())
			return true;
		if (SessionLauncher.isDesktopWindowing(activity))
			return false;
		return ApplicationSettingsActivity.getHideNavigationBar(activity);
	}

	/**
	 * Package 8.1: the window shows the connection list, or (onCreate, no window yet) is opened
	 * for it.
	 */
	private static boolean showsPage(Activity activity, SessionWindow window)
	{
		if (window != null)
			return window.isPageShown();
		return activity.getIntent() != null &&
		    activity.getIntent().getBooleanExtra(SessionWindow.EXTRA_PAGE, false);
	}

	/** Full screen: both bars hidden. */
	static boolean isOn(Activity activity, SessionWindow window)
	{
		return hideStatusBar(activity, window) && hideNavigationBar(activity, window);
	}

	/**
	 * Whether a change of full screen in this window is the window's own (a desktop window, or a
	 * window in its own full screen) rather than the app-wide settings.
	 */
	static boolean isPerWindow(Activity activity, SessionWindow window)
	{
		return (window != null && window.isOwnFullScreen()) ||
		    SessionLauncher.isDesktopWindowing(activity);
	}
}
