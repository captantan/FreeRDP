/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: preference screens with the connection list's rounded groups (roadmap 7.2b).
 */

package com.freerdp.freerdpcore.captantan;

import android.app.Activity;
import android.app.Application;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.shape.ShapeAppearanceModel;

/**
 * Every AndroidX preference screen of the app (the bookmark editor and its sub-screens, the app
 * settings, the fork's RDP options) in the form of the connection list ({@link ConnectionList}):
 * the page in the list's page tone, the preferences of each category one rounded group of
 * elements, 2 dp apart, with the category's title above it; at most 720 dp wide and centred;
 * no dividers. The preferences' own look (switches, type) is the theme's
 * ({@code values/captantan_preference_styles.xml}).
 *
 * <p>Installed once for the process ({@link #install}, from GlobalApp): any activity's
 * {@link PreferenceFragmentCompat} is styled when its view is made. Upstream's fragments,
 * activities and XML are not edited; what the preferences read and write is unchanged. The
 * styling wraps the screen's {@link PreferenceGroupAdapter} (as {@link ConnectionRows} wraps the
 * list's), so the groups follow preferences that appear, disappear or change.
 */
public final class SettingsStyle
{
	private static final int MAX_WIDTH_DP = 720;

	private SettingsStyle()
	{
	}

	/** Hook in GlobalApp.onCreate. */
	public static void install(Application app)
	{
		app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
			@Override public void onActivityPreCreated(@NonNull Activity a, @Nullable Bundle b)
			{
				if (a instanceof FragmentActivity)
					((FragmentActivity)a)
					    .getSupportFragmentManager()
					    .registerFragmentLifecycleCallbacks(FRAGMENTS, true);
			}

			@Override public void onActivityCreated(@NonNull Activity a, @Nullable Bundle b)
			{
			}

			@Override public void onActivityStarted(@NonNull Activity a)
			{
			}

			@Override public void onActivityResumed(@NonNull Activity a)
			{
			}

			@Override public void onActivityPaused(@NonNull Activity a)
			{
			}

			@Override public void onActivityStopped(@NonNull Activity a)
			{
			}

			@Override public void onActivitySaveInstanceState(@NonNull Activity a, @NonNull Bundle b)
			{
			}

			@Override public void onActivityDestroyed(@NonNull Activity a)
			{
			}
		});
	}

	private static final FragmentManager.FragmentLifecycleCallbacks FRAGMENTS =
	    new FragmentManager.FragmentLifecycleCallbacks() {
		    @Override
		    public void onFragmentViewCreated(@NonNull FragmentManager fm, @NonNull Fragment f,
		                                      @NonNull View v, @Nullable Bundle savedInstanceState)
		    {
			    if (f instanceof PreferenceFragmentCompat)
				    style((PreferenceFragmentCompat)f);
		    }
	    };

	private static void style(PreferenceFragmentCompat fragment)
	{
		final RecyclerView list = fragment.getListView();
		if (list == null)
			return;
		fragment.setDivider(null);
		final int page = ConnectionRows.pageColor(list);
		list.setBackgroundColor(page);
		list.setClipToPadding(false);
		final Activity activity = fragment.getActivity();
		if (activity instanceof AppCompatActivity)
		{
			// The bar and the window (behind the status bar) in the page's tone too.
			activity.getWindow().setBackgroundDrawable(new ColorDrawable(page));
			final ActionBar bar = ((AppCompatActivity)activity).getSupportActionBar();
			if (bar != null)
				bar.setBackgroundDrawable(new ColorDrawable(page));
		}
		if (list.getAdapter() instanceof PreferenceGroupAdapter)
		{
			final Groups groups = new Groups((PreferenceGroupAdapter)list.getAdapter());
			list.setAdapter(groups);
			list.addItemDecoration(new Gaps(groups));
		}
		list.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
			if (r - l != or - ol)
				v.post(() -> pad(list));
		});
		pad(list);
	}

	/** At most MAX_WIDTH_DP wide and centred, 16 dp at least from the sides. */
	private static void pad(RecyclerView list)
	{
		final int width = list.getWidth();
		final int min = ConnectionRows.dp(list.getContext(), 16);
		final int side =
		    width == 0
		        ? min
		        : Math.max(min, (width - ConnectionRows.dp(list.getContext(), MAX_WIDTH_DP)) / 2);
		final int bottom = ConnectionRows.dp(list.getContext(), 24);
		if (list.getPaddingLeft() != side || list.getPaddingBottom() != bottom)
			list.setPaddingRelative(side, ConnectionRows.dp(list.getContext(), 8), side, bottom);
	}

	// ****************************************************************************

	/**
	 * Upstream's adapter, with each preference's place in its group drawn as its background:
	 * a category is a title, the preferences between two categories one rounded group.
	 */
	private static final class Groups extends RecyclerView.Adapter<PreferenceViewHolder>
	    implements PreferenceGroup.PreferencePositionCallback
	{
		private final PreferenceGroupAdapter inner;

		Groups(PreferenceGroupAdapter inner)
		{
			this.inner = inner;
			setHasStableIds(inner.hasStableIds());
			inner.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
				@Override public void onChanged()
				{
					notifyDataSetChanged();
				}

				@Override public void onItemRangeChanged(int start, int count)
				{
					notifyItemRangeChanged(start, count);
				}

				@Override public void onItemRangeChanged(int start, int count, Object payload)
				{
					notifyItemRangeChanged(start, count, payload);
				}

				// A preference added or taken away changes its neighbours' corners.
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

		@Override public int getItemCount()
		{
			return inner.getItemCount();
		}

		@Override public int getItemViewType(int position)
		{
			return inner.getItemViewType(position);
		}

		@Override public long getItemId(int position)
		{
			return inner.getItemId(position);
		}

		@NonNull @Override
		public PreferenceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType)
		{
			return inner.onCreateViewHolder(parent, viewType);
		}

		@Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder, int position)
		{
			inner.onBindViewHolder(holder, position);
			final View row = holder.itemView;
			if (isTitle(position))
				return; // upstream's own background (none to speak of) and layout
			// PreferenceViewHolder puts its first background back on every bind: set ours after.
			final int first = groupStart(position);
			final int last = groupEnd(position);
			final RowShape shape = new RowShape(position - first, last - first + 1);
			final ShapeAppearanceModel model = shape.model(row);
			row.setBackground(ConnectionRows.ripple(
			    row.getContext(), ColorStateList.valueOf(ConnectionRows.elementColor(row)), model));
			row.setForeground(ConnectionRows.focusRing(row, model));
		}

		boolean isTitle(int position)
		{
			final Preference p = inner.getItem(position);
			return p instanceof PreferenceCategory;
		}

		private int groupStart(int position)
		{
			int p = position;
			while (p > 0 && !isTitle(p - 1))
				p--;
			return p;
		}

		private int groupEnd(int position)
		{
			int p = position;
			while (p < getItemCount() - 1 && !isTitle(p + 1))
				p++;
			return p;
		}

		@Override public int getPreferenceAdapterPosition(@NonNull String key)
		{
			return inner.getPreferenceAdapterPosition(key);
		}

		@Override public int getPreferenceAdapterPosition(@NonNull Preference preference)
		{
			return inner.getPreferenceAdapterPosition(preference);
		}
	}

	/** A preference's place in its group: the corners of ConnectionRows' groups. */
	private static final class RowShape
	{
		final int index;
		final int count;

		RowShape(int index, int count)
		{
			this.index = index;
			this.count = count;
		}

		ShapeAppearanceModel model(View v)
		{
			final float outer = ConnectionRows.outerCorner(v.getContext());
			final float inner = ConnectionRows.innerCorner(v.getContext());
			final float top = (index == 0) ? outer : inner;
			final float bottom = (index == count - 1) ? outer : inner;
			return ShapeAppearanceModel.builder()
			    .setTopLeftCornerSize(top)
			    .setTopRightCornerSize(top)
			    .setBottomLeftCornerSize(bottom)
			    .setBottomRightCornerSize(bottom)
			    .build();
		}
	}

	/** 2 dp between the preferences of a group. */
	private static final class Gaps extends RecyclerView.ItemDecoration
	{
		private final Groups groups;

		Gaps(Groups groups)
		{
			this.groups = groups;
		}

		@Override
		public void getItemOffsets(@NonNull Rect out, @NonNull View view,
		                           @NonNull RecyclerView parent, @NonNull RecyclerView.State state)
		{
			final int position = parent.getChildAdapterPosition(view);
			if (position == RecyclerView.NO_POSITION || position >= groups.getItemCount() - 1)
				return;
			if (!groups.isTitle(position) && !groups.isTitle(position + 1))
				out.bottom = ConnectionRows.dp(view.getContext(), 2);
		}
	}
}
