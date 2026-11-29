/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: the connection list's rows in Material 3 form (roadmap 7.2b).
 */

package com.freerdp.freerdpcore.captantan;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.core.widget.ImageViewCompat;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.domain.BookmarkBase;
import com.freerdp.freerdpcore.utils.BookmarkListAdapter;

import java.util.List;

/**
 * Wraps upstream's {@link BookmarkListAdapter} without changing it: upstream makes and binds each
 * row (its layout, its tap, its menu, its long press), and this then gives the row Material 3
 * form. Nothing upstream reads or stores is touched.
 *
 * <ul>
 * <li>A two-line list item: a leading icon in a tonal circle, the name in the title style, the host
 * in the body style, the options button as a 48 dp icon button that keyboard focus reaches.
 * <li>In the list ({@code grouped}), the rows are one rounded group (Material 3 Expressive
 * segmented list: large corners at the group's ends, small ones between, 2 dp apart) on the
 * screen's page tone ({@link #pageColor}); in search results, plain rows on the search view.
 * <li>Every row has the pressed, hovered and focused state layers of its shape, and a focus ring
 * under keyboard focus. A right click or the context-menu key opens the row's menu, as a long
 * press does.
 * <li>The leading icon says what the row is: a connection (secondary), a live session (primary,
 * the error colour while it waits for an answer), the quick connect row (primary container).
 * </ul>
 *
 * Several wrappers may share one upstream adapter (the list and the search results): each
 * forwards upstream's change notices.
 */
final class ConnectionRows extends RecyclerView.Adapter<RecyclerView.ViewHolder>
{
	private final BookmarkListAdapter inner;
	private final RecyclerView.Adapter<RecyclerView.ViewHolder> delegate;
	private final boolean grouped;

	@SuppressWarnings("unchecked") ConnectionRows(BookmarkListAdapter inner, boolean grouped)
	{
		this.inner = inner;
		// Upstream's ViewHolder type is private to its package; RecyclerView only needs the base.
		this.delegate = (RecyclerView.Adapter<RecyclerView.ViewHolder>)(RecyclerView.Adapter<?>)inner;
		this.grouped = grouped;
		inner.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
			@Override public void onChanged()
			{
				notifyDataSetChanged();
			}

			@Override public void onItemRangeChanged(int start, int count)
			{
				notifyDataSetChanged(); // the ends of the group may change shape
			}

			@Override public void onItemRangeChanged(int start, int count, Object payload)
			{
				notifyDataSetChanged();
			}

			@Override public void onItemRangeInserted(int start, int count)
			{
				notifyDataSetChanged();
			}

			@Override public void onItemRangeRemoved(int start, int count)
			{
				notifyDataSetChanged();
			}

			@Override public void onItemRangeMoved(int from, int to, int count)
			{
				notifyDataSetChanged();
			}
		});
	}

	/**
	 * Upstream's rows. Before upstream's first load this is its view model's initial
	 * {@code Collections.emptyList()} (ConnectionList tells the two apart).
	 */
	List<BookmarkBase> items()
	{
		return inner.getItems();
	}

	@Override public int getItemCount()
	{
		return delegate.getItemCount();
	}

	@Override public int getItemViewType(int position)
	{
		return delegate.getItemViewType(position);
	}

	@NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent,
	                                                                      int viewType)
	{
		final RecyclerView.ViewHolder holder = delegate.onCreateViewHolder(parent, viewType);
		restyle(holder.itemView);
		return holder;
	}

	@Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position)
	{
		delegate.onBindViewHolder(holder, position);
		final List<BookmarkBase> list = inner.getItems();
		final BookmarkBase bookmark =
		    (list != null && position < list.size()) ? list.get(position) : null;
		finish(holder.itemView, bookmark, position, getItemCount());
	}

	// ****************************************************************************
	// The row's form

	/** Once per row view: sizes, type and the options button (upstream's bookmark_list_item). */
	private void restyle(View row)
	{
		final Context c = row.getContext();
		row.setMinimumHeight(dp(c, 72));
		row.setPaddingRelative(dp(c, 16), dp(c, 8), dp(c, 4), dp(c, 8));
		row.setFocusable(true);

		final ImageView icon = row.findViewById(R.id.bookmark_icon1);
		if (icon != null)
		{
			final ViewGroup.LayoutParams lp = icon.getLayoutParams();
			lp.width = lp.height = dp(c, 40);
			if (lp instanceof ViewGroup.MarginLayoutParams)
			{
				((ViewGroup.MarginLayoutParams)lp).leftMargin = 0;
				((ViewGroup.MarginLayoutParams)lp).setMarginStart(0);
			}
			icon.setLayoutParams(lp);
			icon.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
			icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
		}

		final TextView title = row.findViewById(R.id.bookmark_text1);
		final TextView second = row.findViewById(R.id.bookmark_text2);
		if (title != null)
		{
			TextViewCompat.setTextAppearance(
			    title, resolve(c, com.google.android.material.R.attr.textAppearanceTitleMedium));
			title.setTextColor(MaterialColors.getColor(
			    title, com.google.android.material.R.attr.colorOnSurface));
			title.setSingleLine(true);
			title.setEllipsize(TextUtils.TruncateAt.END);
			if (title.getParent() instanceof View)
			{
				final View texts = (View)title.getParent();
				texts.setPaddingRelative(dp(c, 16), 0, dp(c, 8), 0);
			}
		}
		if (second != null)
		{
			TextViewCompat.setTextAppearance(
			    second, resolve(c, com.google.android.material.R.attr.textAppearanceBodyMedium));
			second.setTextColor(MaterialColors.getColor(
			    second, com.google.android.material.R.attr.colorOnSurfaceVariant));
			second.setSingleLine(true);
			second.setEllipsize(TextUtils.TruncateAt.END);
			second.setPadding(0, dp(c, 2), 0, 0);
		}

		final ImageView more = row.findViewById(R.id.bookmark_icon2);
		if (more != null)
		{
			// Upstream makes it unfocusable: the keyboard could not reach the menu.
			more.setFocusable(true);
			ImageViewCompat.setImageTintList(
			    more, ColorStateList.valueOf(MaterialColors.getColor(
			              more, com.google.android.material.R.attr.colorOnSurfaceVariant)));
			if (more.getLayoutParams() instanceof RelativeLayout.LayoutParams)
			{
				final RelativeLayout.LayoutParams lp =
				    (RelativeLayout.LayoutParams)more.getLayoutParams();
				lp.width = lp.height = dp(c, 48);
				more.setLayoutParams(lp);
			}
			final ShapeAppearanceModel round =
			    ShapeAppearanceModel.builder().setAllCorners(CornerFamily.ROUNDED, dp(c, 24)).build();
			more.setBackground(ripple(c, null, round));
			more.setForeground(focusRing(more, round));
		}

		// A right click, or the context-menu key, opens the row's menu as a long press does.
		row.setOnContextClickListener(View::performLongClick);
		row.setOnKeyListener((v, keyCode, event) -> {
			if (keyCode != android.view.KeyEvent.KEYCODE_MENU)
				return false;
			if (event.getAction() == android.view.KeyEvent.ACTION_UP)
				v.performLongClick();
			return true;
		});
	}

	/** After every bind: what the row is, its place in the group, and the words for a reader. */
	private void finish(View row, BookmarkBase bookmark, int position, int count)
	{
		final Context c = row.getContext();
		final Object tag = row.getTag();
		final String ref = (tag != null) ? tag.toString() : "";
		final SessionHost live = ref.isEmpty() ? null : SessionRegistry.find(ref);

		final ImageView icon = row.findViewById(R.id.bookmark_icon1);
		if (icon != null)
		{
			final int container, on;
			if (live != null && live.needsAttention())
			{
				container = androidx.appcompat.R.attr.colorError;
				on = com.google.android.material.R.attr.colorOnError;
			}
			else if (live != null)
			{
				container = androidx.appcompat.R.attr.colorPrimary;
				on = com.google.android.material.R.attr.colorOnPrimary;
			}
			else if (bookmark != null && bookmark.getType() == BookmarkBase.TYPE_QUICKCONNECT &&
			         bookmark.isDirectConnect())
			{
				container = com.google.android.material.R.attr.colorPrimaryContainer;
				on = com.google.android.material.R.attr.colorOnPrimaryContainer;
			}
			else
			{
				container = com.google.android.material.R.attr.colorSecondaryContainer;
				on = com.google.android.material.R.attr.colorOnSecondaryContainer;
			}
			final MaterialShapeDrawable circle = new MaterialShapeDrawable(
			    ShapeAppearanceModel.builder().setAllCorners(CornerFamily.ROUNDED, dp(c, 20)).build());
			circle.setFillColor(ColorStateList.valueOf(MaterialColors.getColor(icon, container)));
			icon.setBackground(circle);
			ImageViewCompat.setImageTintList(
			    icon, ColorStateList.valueOf(MaterialColors.getColor(icon, on)));
		}

		final ImageView more = row.findViewById(R.id.bookmark_icon2);
		final TextView title = row.findViewById(R.id.bookmark_text1);
		if (more != null && bookmark != null)
		{
			final CharSequence name = (title != null) ? title.getText() : "";
			more.setContentDescription(c.getString(bookmark.getType() == BookmarkBase.TYPE_MANUAL
			                                           ? R.string.captantan_list_row_options
			                                           : R.string.captantan_list_row_save,
			                                       name));
		}

		final ShapeAppearanceModel shape = shapeFor(c, position, count);
		row.setBackground(ripple(c, grouped ? ColorStateList.valueOf(elementColor(row)) : null,
		                         shape));
		row.setForeground(focusRing(row, shape));
	}

	// ****************************************************************************
	// Shapes and tones, shared with the list's other parts (ConnectionList)

	/** The rounded group: large corners at its ends, small ones between. */
	ShapeAppearanceModel shapeFor(Context c, int position, int count)
	{
		if (!grouped)
			return ShapeAppearanceModel.builder()
			    .setAllCorners(CornerFamily.ROUNDED, 0)
			    .build();
		final float outer = outerCorner(c);
		final float inner = innerCorner(c);
		final float top = (position == 0) ? outer : inner;
		final float bottom = (position == count - 1) ? outer : inner;
		return ShapeAppearanceModel.builder()
		    .setTopLeftCorner(CornerFamily.ROUNDED, top)
		    .setTopRightCorner(CornerFamily.ROUNDED, top)
		    .setBottomLeftCorner(CornerFamily.ROUNDED, bottom)
		    .setBottomRightCorner(CornerFamily.ROUNDED, bottom)
		    .build();
	}

	static float outerCorner(Context c)
	{
		return dimen(c, com.google.android.material.R.attr.shapeCornerSizeLargeIncreased, 20);
	}

	static float innerCorner(Context c)
	{
		return dimen(c, com.google.android.material.R.attr.shapeCornerSizeExtraSmall, 4);
	}

	/**
	 * The screen behind the groups. Light: a container tone with the elements one step lighter
	 * than white is not (the pair that read on the tablet, 6.1b, a step softer for a whole page).
	 * Dark: the surface, with the elements a lighter container.
	 */
	static int pageColor(View v)
	{
		return MaterialColors.getColor(
		    v, isNight(v.getContext()) ? com.google.android.material.R.attr.colorSurface
		                               : com.google.android.material.R.attr.colorSurfaceContainer);
	}

	/** Rows, the running card's neighbours and the search bar on the page. */
	static int elementColor(View v)
	{
		return MaterialColors.getColor(
		    v, isNight(v.getContext())
		           ? com.google.android.material.R.attr.colorSurfaceContainerHigh
		           : com.google.android.material.R.attr.colorSurfaceContainerLowest);
	}

	static boolean isNight(Context c)
	{
		return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) ==
		    Configuration.UI_MODE_NIGHT_YES;
	}

	/** A shape filled with {@code fill} (none: transparent), with the state layers clipped to it. */
	static Drawable ripple(Context c, ColorStateList fill, ShapeAppearanceModel shape)
	{
		final MaterialShapeDrawable content = new MaterialShapeDrawable(shape);
		content.setFillColor(fill != null ? fill : ColorStateList.valueOf(Color.TRANSPARENT));
		final MaterialShapeDrawable mask = new MaterialShapeDrawable(shape);
		mask.setFillColor(ColorStateList.valueOf(Color.WHITE));
		final int highlight = MaterialColors.getColor(c, androidx.appcompat.R.attr.colorControlHighlight,
		                                              Color.GRAY);
		return new RippleDrawable(ColorStateList.valueOf(highlight), content, mask);
	}

	/** Material 3's focus indicator: a ring in the secondary colour, only under keyboard focus. */
	static Drawable focusRing(View v, ShapeAppearanceModel shape)
	{
		final MaterialShapeDrawable ring = new MaterialShapeDrawable(shape);
		ring.setFillColor(ColorStateList.valueOf(Color.TRANSPARENT));
		ring.setStroke(dp(v.getContext(), 3),
		               MaterialColors.getColor(v, com.google.android.material.R.attr.colorSecondary));
		final StateListDrawable states = new StateListDrawable();
		states.addState(new int[] { android.R.attr.state_focused }, ring);
		return states;
	}

	/** The 2 dp between rows of a group. */
	static final class Gaps extends RecyclerView.ItemDecoration
	{
		private final ConnectionRows rows;

		Gaps(ConnectionRows rows)
		{
			this.rows = rows;
		}

		@Override
		public void getItemOffsets(@NonNull Rect out, @NonNull View view,
		                           @NonNull RecyclerView parent, @NonNull RecyclerView.State state)
		{
			final RecyclerView.ViewHolder holder = parent.getChildViewHolder(view);
			if (holder == null || holder.getBindingAdapter() != rows)
				return;
			final int position = holder.getBindingAdapterPosition();
			if (position != RecyclerView.NO_POSITION && position < rows.getItemCount() - 1)
				out.bottom = dp(view.getContext(), 2);
		}
	}

	// ****************************************************************************

	static int dp(Context c, float dp)
	{
		return Math.round(dp * c.getResources().getDisplayMetrics().density);
	}

	static int resolve(Context c, @AttrRes int attr)
	{
		final TypedValue tv = new TypedValue();
		return c.getTheme().resolveAttribute(attr, tv, true) ? tv.resourceId : 0;
	}

	private static float dimen(Context c, @AttrRes int attr, float fallbackDp)
	{
		final TypedValue tv = new TypedValue();
		if (c.getTheme().resolveAttribute(attr, tv, true) &&
		    tv.type == TypedValue.TYPE_DIMENSION)
			return tv.getDimension(c.getResources().getDisplayMetrics());
		return fallbackDp * c.getResources().getDisplayMetrics().density;
	}
}
