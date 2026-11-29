/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: a connection's menu in the list (upstream's PopupMenu in BookmarkListAdapter),
 * in Material 3 form, with "Open on" (6.2) and a question before Delete (roadmap 7.2b).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.domain.BookmarkBase;
import com.freerdp.freerdpcore.domain.ConnectionReference;
import com.freerdp.freerdpcore.presentation.HomeViewModel;

import java.util.List;

/**
 * The hooks in upstream's {@code BookmarkListAdapter.showBookmarkMenu}: {@link #prepare} after the
 * menu is inflated, {@link #show} instead of showing it. Upstream's items, ids and click handling
 * are unchanged:
 *
 * <ul>
 * <li>each item gets its icon, and the menu is drawn as a Material 3 menu ({@link MaterialMenu})
 * at the end of the row's options button;
 * <li>"Open on", with an external display ({@link OpenOnMenu#addTo});
 * <li>Delete is last (Material's place for a destructive item) and asks first, naming the
 * connection; only "Delete" deletes, through upstream's
 * {@link HomeViewModel#deleteBookmark} (what upstream's own handler calls), so the fork's
 * per-connection settings go with it as before. Upstream deleted on the menu tap.
 * </ul>
 */
public final class ConnectionMenu
{
	private ConnectionMenu()
	{
	}

	/** Hook: upstream's popup, its anchor (the row's options button) and the row's reference. */
	public static void prepare(PopupMenu popup, View anchor, String connectionReference)
	{
		popup.setForceShowIcon(true);
		popup.setGravity(Gravity.END);
		final Menu menu = popup.getMenu();
		icon(menu, R.id.bookmark_connect, R.drawable.captantan_ic_connect);
		icon(menu, R.id.bookmark_edit, R.drawable.captantan_ic_edit);
		icon(menu, R.id.bookmark_export, R.drawable.captantan_ic_share);
		icon(menu, R.id.bookmark_delete, R.drawable.captantan_ic_delete);

		OpenOnMenu.addTo(menu, anchor, connectionReference);
		// "Open on" re-adds the items after Connect: icons and the question again on the new ones.
		icon(menu, R.id.bookmark_edit, R.drawable.captantan_ic_edit);
		icon(menu, R.id.bookmark_export, R.drawable.captantan_ic_share);
		icon(menu, R.id.bookmark_delete, R.drawable.captantan_ic_delete);
		for (int i = 0; i < menu.size(); i++)
		{
			final MenuItem item = menu.getItem(i);
			if (item.hasSubMenu())
				item.setIcon(R.drawable.captantan_ic_display);
		}

		// Material puts a destructive item last (upstream's order has Share after it).
		final MenuItem old = menu.findItem(R.id.bookmark_delete);
		if (old != null)
		{
			final CharSequence title = old.getTitle();
			menu.removeItem(R.id.bookmark_delete);
			menu.add(Menu.NONE, R.id.bookmark_delete, Menu.NONE, title)
			    .setIcon(R.drawable.captantan_ic_delete);
		}

		final MenuItem delete = menu.findItem(R.id.bookmark_delete);
		final Activity activity = activityOf(anchor.getContext());
		if (delete != null && activity instanceof FragmentActivity &&
		    ConnectionReference.isBookmarkReference(connectionReference))
		{
			final long id = ConnectionReference.getBookmarkId(connectionReference);
			// An item's own listener runs before the popup's (upstream's), which then never sees it.
			delete.setOnMenuItemClickListener(item -> {
				confirmDelete((FragmentActivity)activity, id);
				return true;
			});
		}
	}

	/**
	 * Hook in place of upstream's {@code popup.show()}: the same menu, with upstream's listener
	 * already set, drawn as a Material 3 menu ({@link MaterialMenu}); Delete in the error colour.
	 */
	public static void show(PopupMenu popup, View anchor)
	{
		MaterialMenu.show(anchor, popup.getMenu(), R.id.bookmark_delete);
	}

	private static void icon(Menu menu, int id, int drawable)
	{
		final MenuItem item = menu.findItem(id);
		if (item != null)
			item.setIcon(drawable);
	}

	private static void confirmDelete(FragmentActivity activity, long id)
	{
		if (activity.isFinishing() || activity.isDestroyed())
			return;
		final HomeViewModel model = new ViewModelProvider(activity).get(HomeViewModel.class);
		String label = null;
		final List<BookmarkBase> shown = model.getBookmarks().getValue();
		if (shown != null)
		{
			for (BookmarkBase b : shown)
			{
				if (b.getType() == BookmarkBase.TYPE_MANUAL && b.getId() == id)
					label = b.getLabel();
			}
		}
		final String title =
		    (label == null || label.isEmpty())
		        ? activity.getString(R.string.captantan_list_delete_title_unnamed)
		        : activity.getString(R.string.captantan_list_delete_title, label);
		new MaterialAlertDialogBuilder(activity)
		    .setIcon(R.drawable.captantan_ic_delete)
		    .setTitle(title)
		    .setMessage(R.string.captantan_list_delete_message)
		    .setNegativeButton(android.R.string.cancel, null)
		    .setPositiveButton(R.string.captantan_list_delete, (d, w) -> {
			    android.util.Log.i(SessionRegistry.TAG, "list: bookmark " + id + " deleted");
			    model.deleteBookmark(id);
		    })
		    .show();
	}

	private static Activity activityOf(Context context)
	{
		while (context instanceof ContextWrapper)
		{
			if (context instanceof Activity)
				return (Activity)context;
			context = ((ContextWrapper)context).getBaseContext();
		}
		return null;
	}
}
