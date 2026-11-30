/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: live sessions in the connection list (HomeActivity).
 */

package com.freerdp.freerdpcore.captantan;

import android.content.Intent;
import android.net.Uri;
import android.content.res.ColorStateList;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.MenuProvider;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.domain.ConnectionReference;
import com.freerdp.freerdpcore.presentation.BookmarkActivity;

/**
 * What the connection list shows of live sessions (package 2.2), hooked into upstream's
 * HomeActivity and BookmarkListAdapter with one line each. Since 7.2b the same hook installs the
 * list's Material 3 frame ({@link ConnectionList}).
 *
 * <ul>
 * <li>A row whose connection has a live session is marked: its icon in the primary colour (the
 * error colour while the session waits for an answer; {@link ConnectionRows}) and its second line
 * saying so ("Connected · host"). A tap on it goes to that session: upstream's tap goes through
 * {@link SessionLauncher#launch}, which brings the window that shows it to the front or shows it.
 * <li>While any session is live, a "Running" card at the top of the list says how many and which,
 * and opens the switcher, which also lists sessions that have no row (quick connect, links). It was
 * a floating button until 7.2b, which gave that place to "New connection".
 * <li>{@link SessionLauncher#showConnectionList} with "new connection" opens the search, where a
 * host name is typed for a quick connect.
 * </ul>
 */
public final class HomeSessions implements SessionRegistry.Listener, DefaultLifecycleObserver
{
	private final AppCompatActivity activity;
	private final RecyclerView list;
	/** The Material frame (7.2b), or null if upstream's screen was not as expected. */
	private final ConnectionList frame;
	/** Open the search field when the menu is next made (without the frame). */
	private boolean searchPending;

	/**
	 * Package 8.1: hook at the top of HomeActivity.onCreate, right after upstream's
	 * super.onCreate. The connection list is the session window's page now, so HomeActivity only
	 * forwards what it is started for (the launcher icon, an .rdp file, an rdp: link) to a
	 * session window, and finishes before it shows anything (its theme draws nothing). Always
	 * true: upstream's onCreate returns at once.
	 *
	 * <ul>
	 * <li>HomeActivity has the session window's task affinity (the app's manifest), so the
	 * launcher icon opens in the session window's task: the window comes to the front as it was
	 * left, and Android either does not start HomeActivity at all or starts it on top of the
	 * window, where it finishes at once and nothing is delivered. A task the launcher made anew
	 * (no session window yet) gets its session window here, showing the page.</li>
	 * <li>An .rdp file or rdp: link: the page in a session window, and upstream's editor over it
	 * with the file, as HomeActivity did (the editor imports it).</li>
	 * </ul>
	 */
	public static boolean forward(AppCompatActivity home)
	{
		final Intent in = home.getIntent();
		final Uri file = (in != null && Intent.ACTION_VIEW.equals(in.getAction())) ? in.getData()
		                                                                             : null;
		final String what = (file != null) ? "a file or link (" + file.getScheme() + ")"
		                    : (in != null && in.hasCategory(Intent.CATEGORY_LAUNCHER))
		                        ? "the launcher icon"
		                        : "a launch of the connection list (action " +
		                              (in != null ? in.getAction() : null) + ")";
		SessionWindow here = null;
		for (SessionWindow w : SessionTabs.getWindows())
		{
			if (w.getActivity().getTaskId() == home.getTaskId() && !w.getActivity().isFinishing())
				here = w;
		}
		if (here != null)
		{
			android.util.Log.i(SessionRegistry.TAG,
			                   "entry: " + what + " reached " + here.getName() + "'s task " +
			                       home.getTaskId() + ": it shows what it showed (" +
			                       (here.getHost() != null ? here.getHost().toString()
			                                               : "the connection list") +
			                       ")" + (file != null ? ", the editor opens over it" : ""));
		}
		else if (home.isTaskRoot())
		{
			// A task of its own, made for this launch: its session window, in it, on the page.
			android.util.Log.i(SessionRegistry.TAG,
			                   "entry: " + what + " in a new task " + home.getTaskId() +
			                       ": a session window opens there on the connection list");
			home.startActivity(SessionWindow.pageIntent(home, false));
		}
		else
		{
			// Started on top of another app's task (a file opened without a new task): the
			// page in a session window of the app's own, as the app's own launches.
			android.util.Log.i(SessionRegistry.TAG,
			                   "entry: " + what + " from another app's task " + home.getTaskId() +
			                       ": the connection list in a session window");
			SessionLauncher.showConnectionList(home, false);
		}
		if (file != null)
		{
			// What upstream's onCreate does with it: the editor imports the file.
			final Intent edit = new Intent(home, BookmarkActivity.class);
			edit.putExtra(BookmarkActivity.PARAM_CONNECTION_REFERENCE,
			              ConnectionReference.getFileReference(file.toString()));
			home.startActivity(edit);
		}
		home.finish();
		home.overridePendingTransition(0, 0);
		return true;
	}

	/**
	 * Hook at the end of HomeActivity.onCreate, after the list's adapter is set. Since package
	 * 8.1 not reached ({@link #forward} returns first); kept so that upstream's screen works with
	 * the fork's frame should the forward be taken out.
	 *
	 * @param root the activity's root layout (home.xml, a RelativeLayout)
	 */
	public static void attach(AppCompatActivity activity, ViewGroup root)
	{
		new HomeSessions(activity, root);
	}

	private HomeSessions(AppCompatActivity activity, ViewGroup root)
	{
		this.activity = activity;
		this.list = root.findViewById(R.id.recyclerViewBookmarks);
		this.frame = ConnectionList.install(activity, root, new ConnectionList.Host() {
			@Override public boolean onMenuItem(MenuItem item)
			{
				return activity.onOptionsItemSelected(item);
			}

			@Override public void openSwitcher()
			{
				SessionSwitcher.openFromList(activity);
			}

			@Override public void quickConnect(String connectionReference, Runnable tapRow)
			{
				tapRow.run(); // upstream's tap on its "Connect to" row
			}

			@Override public boolean ownBack()
			{
				return true;
			}
		});

		final boolean newConnection =
		    activity.getIntent() != null &&
		    activity.getIntent().getBooleanExtra(SessionLauncher.EXTRA_NEW_CONNECTION, false);
		if (newConnection)
			openSearch();
		activity.addOnNewIntentListener(this::onNewIntent);
		if (frame == null)
			activity.addMenuProvider(searchOpener, activity);
		activity.getLifecycle().addObserver(this);
		Displays.watchList(activity); // package 6.2: where the list is
	}

	// ****************************************************************************
	// Live sessions, while the list is visible

	@Override public void onStart(@NonNull LifecycleOwner owner)
	{
		SessionRegistry.addListener(this);
		onSessionsChanged();
		android.util.Log.i(SessionRegistry.TAG, "list: shown on " + Displays.where(activity) +
		                                            ", session windows " + Displays.windows());
	}

	@Override public void onStop(@NonNull LifecycleOwner owner)
	{
		SessionRegistry.removeListener(this);
	}

	@Override public void onSessionsChanged()
	{
		if (frame != null)
			frame.onSessionsChanged();
		else if (list != null && list.getAdapter() != null)
			list.getAdapter().notifyDataSetChanged();
	}

	// ****************************************************************************
	// The rows

	/**
	 * Hook at the end of BookmarkListAdapter.onBindViewHolder: marks a row whose connection has a
	 * live session, and takes the mark off a row that is bound again without one. Upstream sets
	 * the row's icon and second line on every bind; this only changes them after it.
	 *
	 * @param refStr the row's connection reference, as upstream's tap passes it on ("" for none)
	 */
	public static void mark(View row, String refStr)
	{
		final TextView second = row.findViewById(R.id.bookmark_text2);
		if (second == null)
			return;
		if (second.getTag(R.id.captantan_tag_default_text_colors) == null)
			second.setTag(R.id.captantan_tag_default_text_colors, second.getTextColors());

		final SessionHost live =
		    (refStr != null && !refStr.isEmpty()) ? SessionRegistry.find(refStr) : null;
		if (live == null)
		{
			second.setTextColor(
			    (ColorStateList)second.getTag(R.id.captantan_tag_default_text_colors));
			return;
		}

		final int colour = MaterialColors.getColor(
		    row, live.needsAttention() ? androidx.appcompat.R.attr.colorError
		                               : androidx.appcompat.R.attr.colorPrimary);
		final String state = live.needsAttention()
		                         ? row.getContext().getString(R.string.captantan_state_attention)
		                         : row.getContext().getString(SessionSwitcher.stateOf(live));
		final String host = SessionSwitcher.hostNameOf(live);
		second.setText(host.isEmpty()
		                   ? state
		                   : row.getContext().getString(R.string.captantan_mark_with_host, state,
		                                                host));
		second.setTextColor(colour);
		second.setVisibility(View.VISIBLE);
	}

	// ****************************************************************************
	// "New connection": the search field

	private void onNewIntent(Intent intent)
	{
		if (intent.getBooleanExtra(SessionLauncher.EXTRA_NEW_CONNECTION, false))
			openSearch();
	}

	private void openSearch()
	{
		if (activity.getIntent() != null)
			activity.getIntent().removeExtra(SessionLauncher.EXTRA_NEW_CONNECTION);
		if (frame != null)
		{
			list.post(() -> frame.openSearch(null));
			return;
		}
		searchPending = true;
		activity.invalidateOptionsMenu();
	}

	/** Runs after HomeActivity's own onCreateOptionsMenu, so its search field is set up. */
	private final MenuProvider searchOpener = new MenuProvider() {
		@Override public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater)
		{
			if (!searchPending)
				return;
			searchPending = false;
			final MenuItem search = menu.findItem(R.id.action_search);
			if (search != null)
				search.expandActionView();
		}

		@Override public boolean onMenuItemSelected(@NonNull MenuItem item)
		{
			return false;
		}
	};
}
