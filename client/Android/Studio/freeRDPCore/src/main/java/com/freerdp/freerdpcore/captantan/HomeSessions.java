/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: HomeActivity's forward to the session window, and live sessions in the list's rows.
 */

package com.freerdp.freerdpcore.captantan;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.color.MaterialColors;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.domain.ConnectionReference;
import com.freerdp.freerdpcore.presentation.BookmarkActivity;

/**
 * The connection list's hooks in upstream's HomeActivity and BookmarkListAdapter, one line each.
 *
 * <ul>
 * <li>{@link #forward}: since package 8.1 the list is the session window's page
 * ({@link ConnectionPage}), and HomeActivity only forwards what it is started for.
 * <li>{@link #mark} (package 2.2): a row whose connection has a live session is marked: its icon
 * in the primary colour (the error colour while the session waits for an answer;
 * {@link ConnectionRows}) and its second line saying so ("Connected · host"). A tap on it goes to
 * that session ({@link SessionLauncher#launchFromPage}).
 * </ul>
 * Package 8.3 removed the hook at the end of HomeActivity.onCreate (the list's frame, the
 * "Running" card and the search for a new connection on upstream's screen), unreached since 8.1;
 * the page does all of that.
 */
public final class HomeSessions
{
	private HomeSessions()
	{
	}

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
}
