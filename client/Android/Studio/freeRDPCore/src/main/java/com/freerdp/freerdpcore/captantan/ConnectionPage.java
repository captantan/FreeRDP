/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: the connection list as the session window's "new tab" page (roadmap 8.1).
 */

package com.freerdp.freerdpcore.captantan;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.core.content.FileProvider;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.domain.BookmarkBase;
import com.freerdp.freerdpcore.domain.ConnectionReference;
import com.freerdp.freerdpcore.presentation.AboutActivity;
import com.freerdp.freerdpcore.presentation.ApplicationSettingsActivity;
import com.freerdp.freerdpcore.presentation.HelpActivity;
import com.freerdp.freerdpcore.presentation.HomeViewModel;
import com.freerdp.freerdpcore.presentation.SessionActivity;
import com.freerdp.freerdpcore.utils.BookmarkListAdapter;
import com.freerdp.freerdpcore.utils.RDPFileHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * What a session window shows when it shows no session (package 8.1, the owner's "new tab"
 * page): the connection list. One per {@link SessionWindow}, built when it is first shown; UI
 * thread.
 *
 * <p>It is upstream's list, as HomeActivity built it: upstream's layout ({@code home.xml}), view
 * model ({@link HomeViewModel}, the session activity's own) and adapter ({@link
 * BookmarkListAdapter}), in the Material frame of package 7.2b ({@link ConnectionList}), laid over
 * the session's views in the activity's content (below the tab strip). This class does what
 * HomeActivity's code did for them: a tap opens the connection in this window ({@link
 * SessionWindow#openFromPage}), delete deletes through the view model (the menu asks first, 7.2b),
 * share writes an .rdp file and offers it, and the top bar's Settings, Help and About open those
 * screens (in this window's task, over the page: Back returns to it).
 *
 * <p>While it is shown the window shows no session: nothing is bound, so the session view, the
 * key capture, the session bar, the touch pointer and the statistics have nothing (they are told
 * by {@link SessionWindow#showPage}); the page's root takes every touch, and the session view gives
 * up keyboard focus to it.
 */
final class ConnectionPage implements ConnectionList.Host, SessionRegistry.Listener
{
	private static final String TAG = SessionRegistry.TAG;
	/** Upstream asked for the notification permission whenever its list opened; once a process. */
	private static boolean notificationsAsked;
	private static final int REQUEST_NOTIFICATIONS = 8101;

	private final SessionWindow window;
	private final SessionActivity activity;
	private final FrameLayout content;
	private ViewGroup root;
	private BookmarkListAdapter adapter;
	private HomeViewModel model;
	private ConnectionList list;
	private Observer<List<BookmarkBase>> upstreamObserver;
	private boolean shown;
	private boolean listening;
	private boolean started;
	private int extraTop;

	ConnectionPage(SessionWindow window)
	{
		this.window = window;
		this.activity = window.getActivity();
		this.content = activity.findViewById(android.R.id.content);
	}

	boolean isShown()
	{
		return shown;
	}

	// ****************************************************************************
	// Building

	private boolean build()
	{
		if (root != null)
			return true;
		if (content == null)
			return false;
		model = new ViewModelProvider(activity).get(HomeViewModel.class);
		root = (ViewGroup)LayoutInflater.from(activity).inflate(R.layout.home, content, false);
		final RecyclerView rows = root.findViewById(R.id.recyclerViewBookmarks);
		adapter = new BookmarkListAdapter();
		adapter.setCallbacks(new BookmarkListAdapter.Callbacks() {
			@Override public void onItemClick(String refStr)
			{
				open(refStr, "a tap");
			}

			@Override public void onDelete(long id)
			{
				model.deleteBookmark(id);
			}

			@Override public void onExport(BookmarkBase bookmark)
			{
				share(bookmark);
			}
		});
		rows.setLayoutManager(new LinearLayoutManager(activity));
		rows.setAdapter(adapter);
		// Before the frame's own observer, which reads the adapter (as in HomeActivity).
		upstreamObserver = bookmarks -> adapter.setItems(bookmarks);
		model.getBookmarks().observe(activity, upstreamObserver);
		root.setVisibility(View.GONE);
		// It takes every touch: nothing under it (the session view) gets one.
		root.setClickable(true);
		// Above the session's views, below the tab strip (added to the content before it).
		final View session = activity.findViewById(R.id.session_root_view);
		final int at = (session != null) ? content.indexOfChild(session) + 1 : 0;
		content.addView(root, Math.max(0, Math.min(at, content.getChildCount())),
		                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
		                                             ViewGroup.LayoutParams.MATCH_PARENT));
		list = ConnectionList.install(activity, root, this);
		if (list == null)
		{
			Log.w(TAG, "page: " + window.getName() + ": upstream's list changed, page not built");
			discard();
			return false;
		}
		list.setExtraTop(extraTop);
		return true;
	}

	private void discard()
	{
		stopListening();
		if (list != null)
			list.destroy();
		list = null;
		if (model != null && upstreamObserver != null)
			model.getBookmarks().removeObserver(upstreamObserver);
		upstreamObserver = null;
		if (root != null && content != null)
			content.removeView(root);
		root = null;
		adapter = null;
	}

	// ****************************************************************************
	// From SessionWindow

	/**
	 * Shows the page ({@code search}: with the search open, for a new connection). The window has
	 * let go of its session already.
	 */
	void show(String why, boolean search)
	{
		if (!build())
			return;
		final boolean was = shown;
		shown = true;
		if (!was)
		{
			root.setVisibility(View.VISIBLE);
			root.requestFocus();
			if (started)
				startListening();
			model.loadBookmarks(model.getCurrentQuery());
			askNotifications();
			Log.i(TAG, "page: " + window.getName() + " shows the connection list (" + why + "; " +
			               SessionRegistry.getSessions().size() + " session(s) live, " +
			               SessionTabs.tabsOf(window).size() + " tab(s) here, " +
			               Displays.of(activity) + ")");
		}
		if (search)
			list.openSearch(null);
	}

	/** A session takes the window: the page goes. */
	void hide(String why)
	{
		if (!shown)
			return;
		shown = false;
		stopListening();
		if (list != null && list.isSearchOpen())
			list.closeSearch();
		final InputMethodManager ime = activity.getSystemService(InputMethodManager.class);
		if (ime != null && root != null)
			ime.hideSoftInputFromWindow(root.getWindowToken(), 0);
		if (root != null)
			root.setVisibility(View.GONE);
		Log.i(TAG, "page: " + window.getName() + " hides the connection list (" + why + ")");
	}

	/** Back while the page is shown: an open search closes first. True if Back was used. */
	boolean onBack()
	{
		return shown && list != null && list.closeSearch();
	}

	void onStart()
	{
		started = true;
		if (!shown)
			return;
		startListening();
		// What HomeActivity did in onResume: back from the editor, the list is read again.
		model.loadBookmarks(model.getCurrentQuery());
	}

	void onStop()
	{
		started = false;
		stopListening();
	}

	/**
	 * The theme or the density changed without a recreation: the page's views took their colours
	 * and sizes when they were built, so it is built again (the search text is the view model's).
	 */
	void rebuild(String why)
	{
		if (root == null)
			return;
		final boolean was = shown;
		shown = false;
		discard();
		if (was)
			show(why + ", built again", false);
	}

	/** Room above the page for the tab strip's own row (a desktop window without caption bar). */
	void setExtraTop(int px)
	{
		extraTop = px;
		if (list != null)
			list.setExtraTop(px);
	}

	void onDestroy()
	{
		stopListening();
	}

	// ****************************************************************************
	// Live sessions: the "Running" card and the rows' marks

	private void startListening()
	{
		if (listening)
			return;
		listening = true;
		SessionRegistry.addListener(this);
		onSessionsChanged();
	}

	private void stopListening()
	{
		if (!listening)
			return;
		listening = false;
		SessionRegistry.removeListener(this);
	}

	@Override public void onSessionsChanged()
	{
		if (list != null && shown)
			list.onSessionsChanged();
	}

	// ****************************************************************************
	// ConnectionList.Host

	@Override public boolean onMenuItem(MenuItem item)
	{
		final int id = item.getItemId();
		final Class<?> screen = (id == R.id.appSettings) ? ApplicationSettingsActivity.class
		                        : (id == R.id.help)      ? HelpActivity.class
		                        : (id == R.id.about)     ? AboutActivity.class
		                                                 : null;
		if (screen == null)
			return false;
		activity.startActivity(new Intent(activity, screen));
		return true;
	}

	@Override public void openSwitcher()
	{
		SessionSwitcher.open(window);
	}

	@Override public void quickConnect(String connectionReference, Runnable tapRow)
	{
		open(connectionReference, "Enter in the search");
	}

	@Override public boolean ownBack()
	{
		return false;
	}

	// ****************************************************************************
	// What HomeActivity's callbacks did

	/** A connection chosen on the page: it opens in this window (the setting may say otherwise). */
	private void open(String refStr, String how)
	{
		if (!ConnectionReference.isBookmarkReference(refStr) &&
		    !ConnectionReference.isHostnameReference(refStr))
			return;
		Log.i(TAG, "page: " + window.getName() + " opens " + refStr + " (" + how + ")");
		window.openFromPage(refStr);
		// As upstream after a tap: the search is cleared (and the search view closes, 7.2b).
		model.loadBookmarks("");
	}

	/** Share: the connection as an .rdp file, offered to other apps. */
	private void share(BookmarkBase bookmark)
	{
		final StringBuilder name = new StringBuilder();
		for (char c : bookmark.getLabel().toCharArray())
			name.append(Character.isLetterOrDigit(c) || c == ' ' || c == '.' || c == '-' ? c : '_');
		final File file = new File(activity.getCacheDir(), name + ".rdp");
		try (FileOutputStream out = new FileOutputStream(file))
		{
			out.write(RDPFileHelper.toRdpString(bookmark).getBytes(StandardCharsets.UTF_8));
		}
		catch (IOException e)
		{
			Log.w(TAG, "page: the .rdp file for sharing could not be written", e);
			Toast.makeText(activity, R.string.export_failed, Toast.LENGTH_SHORT).show();
			return;
		}
		final Uri uri =
		    FileProvider.getUriForFile(activity, activity.getPackageName() + ".fileprovider", file);
		final Intent send = new Intent(Intent.ACTION_SEND);
		send.setType("application/x-rdp");
		send.putExtra(Intent.EXTRA_STREAM, uri);
		send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
		activity.startActivity(Intent.createChooser(send, bookmark.getLabel()));
	}

	private void askNotifications()
	{
		if (notificationsAsked || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
			return;
		notificationsAsked = true;
		if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
		    PackageManager.PERMISSION_GRANTED)
			activity.requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS },
			                            REQUEST_NOTIFICATIONS);
	}
}
