/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: the connection list (HomeActivity) in Material 3 form (roadmap 7.2b).
 */

package com.freerdp.freerdpcore.captantan;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.search.SearchBar;
import com.google.android.material.search.SearchView;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.domain.BookmarkBase;
import com.freerdp.freerdpcore.domain.ConnectionReference;
import com.freerdp.freerdpcore.presentation.BookmarkActivity;
import com.freerdp.freerdpcore.presentation.HomeViewModel;
import com.freerdp.freerdpcore.utils.BookmarkListAdapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Builds the connection list's Material 3 frame around upstream's views, from the HomeSessions
 * hook at the end of {@code HomeActivity.onCreate}. Upstream's activity, view model, adapter, row
 * layout, menus and their handlers stay as they are and do the work:
 *
 * <ul>
 * <li><b>Top bar:</b> a search bar instead of the action bar (hidden). Its menu is upstream's
 * {@code home_menu} without Search and New (Settings shown, Help and About in the overflow); an
 * item goes to upstream's {@code HomeActivity.onOptionsItemSelected}.
 * <li><b>Search and quick connect:</b> a tap on the bar opens Material's search view; what is typed
 * goes to upstream's {@code HomeViewModel.loadBookmarks}, as upstream's search field did, and the
 * results (upstream's "Connect to" row, history, matching connections) are upstream's rows. Enter
 * or Go connects to what was typed (its "Connect to" row, tapped). A tap on a result is upstream's
 * tap; upstream then clears its search, and the search view closes. Closing the view clears the
 * search.
 * <li><b>The list:</b> upstream's rows in Material 3 form ({@link ConnectionRows}), after the running
 * sessions ({@link HomeSessions}) when there are any, with section labels then; an empty state when
 * nothing is saved; at most 720 dp wide, centred, scrolling behind the navigation bar.
 * <li><b>New connection:</b> an extended floating action button (upstream's "New" opened the same
 * editor), which shrinks to its icon while the list scrolls down.
 * </ul>
 *
 * Recreation (rotation, a move to another display, a theme change) keeps the search: upstream's view
 * model keeps the query, and the search view is opened again with it.
 *
 * <p>Package 8.1: the list is the session window's page for "no session" ({@link ConnectionPage}),
 * which builds upstream's views itself and is this frame's {@link Host}. HomeActivity, which only
 * forwards to a session window since 8.1, is the other host ({@link HomeSessions}), kept so that
 * upstream's screen still works should the forward ever be taken out.
 */
final class ConnectionList
{
	/** What the list needs from the screen it is on. */
	interface Host
	{
		/** An item of the top bar's menu (upstream's home_menu: Settings, Help, About). */
		boolean onMenuItem(MenuItem item);

		/** The "Running" card: the session switcher. */
		void openSwitcher();

		/**
		 * Enter in the search: connect to the typed host, as a tap on upstream's "Connect to"
		 * row would ({@code connectionReference} is that row's reference).
		 */
		void quickConnect(String connectionReference, Runnable tapRow);

		/**
		 * Whether the list closes its search on Back itself, with a callback on the activity's
		 * dispatcher (HomeActivity). The session window asks {@link #closeSearch} from its own Back.
		 */
		boolean ownBack();
	}

	private static final String TAG = SessionRegistry.TAG;

	private final AppCompatActivity activity;
	private final Host host;
	private final HomeViewModel model;
	private final RecyclerView list;
	private final RecyclerView results;
	private final ConnectionRows rows;
	private final Header header = new Header();
	private final Empty empty = new Empty();
	private final SearchBar bar;
	private final SearchView search;
	private final ExtendedFloatingActionButton add;
	private final OnBackPressedCallback closeSearch;
	private Insets bars = Insets.NONE;
	private Insets ime = Insets.NONE;
	/** The search text is being set here, not typed: do not search for it again. */
	private boolean syncing;
	/** Enter was pressed before the results for the typed text arrived. */
	private boolean goPending;
	/** The view model's observer, taken off again by {@link #destroy} (8.1: a page built again). */
	private final androidx.lifecycle.Observer<List<BookmarkBase>> onData = bookmarks -> onData();
	/** The top bar's extra top padding (8.1: the tab strip's row of a desktop window). */
	private int extraTop;
	private AppBarLayout appBar;

	/**
	 * Builds the frame, or returns null (and changes nothing) if upstream's screen is not what
	 * this expects.
	 */
	static ConnectionList install(AppCompatActivity activity, ViewGroup root, Host host)
	{
		final RecyclerView list = root.findViewById(R.id.recyclerViewBookmarks);
		if (!(root instanceof RelativeLayout) || list == null ||
		    !(list.getAdapter() instanceof BookmarkListAdapter))
		{
			Log.w(TAG, "list: upstream's screen changed, Material frame not installed");
			return null;
		}
		return new ConnectionList(activity, root, list, (BookmarkListAdapter)list.getAdapter(), host);
	}

	private ConnectionList(AppCompatActivity activity, ViewGroup root, RecyclerView list,
	                       BookmarkListAdapter upstream, Host host)
	{
		this.activity = activity;
		this.host = host;
		this.list = list;
		this.model = new ViewModelProvider(activity).get(HomeViewModel.class);

		final ActionBar actionBar = activity.getSupportActionBar();
		if (actionBar != null)
		{
			actionBar.setShowHideAnimationEnabled(false);
			actionBar.hide();
		}

		// The frame takes the insets itself (home.xml's root had fitsSystemWindows).
		root.setFitsSystemWindows(false);
		root.setPadding(0, 0, 0, 0);
		final CoordinatorLayout frame = (CoordinatorLayout)LayoutInflater.from(activity).inflate(
		    R.layout.captantan_connection_list, root, false);
		root.addView(frame, new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
		                                                    ViewGroup.LayoutParams.MATCH_PARENT));
		((ViewGroup)list.getParent()).removeView(list);
		final ViewGroup content = frame.findViewById(R.id.captantan_list_content);
		content.addView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
		                                                 ViewGroup.LayoutParams.MATCH_PARENT));
		frame.setBackgroundColor(ConnectionRows.pageColor(frame));

		// The list: running sessions, upstream's rows, the empty state.
		rows = new ConnectionRows(upstream, true);
		list.setAdapter(new ConcatAdapter(header, rows, empty));
		list.addItemDecoration(new ConnectionRows.Gaps(rows));
		list.setClipToPadding(false);
		list.setItemAnimator(null); // upstream redraws everything on each change
		rows.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
			@Override public void onChanged()
			{
				header.update();
				empty.update();
				onResults();
			}
		});

		// The search view's results: upstream's rows again, as plain list items.
		results = frame.findViewById(R.id.captantan_list_results);
		results.setLayoutManager(new LinearLayoutManager(activity));
		results.setAdapter(new ConnectionRows(upstream, false));
		results.setItemAnimator(null);

		bar = frame.findViewById(R.id.captantan_list_search_bar);
		bar.setBackgroundTintList(ColorStateList.valueOf(ConnectionRows.elementColor(bar)));
		bar.setMaxWidth(ConnectionRows.dp(activity, MAX_WIDTH_DP));
		setUpMenu();

		search = frame.findViewById(R.id.captantan_list_search_view);
		search.setupWithSearchBar(bar);
		search.setVisible(false); // opened by the bar, or below for a search kept over a recreation
		setUpSearch();
		closeSearch = new OnBackPressedCallback(false) {
			@Override public void handleOnBackPressed()
			{
				search.hide();
			}
		};
		// Added after upstream's own (the question on leaving), so it is asked first. In a session
		// window (8.1) the window's Back asks closeSearch() instead.
		if (host.ownBack())
			activity.getOnBackPressedDispatcher().addCallback(activity, closeSearch);

		add = frame.findViewById(R.id.captantan_list_add);
		add.setOnClickListener(v -> activity.startActivity(new Intent(activity, BookmarkActivity.class)));
		list.addOnScrollListener(new RecyclerView.OnScrollListener() {
			@Override public void onScrolled(@NonNull RecyclerView rv, int dx, int dy)
			{
				if (!rv.canScrollVertically(-1) || dy < 0)
					add.extend();
				else if (dy > 0)
					add.shrink();
			}
		});

		setUpInsets(frame);

		// Upstream's observer (registered before this) has filled its adapter by then.
		model.getBookmarks().observe(activity, onData);

		final String query = model.getCurrentQuery();
		if (query != null && !query.isEmpty())
			search.post(() -> openSearch(query));
		Log.i(TAG, "list: Material frame installed" +
		               ((query != null && !query.isEmpty()) ? ", search open" : ""));
	}

	private static final int MAX_WIDTH_DP = 720;

	// ****************************************************************************
	// The top bar and its menu

	private void setUpMenu()
	{
		// Upstream's menu, so a new item of upstream's appears; its handler does the work.
		bar.inflateMenu(R.menu.home_menu);
		final Menu menu = bar.getMenu();
		menu.removeItem(R.id.action_search);
		menu.removeItem(R.id.newBookmark);
		// Settings in the bar; the rest (Help, About) in the fork's Material menu behind "more"
		// (the toolbar's own overflow menu is AppCompat's, in the older style).
		final List<MenuItem> more = new ArrayList<>();
		for (int i = 0; i < menu.size(); i++)
		{
			final MenuItem item = menu.getItem(i);
			if (item.getItemId() == R.id.appSettings)
				item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
			else
				more.add(item);
		}
		if (!more.isEmpty())
		{
			for (MenuItem item : more)
				item.setVisible(false);
			final View button = LayoutInflater.from(bar.getContext())
			                        .inflate(R.layout.captantan_list_more, bar, false);
			button.setOnClickListener(v -> {
				final PopupMenu holder = new PopupMenu(activity, v);
				for (MenuItem item : more)
					holder.getMenu()
					    .add(Menu.NONE, item.getItemId(), Menu.NONE, item.getTitle())
					    .setIcon(item.getIcon());
				holder.setOnMenuItemClickListener(host::onMenuItem);
				MaterialMenu.show(v, holder.getMenu());
			});
			final MenuItem overflow =
			    menu.add(Menu.NONE, R.id.captantan_list_more, Menu.CATEGORY_SECONDARY,
			             R.string.captantan_list_more);
			overflow.setActionView(button);
			overflow.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
		}
		bar.setOnMenuItemClickListener(host::onMenuItem);
	}

	// ****************************************************************************
	// Search and quick connect

	private void setUpSearch()
	{
		final EditText field = search.getEditText();
		field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
		field.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
		field.addTextChangedListener(new TextWatcher() {
			@Override public void beforeTextChanged(CharSequence s, int start, int count, int after)
			{
			}

			@Override public void onTextChanged(CharSequence s, int start, int before, int count)
			{
			}

			@Override public void afterTextChanged(Editable s)
			{
				goPending = false;
				if (!syncing)
					model.loadBookmarks(s.toString().trim());
			}
		});
		field.setOnEditorActionListener((v, actionId, event) -> {
			final boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;
			if (actionId != EditorInfo.IME_ACTION_GO && !enter)
				return false;
			if (event == null || event.getAction() == KeyEvent.ACTION_DOWN)
				go();
			return true;
		});
		search.addTransitionListener((view, previous, now) -> {
			closeSearch.setEnabled(now == SearchView.TransitionState.SHOWING ||
			                       now == SearchView.TransitionState.SHOWN);
			if (now == SearchView.TransitionState.HIDDEN && search.getText().length() > 0)
			{
				// Closing the search clears it, so the list shows every connection again.
				search.setText("");
			}
		});
		results.addOnScrollListener(new RecyclerView.OnScrollListener() {
			@Override public void onScrollStateChanged(@NonNull RecyclerView rv, int state)
			{
				if (state == RecyclerView.SCROLL_STATE_DRAGGING)
					search.clearFocusAndHideKeyboard(); // see the results behind the keyboard
			}
		});
	}

	/**
	 * Package 8.1: closes the search view if it is open (the session window's Back). True if it
	 * was.
	 */
	boolean closeSearch()
	{
		if (!search.isShowing())
			return false;
		search.hide();
		return true;
	}

	/** Whether the search view is open. */
	boolean isSearchOpen()
	{
		return search.isShowing();
	}

	/** Package 8.1: the page is built again (theme, density): its observer goes. */
	void destroy()
	{
		model.getBookmarks().removeObserver(onData);
		closeSearch.remove();
	}

	/** Package 8.1: room above the top bar for the tab strip's own row, in pixels. */
	void setExtraTop(int px)
	{
		if (px == extraTop)
			return;
		extraTop = px;
		// The open search view covers the page; it starts below the row too.
		final ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams)search.getLayoutParams();
		lp.topMargin = px;
		search.setLayoutParams(lp);
		if (appBar != null)
			ViewCompat.requestApplyInsets(appBar.getRootView());
	}

	/** Opens the search view, with a text if one is given (null: as it is). */
	void openSearch(String text)
	{
		if (activity.isFinishing() || activity.isDestroyed())
			return;
		if (text != null && !TextUtils.equals(search.getText(), text))
		{
			syncing = true;
			search.setText(text);
			syncing = false;
		}
		if (!search.isShowing())
			search.show();
		closeSearch.setEnabled(true);
	}

	/** Enter: connect to what was typed, through upstream's "Connect to" row (its tap). */
	private void go()
	{
		final String typed = search.getText().toString().trim();
		if (typed.isEmpty())
			return;
		goPending = true;
		onResults();
	}

	private void onResults()
	{
		if (!goPending)
			return;
		final String typed = search.getText().toString().trim();
		final List<BookmarkBase> items = rows.items();
		if (items == null || items.isEmpty())
			return;
		final BookmarkBase first = items.get(0);
		if (first.getType() != BookmarkBase.TYPE_QUICKCONNECT || !first.isDirectConnect() ||
		    !typed.equals(first.getHostname()))
			return; // the results for an earlier text: wait for these
		goPending = false;
		// Package 8.1: no longer through the row view, which may not be laid out yet (the Enter
		// was then dropped without a word): the host connects to the row's reference itself.
		final String ref = ConnectionReference.getHostnameReference(first.getHostname());
		Log.i(TAG, "list: quick connect from the search field (Enter)");
		host.quickConnect(ref, () -> tapFirstResult(0));
	}

	/** HomeActivity's quick connect: upstream's tap on the first result, once it is laid out. */
	private void tapFirstResult(int tries)
	{
		results.post(() -> {
			final RecyclerView.ViewHolder holder = results.findViewHolderForAdapterPosition(0);
			if (holder != null)
				holder.itemView.performClick();
			else if (tries < 10)
				results.postDelayed(() -> tapFirstResult(tries + 1), 50);
			else
				Log.w(TAG, "list: quick connect dropped, the first result was never laid out");
		});
	}

	/** Upstream's list changed (a search, a load, or upstream's reset after a tap on a result). */
	private void onData()
	{
		final String query = model.getCurrentQuery();
		if ((query == null || query.isEmpty()) && search.getText().length() > 0)
		{
			// Upstream cleared its search after a tap on a result (it opened the connection).
			syncing = true;
			search.setText("");
			syncing = false;
			search.hide();
		}
	}

	// ****************************************************************************
	// Insets and width

	private void setUpInsets(CoordinatorLayout frame)
	{
		appBar = frame.findViewById(R.id.captantan_list_app_bar);
		ViewCompat.setOnApplyWindowInsetsListener(frame, (v, insets) -> {
			bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() |
			                        WindowInsetsCompat.Type.displayCutout());
			ime = insets.getInsets(WindowInsetsCompat.Type.ime());
			appBar.setPadding(bars.left, bars.top + extraTop, bars.right, 0);
			final ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams)add.getLayoutParams();
			final int margin = ConnectionRows.dp(activity, 16);
			lp.setMargins(margin + bars.left, margin, margin + bars.right, margin + bars.bottom);
			add.setLayoutParams(lp);
			pad();
			return insets; // the search view takes the status bar itself
		});
		list.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
			if (r - l != or - ol)
				v.post(this::pad);
		});
	}

	/** At most MAX_WIDTH_DP wide and centred, clear of the system bars and the button. */
	private void pad()
	{
		final int width = list.getWidth();
		if (width == 0)
			return;
		final int min = ConnectionRows.dp(activity, 16);
		final int max = ConnectionRows.dp(activity, MAX_WIDTH_DP);
		final int free = width - bars.left - bars.right;
		final int side = Math.max(min, (free - max) / 2);
		final int fab = add.getHeight() > 0 ? add.getHeight() : ConnectionRows.dp(activity, 56);
		list.setPadding(bars.left + side, 0, bars.right + side,
		                bars.bottom + fab + ConnectionRows.dp(activity, 32));
		final int resultsSide = Math.max(0, (free - max) / 2);
		results.setPadding(bars.left + resultsSide, results.getPaddingTop(),
		                   bars.right + resultsSide, Math.max(bars.bottom, ime.bottom));
	}

	// ****************************************************************************
	// Running sessions

	/** Sessions started, ended or changed state (HomeSessions): the card and the rows' marks. */
	void onSessionsChanged()
	{
		header.update();
		rows.notifyDataSetChanged();
		if (results.getAdapter() != null)
			results.getAdapter().notifyDataSetChanged();
	}

	/**
	 * "Running" with a card for the live sessions (a tap opens the switcher), then "Connections",
	 * while any session is live.
	 */
	private final class Header extends RecyclerView.Adapter<RecyclerView.ViewHolder>
	{
		private static final int LABEL_RUNNING = 1;
		private static final int CARD = 2;
		private static final int LABEL_CONNECTIONS = 3;
		private List<SessionHost> sessions = Collections.emptyList();
		private boolean labelConnections;

		void update()
		{
			sessions = SessionRegistry.getSessions();
			labelConnections = !sessions.isEmpty() && rows.getItemCount() > 0;
			notifyDataSetChanged();
		}

		@Override public int getItemCount()
		{
			return sessions.isEmpty() ? 0 : (labelConnections ? 3 : 2);
		}

		@Override public int getItemViewType(int position)
		{
			return position == 0 ? LABEL_RUNNING : position == 1 ? CARD : LABEL_CONNECTIONS;
		}

		@NonNull @Override
		public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type)
		{
			final LayoutInflater inflater = LayoutInflater.from(parent.getContext());
			final View v = inflater.inflate(
			    type == CARD ? R.layout.captantan_list_running : R.layout.captantan_list_section,
			    parent, false);
			if (type == LABEL_RUNNING)
				((TextView)v).setText(R.string.captantan_list_running);
			else if (type == LABEL_CONNECTIONS)
				((TextView)v).setText(R.string.captantan_list_connections);
			else
				v.setOnClickListener(x -> host.openSwitcher());
			return new RecyclerView.ViewHolder(v) {};
		}

		@Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position)
		{
			if (getItemViewType(position) != CARD)
				return;
			final View card = holder.itemView;
			boolean attention = false;
			final StringBuilder names = new StringBuilder();
			for (SessionHost host : sessions)
			{
				attention |= host.needsAttention();
				if (names.length() > 0)
					names.append(", ");
				names.append(host.getTitle());
			}
			final int container = attention
			                          ? com.google.android.material.R.attr.colorErrorContainer
			                          : com.google.android.material.R.attr.colorSecondaryContainer;
			final int on = attention
			                   ? com.google.android.material.R.attr.colorOnErrorContainer
			                   : com.google.android.material.R.attr.colorOnSecondaryContainer;
			final int onColour = MaterialColors.getColor(card, on);
			final ShapeAppearanceModel shape =
			    ShapeAppearanceModel.builder()
			        .setAllCorners(CornerFamily.ROUNDED, ConnectionRows.outerCorner(activity))
			        .build();
			card.setBackground(ConnectionRows.ripple(
			    activity, ColorStateList.valueOf(MaterialColors.getColor(card, container)), shape));
			card.setForeground(ConnectionRows.focusRing(card, shape));

			final TextView title = card.findViewById(R.id.captantan_list_running_title);
			final TextView text = card.findViewById(R.id.captantan_list_running_text);
			title.setText(attention ? activity.getString(R.string.captantan_sessions_attention)
			                        : activity.getResources().getQuantityString(
			                              R.plurals.captantan_notification_sessions_running,
			                              sessions.size(), sessions.size()));
			title.setTextColor(onColour);
			text.setText(names);
			text.setTextColor(onColour);
			text.setVisibility(names.length() > 0 ? View.VISIBLE : View.GONE);

			final ImageView icon = card.findViewById(R.id.captantan_list_running_icon);
			final MaterialShapeDrawable circle = new MaterialShapeDrawable(
			    ShapeAppearanceModel.builder()
			        .setAllCorners(CornerFamily.ROUNDED, ConnectionRows.dp(activity, 20))
			        .build());
			circle.setFillColor(ColorStateList.valueOf(MaterialColors.getColor(
			    card, attention ? androidx.appcompat.R.attr.colorError
			                    : androidx.appcompat.R.attr.colorPrimary)));
			icon.setBackground(circle);
			ImageViewCompat.setImageTintList(
			    icon, ColorStateList.valueOf(MaterialColors.getColor(
			              card, attention ? com.google.android.material.R.attr.colorOnError
			                              : com.google.android.material.R.attr.colorOnPrimary)));
			ImageViewCompat.setImageTintList(card.findViewById(R.id.captantan_list_running_chevron),
			                                 ColorStateList.valueOf(onColour));
			card.setContentDescription(title.getText() + ". " + names);
		}
	}

	// ****************************************************************************
	// Nothing saved

	/** Shown once upstream has loaded the list and it is empty (and nothing is searched). */
	private final class Empty extends RecyclerView.Adapter<RecyclerView.ViewHolder>
	{
		private boolean shown;

		void update()
		{
			final List<BookmarkBase> items = rows.items();
			// Upstream's view model starts with Collections.emptyList() until its first load.
			final boolean loaded = items != null && items != Collections.<BookmarkBase>emptyList();
			final String query = model.getCurrentQuery();
			final boolean now = loaded && items.isEmpty() && (query == null || query.isEmpty());
			if (now != shown)
			{
				shown = now;
				notifyDataSetChanged();
			}
		}

		@Override public int getItemCount()
		{
			return shown ? 1 : 0;
		}

		@NonNull @Override
		public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type)
		{
			final View v = LayoutInflater.from(parent.getContext())
			                   .inflate(R.layout.captantan_list_empty, parent, false);
			final ImageView icon = v.findViewById(R.id.captantan_list_empty_icon);
			final MaterialShapeDrawable circle = new MaterialShapeDrawable(
			    ShapeAppearanceModel.builder()
			        .setAllCorners(CornerFamily.ROUNDED, ConnectionRows.dp(activity, 48))
			        .build());
			circle.setFillColor(ColorStateList.valueOf(MaterialColors.getColor(
			    v, com.google.android.material.R.attr.colorSecondaryContainer)));
			icon.setBackground(circle);
			ImageViewCompat.setImageTintList(
			    icon, ColorStateList.valueOf(MaterialColors.getColor(
			              v, com.google.android.material.R.attr.colorOnSecondaryContainer)));
			v.findViewById(R.id.captantan_list_empty_once).setOnClickListener(x -> openSearch(null));
			return new RecyclerView.ViewHolder(v) {};
		}

		@Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position)
		{
		}
	}
}
