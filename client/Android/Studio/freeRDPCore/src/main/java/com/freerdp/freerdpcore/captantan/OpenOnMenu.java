/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: "Open on" in a connection's menu in the list, with an external display (roadmap
 * 6.2).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.hardware.display.DisplayManager;
import android.util.Log;
import android.view.Display;
import android.view.Menu;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;

import com.freerdp.freerdpcore.R;

/**
 * Package 6.2 (the owner's choice): in desktop windowing a tap on a connection opens it for the
 * list's display, without upstream's display question. While an external display is attached
 * (one that upstream's question would offer: a presentation display), the connection's menu has
 * "Open on", right after "Connect", with the main screen and each such display; the list's own
 * is marked. A choice opens the connection as a tap would, for that display
 * ({@link SessionLauncher#launchOn}).
 *
 * <p>Log (tag {@code captantan.session}, INFO): {@code open on display N: ...} from the launcher.
 * The menu itself logs nothing; display names are shown, never logged.
 */
public final class OpenOnMenu
{
	private static final String TAG = SessionRegistry.TAG;

	private OpenOnMenu()
	{
	}

	/** Hook in upstream's BookmarkListAdapter, after the connection's menu is inflated. */
	public static void addTo(Menu menu, View anchor, String connectionReference)
	{
		final Activity activity = activityOf(anchor.getContext());
		if (activity == null || connectionReference == null || connectionReference.isEmpty())
			return;
		final DisplayManager dm = activity.getSystemService(DisplayManager.class);
		if (dm == null)
			return;
		final Display[] external = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION);
		if (external.length == 0)
			return;
		final int here = Displays.idOf(activity);

		// After "Connect": the items after it go again after the submenu (a menu keeps the order
		// items were added in; the adapter's listener finds them by id).
		final int connect = R.id.bookmark_connect;
		final java.util.List<MenuItem> after = new java.util.ArrayList<>();
		boolean seen = false;
		for (int i = 0; i < menu.size(); i++)
		{
			final MenuItem item = menu.getItem(i);
			if (seen)
				after.add(item);
			if (item.getItemId() == connect)
				seen = true;
		}
		if (!seen)
			after.clear();
		final java.util.List<CharSequence> titles = new java.util.ArrayList<>();
		for (MenuItem item : after)
		{
			titles.add(item.getTitle());
			menu.removeItem(item.getItemId());
		}

		final SubMenu sub = menu.addSubMenu(R.string.captantan_open_on);
		add(sub, activity, connectionReference, Display.DEFAULT_DISPLAY,
		    activity.getString(R.string.display_main_screen), here);
		for (Display d : external)
		{
			if (d.getDisplayId() != Display.DEFAULT_DISPLAY)
				add(sub, activity, connectionReference, d.getDisplayId(), d.getName(), here);
		}

		for (int i = 0; i < after.size(); i++)
			menu.add(Menu.NONE, after.get(i).getItemId(), Menu.NONE, titles.get(i));
	}

	private static void add(SubMenu sub, Activity activity, String connectionReference, int id,
	                        String name, int here)
	{
		final String label = (id == here)
		                         ? activity.getString(R.string.captantan_open_on_this_screen, name)
		                         : name;
		sub.add(label).setOnMenuItemClickListener(item -> {
			if (activity.isFinishing() || activity.isDestroyed())
				return true;
			SessionLauncher.launchOn(activity, connectionReference, id);
			return true;
		});
	}

	private static Activity activityOf(Context context)
	{
		while (context instanceof ContextWrapper)
		{
			if (context instanceof Activity)
				return (Activity)context;
			context = ((ContextWrapper)context).getBaseContext();
		}
		Log.i(TAG, "open on: the connection's menu has no activity");
		return null;
	}
}
