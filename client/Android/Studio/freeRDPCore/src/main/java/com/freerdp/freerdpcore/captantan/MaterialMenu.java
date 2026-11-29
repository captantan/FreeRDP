/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: menus in the Material 3 Expressive form (roadmap 7.2b).
 */

package com.freerdp.freerdpcore.captantan;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.view.menu.MenuBuilder;
import androidx.appcompat.widget.ListPopupWindow;
import androidx.core.widget.ImageViewCompat;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;

import com.freerdp.freerdpcore.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows a {@link Menu} (upstream's or the fork's, often a {@code PopupMenu}'s) as a Material 3
 * Expressive menu: a panel with large rounded corners on the surface-container colour, rows of
 * 48 dp with their icons and labels in the body style, a rounded state layer for hover, keyboard
 * selection and press, a chevron on a submenu, and destructive items in the error colour. AppCompat's
 * own popup menu (Material 1.14's style of it) keeps small corners and plain rows, which read as
 * older than the rest of the app.
 *
 * <p>Only the drawing is the fork's: a choice runs the item as the menu would
 * ({@link MenuBuilder#performItemAction}): the item's own click listener, then the menu's callback,
 * which for a {@code PopupMenu} is its {@code OnMenuItemClickListener}. So upstream's handlers and
 * ids work unchanged. A submenu opens as a second menu at the same anchor.
 */
public final class MaterialMenu
{
	/** Material's menu widths: the widest row decides, between these two. */
	private static final int MIN_WIDTH_DP = 112;
	private static final int MAX_WIDTH_DP = 280;

	private MaterialMenu()
	{
	}

	/**
	 * Shows {@code menu} at {@code anchor}, its end edge aligned with the anchor's.
	 *
	 * @param destructive ids of items shown in the error colour (Delete, Disconnect)
	 */
	public static void show(View anchor, Menu menu, int... destructive)
	{
		final Context c = anchor.getContext();
		final List<MenuItem> items = new ArrayList<>();
		for (int i = 0; i < menu.size(); i++)
		{
			final MenuItem item = menu.getItem(i);
			if (item.isVisible())
				items.add(item);
		}
		if (items.isEmpty())
			return;

		final ListPopupWindow popup = new ListPopupWindow(c);
		final Adapter adapter = new Adapter(c, items, destructive);
		popup.setAnchorView(anchor);
		popup.setAdapter(adapter);
		popup.setModal(true);
		popup.setDropDownGravity(Gravity.END);
		final Drawable selector = selector(c);
		// The list keeps the selector's insets as padding on both sides (AbsListView adds the
		// selector's padding to its own): the rows are narrower than the panel by that much.
		final Rect inset = new Rect();
		selector.getPadding(inset);
		popup.setBackgroundDrawable(panel(c));
		popup.setContentWidth(
		    adapter.measureWidth(anchor.getRootView().getWidth(), inset.left + inset.right));
		popup.setListSelector(selector);
		popup.setOnItemClickListener((parent, view, position, id) -> {
			final MenuItem item = items.get(position);
			popup.dismiss();
			if (!item.isEnabled())
				return;
			if (item.hasSubMenu() && item.getSubMenu() != null)
				anchor.post(() -> show(anchor, item.getSubMenu(), destructive));
			else
				perform(menu, item);
		});
		popup.show();
	}

	@SuppressLint("RestrictedApi") private static void perform(Menu menu, MenuItem item)
	{
		if (menu instanceof MenuBuilder)
			((MenuBuilder)menu).performItemAction(item, 0);
		else
			menu.performIdentifierAction(item.getItemId(), 0);
	}

	/** The panel: large corners, the surface-container colour, 4 dp above and below the rows. */
	private static Drawable panel(Context c)
	{
		final MaterialShapeDrawable shape = new MaterialShapeDrawable(
		    ShapeAppearanceModel.builder()
		        .setAllCornerSizes(ConnectionRows.outerCorner(c) * 0.8f)
		        .build());
		shape.setFillColor(ColorStateList.valueOf(MaterialColors.getColor(
		    c, com.google.android.material.R.attr.colorSurfaceContainer, Color.GRAY)));
		final int v = ConnectionRows.dp(c, 4);
		shape.setPadding(0, v, 0, v);
		return shape;
	}

	/** The rows' state layer: a rounded highlight inset from the panel's sides. */
	private static Drawable selector(Context c)
	{
		final MaterialShapeDrawable mask = new MaterialShapeDrawable(
		    ShapeAppearanceModel.builder()
		        .setAllCornerSizes(ConnectionRows.innerCorner(c) * 3)
		        .build());
		mask.setFillColor(ColorStateList.valueOf(Color.WHITE));
		final int inset = ConnectionRows.dp(c, 4);
		final int highlight = MaterialColors.getColor(c, androidx.appcompat.R.attr.colorControlHighlight,
		                                              Color.GRAY);
		return new InsetDrawable(
		    new RippleDrawable(ColorStateList.valueOf(highlight), null, mask), inset, 0, inset, 0);
	}

	private static final class Adapter extends BaseAdapter
	{
		private final Context context;
		private final List<MenuItem> items;
		private final int[] destructive;

		Adapter(Context context, List<MenuItem> items, int[] destructive)
		{
			this.context = context;
			this.items = items;
			this.destructive = destructive;
		}

		@Override public int getCount()
		{
			return items.size();
		}

		@Override public MenuItem getItem(int position)
		{
			return items.get(position);
		}

		@Override public long getItemId(int position)
		{
			return position;
		}

		@Override public boolean isEnabled(int position)
		{
			return items.get(position).isEnabled();
		}

		@Override public View getView(int position, View view, ViewGroup parent)
		{
			if (view == null)
				view = LayoutInflater.from(context).inflate(R.layout.captantan_menu_item, parent,
				                                            false);
			final MenuItem item = items.get(position);
			final boolean danger = isDestructive(item.getItemId());
			final int text = MaterialColors.getColor(
			    view, danger ? androidx.appcompat.R.attr.colorError
			                 : com.google.android.material.R.attr.colorOnSurface);
			final int icon = MaterialColors.getColor(
			    view, danger ? androidx.appcompat.R.attr.colorError
			                 : com.google.android.material.R.attr.colorOnSurfaceVariant);

			final TextView title = view.findViewById(R.id.captantan_menu_title);
			title.setText(item.getTitle());
			title.setTextColor(text);

			final ImageView image = view.findViewById(R.id.captantan_menu_icon);
			final Drawable d = item.getIcon();
			image.setImageDrawable(d);
			image.setVisibility(d != null ? View.VISIBLE : View.GONE);
			ImageViewCompat.setImageTintList(image, ColorStateList.valueOf(icon));

			final ImageView more = view.findViewById(R.id.captantan_menu_more);
			more.setVisibility(item.hasSubMenu() ? View.VISIBLE : View.GONE);
			ImageViewCompat.setImageTintList(more, ColorStateList.valueOf(icon));

			view.setAlpha(item.isEnabled() ? 1f : 0.38f);
			return view;
		}

		private boolean isDestructive(int id)
		{
			if (id == 0 || id == Menu.NONE)
				return false;
			for (int d : destructive)
				if (d == id)
					return true;
			return false;
		}

		/**
		 * The widest row with its whole label (the label is measured as text: in the row it
		 * shares the width by weight, which measures as nothing), from Material's 112 dp to its
		 * 280 dp (only a longer label ends in an ellipsis), and never wider than the window.
		 */
		int measureWidth(int windowWidth, int listPadding)
		{
			final FrameLayout parent = new FrameLayout(context);
			final int unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
			int width = 0;
			View row = null;
			for (int i = 0; i < getCount(); i++)
			{
				row = getView(i, row, parent);
				row.measure(unspecified, unspecified);
				final TextView title = row.findViewById(R.id.captantan_menu_title);
				final CharSequence text = title.getText();
				final int label = (int)Math.ceil(
				    title.getPaint().measureText(text, 0, text.length()) +
				    title.getPaddingLeft() + title.getPaddingRight());
				// 2 dp spare: a label exactly as wide as its text can still be ellipsized
				int w = listPadding + row.getPaddingLeft() + row.getPaddingRight() + label +
				        ConnectionRows.dp(context, 2);
				for (int id : new int[] { R.id.captantan_menu_icon, R.id.captantan_menu_more })
				{
					final View v = row.findViewById(id);
					if (v.getVisibility() == View.GONE)
						continue;
					final ViewGroup.MarginLayoutParams lp =
					    (ViewGroup.MarginLayoutParams)v.getLayoutParams();
					w += lp.width + lp.getMarginStart() + lp.getMarginEnd();
				}
				width = Math.max(width, w);
			}
			final int min = ConnectionRows.dp(context, MIN_WIDTH_DP);
			int max = ConnectionRows.dp(context, MAX_WIDTH_DP);
			if (windowWidth > 0)
				max = Math.min(max, windowWidth);
			return Math.max(min, Math.min(width, max));
		}
	}
}
