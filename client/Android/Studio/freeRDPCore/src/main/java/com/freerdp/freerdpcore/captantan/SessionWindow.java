/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: a session window as a viewer of one live session.
 */

package com.freerdp.freerdpcore.captantan;

import android.app.ActivityManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.view.ViewCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.application.SessionState;
import com.freerdp.freerdpcore.domain.BookmarkBase;
import com.freerdp.freerdpcore.domain.ConnectionReference;
import com.freerdp.freerdpcore.presentation.ExtendedKeyboardView;
import com.freerdp.freerdpcore.presentation.ScrollView2D;
import com.freerdp.freerdpcore.presentation.SessionActivity;
import com.freerdp.freerdpcore.presentation.SessionDialogs;
import com.freerdp.freerdpcore.presentation.SessionInputManager;
import com.freerdp.freerdpcore.presentation.SessionView;
import com.freerdp.freerdpcore.presentation.TouchPointerView;
import com.freerdp.freerdpcore.services.LibFreeRDP;

import java.util.function.Consumer;

/**
 * What makes a {@link SessionActivity} a viewer (package 2.1): the window shows one live session
 * ({@link SessionHost}) at a time, or none, and can let go of it without ending it. One of these
 * belongs to each SessionActivity, which calls it from a handful of one-line hooks; everything
 * here runs on the UI thread.
 *
 * <p><b>States.</b> A window is <i>empty</i> (no session), <i>attached</i> to a session that is
 * still connecting (the progress dialog is up, nothing is bound), or <i>bound</i> (attached to a
 * connected session whose surface is in the view and whose instance gets the window's input).
 *
 * <pre>
 *   empty --show(session)--> attached --session connects--> bound
 *     ^                         |                              |
 *     +----- release: another launch, Back "leave", the window is destroyed, the session moved
 *            to another window, or the session ended (then the window also closes)
 * </pre>
 *
 * <p><b>The two rules.</b> A window shows one session: {@link #show} lets go of the current one
 * first. A session is shown in at most one window: {@link SessionHost#attach} makes the window
 * that showed it before let go and close ({@link #lose}). Since package 2.2 a launch that reaches
 * a window for a session that another window shows brings that window to the front instead
 * ({@link #leaveFor}), and so does a switch to it ({@link #switchTo}); only "open in new window"
 * moves a session from one window to another.
 *
 * <p><b>What the window shows, and its intent.</b> The activity's intent always names the session
 * the window shows ({@link SessionLauncher#intentFor}), whatever the window was launched with, and
 * it is kept in the activity's saved state. A recreated window (a configuration change the
 * activity does not handle, a restore after the process died) therefore shows, or connects again,
 * the session it showed last.
 *
 * <p><b>The page</b> (package 8.1). A window that shows no session shows the connection list,
 * the owner's "new tab" page ({@link ConnectionPage}): when it opens with nothing to show (the
 * launcher icon), after Back in a session (the session goes on, as a tab of the window), on "+"
 * in a desktop window's tab strip and the switcher's links, and when its shown session ends with
 * no other tab to show. A connection chosen on the page opens in this window ({@link
 * #openFromPage}). A window no longer closes because it has nothing to show; it closes on Back
 * on the page (or its × in a desktop window).
 *
 * <p><b>What the activity still does.</b> Its views, input, toolbar, insets and dialogs are
 * upstream's. The window-side reactions to a session (bind the surface, keep the screen on, the
 * failure toast, closing) are still upstream's private methods, reached through {@link Ports};
 * pointer, clipboard and remote-app callbacks are passed to upstream's own implementations of them
 * in the activity ({@link #forward}).
 */
public final class SessionWindow
{
	/**
	 * The flags for opening a session from anywhere in the app. With the activity's
	 * launchMode="singleTop" and its own task affinity this means: the one session window if there
	 * is one (it gets the launch through onNewIntent and shows what was asked for), a new one if
	 * there is none. A second window is only made on purpose (package 2.2: these flags plus
	 * FLAG_ACTIVITY_NEW_DOCUMENT and FLAG_ACTIVITY_MULTIPLE_TASK).
	 */
	public static final int LAUNCH_FLAGS = Intent.FLAG_ACTIVITY_NEW_TASK;

	/**
	 * Optional string extra of a SessionActivity launch: the token of the live session to show
	 * ({@link SessionHost#getToken}). Without it, or when that session is gone, the launch's
	 * connection reference or link decides: its live session if there is one, else a new connection.
	 */
	public static final String EXTRA_SESSION = "com.freerdp.freerdpcore.captantan.session";

	/**
	 * Package 6.2: boolean extra of a launch that makes a new task (FLAG_ACTIVITY_MULTIPLE_TASK)
	 * for the session window of a display that has none, so that it is not taken for a window of
	 * its own ({@link SessionLauncher#launch}).
	 */
	static final String EXTRA_SESSION_WINDOW = "com.freerdp.freerdpcore.captantan.session_window";

	/**
	 * Package 6.2: boolean extra of a launch that brings a session shown in a window on another
	 * display to this one (the owner's choice for a tap in the connection list): the window it
	 * reaches takes the session from the window that shows it ({@link #leaveFor}).
	 */
	static final String EXTRA_TAKE = "com.freerdp.freerdpcore.captantan.take";

	/**
	 * Package 8.1: boolean extra of a SessionActivity launch: show the connection list (the page)
	 * in the window it reaches; the session it showed goes on as a tab.
	 */
	static final String EXTRA_PAGE = "com.freerdp.freerdpcore.captantan.page";
	/** Package 8.1: with {@link #EXTRA_PAGE}, open the page's search (a new connection). */
	static final String EXTRA_PAGE_SEARCH = "com.freerdp.freerdpcore.captantan.page_search";

	/** What this class needs from the activity's private parts. Implemented in SessionActivity. */
	public interface Ports
	{
		/**
		 * Points the activity's own {@code session} field at a session, or at none (null), and
		 * resets what it remembers about the previous one.
		 */
		void setSession(SessionState state);

		SessionState getSession();

		/** Upstream's onSessionConnected(): binds the surface and the input to the window. */
		void connected();

		/**
		 * Package 6.2: the activity's onNewIntent(), for a launch that the app hands to this
		 * window itself ({@link #deliver}).
		 */
		void relaunch(Intent intent);
	}

	private static final String TAG = SessionRegistry.TAG;
	/** Saved state: the intent of the session the window showed (SessionLauncher.intentFor). */
	private static final String STATE_SHOWN = "com.freerdp.freerdpcore.captantan.window.shown";
	/** Saved state: whether the window was opened as a window of its own (package 6.1b). */
	private static final String STATE_OWN = "com.freerdp.freerdpcore.captantan.window.own";
	/** Saved state: the tokens of the window's tabs, for the window that replaces it (6.2). */
	private static final String STATE_TABS = "com.freerdp.freerdpcore.captantan.window.tabs";
	/** Saved state: the window showed the page (package 8.1). */
	private static final String STATE_PAGE = "com.freerdp.freerdpcore.captantan.window.page";
	private static int nextNumber = 1;

	private final String name = "w" + (nextNumber++);
	private final SessionActivity activity;
	private final Ports ports;
	private final SessionInputManager input;
	private final SessionDialogs dialogs;
	private final SessionView sessionView;
	private final ScrollView2D scrollView;
	private final TouchPointerView touchPointerView;
	/** Keeps the remote desktop the size of this window's viewport (package 3.2). */
	private final SessionResizeController resizer;
	/** The session bar (package 4.1), set up for each session this window shows. */
	private final SessionBar bar;
	private final TrackpadInput trackpad;
	private final TouchModeSwitch touchModes;
	private final PenInput pen;
	/** Fingers to the host as touch, in the touchscreen mode (package 8.4). */
	private final TouchscreenInput touchscreen;
	/** System-key capture while the window has focus (package 5.2). */
	private final KeyCaptureController keyCapture;
	/** The session tabs in a desktop window's caption bar (package 6.1b). */
	private SessionTabStrip tabStrip; // package 6.2: a new one for another display's density
	/** The connection statistics panel (package 7.1). */
	private final StatsPanel stats;
	/** The connection list, shown while the window shows no session (package 8.1). */
	private final ConnectionPage page;
	/** The session shown before the page, to go back to when the page closes (8.1). */
	private SessionHost beforePage;
	/**
	 * Package 6.1b: opened as a window of its own (a new window: "Open in new window", the eject,
	 * or the "Open new connections" setting), not as the session window a plain launch reaches.
	 * A window of its own remembers its bounds for its connection's bookmark (6.1); the session
	 * window for the app ({@link WindowBounds#rememberTabWindow}). Package 6.2: a window of its own
	 * that a plain launch reaches while no session window is open becomes the session window
	 * ({@link #leaveFor}): that is what it is from then on.
	 */
	private boolean ownWindow;
	/** The configuration's night bits the views were built with. */
	private int night;
	/** Package 6.2: the density and font scale the views were built with. */
	private int densityDpi;
	private float fontScale;

	/** The window's trackpad mode (package 4.3). */
	public TrackpadInput getTrackpad()
	{
		return trackpad;
	}

	/** The window's stylus handling (pen input). */
	PenInput getPen()
	{
		return pen;
	}

	/** The window's touch mode: direct touch, touch pointer or trackpad (package 4.3). */
	TouchModeSwitch getTouchModes()
	{
		return touchModes;
	}

	/** The session this window shows, or null. */
	private SessionHost host;
	/** True while the host's surface is in the view and its instance gets this window's input. */
	private boolean bound = false;
	/** Between the activity's onStart and onStop. */
	private boolean started = false;
	private boolean destroyed = false;
	private AlertDialog backDialog;
	/** Package 8.1: closing was asked about already, nothing more to ask (ClosePrompts). */
	boolean closeAsked;
	/** Package 8.3: a message for the window, shown when it is next visible ({@link #say}). */
	private CharSequence toSay;
	private SessionState blank;
	/** This window's own full screen, in a desktop window (package 6.1, {@link FullScreen}). */
	private boolean ownFullScreen = false;
	/** The task's label as last set (package 6.1); null is the app's name. */
	private String title;
	private boolean titlePending = false;
	private final Runnable applyTitle = this::applyTitle;

	/**
	 * Call in the activity's onCreate, when its views, toolbar and input manager exist.
	 *
	 * @param savedInstanceState the activity's; if it names the session the window showed before
	 *                           it was recreated, the window's intent becomes that session's
	 */
	public SessionWindow(SessionActivity activity, Ports ports, SessionInputManager input,
	                     SessionDialogs dialogs, Bundle savedInstanceState)
	{
		this.activity = activity;
		this.ports = ports;
		this.input = input;
		this.dialogs = dialogs;
		this.sessionView = activity.findViewById(R.id.sessionView);
		this.scrollView = activity.findViewById(R.id.sessionScrollView);
		this.touchPointerView = activity.findViewById(R.id.touchPointerView);
		this.resizer = new SessionResizeController(activity, name);
		this.bar = new SessionBar(this, input);
		this.stats = new StatsPanel(this);
		this.trackpad = new TrackpadInput(this, sessionView, scrollView, input);
		this.touchscreen = new TouchscreenInput(this, sessionView, trackpad);
		this.touchModes =
		    new TouchModeSwitch(this, input, touchPointerView, trackpad, touchscreen);
		this.pen = new PenInput(this, sessionView, trackpad, touchscreen);
		// Package 8.1: a window that is closing while it is still on screen may still open the
		// "Close all sessions?" dialog (after onDestroy, Android no longer lets the app).
		activity.getLifecycle().addObserver(new androidx.lifecycle.DefaultLifecycleObserver() {
			@Override public void onPause(androidx.lifecycle.LifecycleOwner owner)
			{
				if (activity.isFinishing() && !activity.isChangingConfigurations())
					ClosePrompts.windowFinishing(SessionWindow.this);
			}
		});
		this.keyCapture = new KeyCaptureController(this);
		bar.watchKeyCapture(keyCapture);
		this.night = activity.getResources().getConfiguration().uiMode &
		             Configuration.UI_MODE_NIGHT_MASK;
		this.densityDpi = activity.getResources().getConfiguration().densityDpi;
		this.fontScale = activity.getResources().getConfiguration().fontScale;

		final Intent shown = (savedInstanceState != null)
		                         ? savedInstanceState.getParcelable(STATE_SHOWN)
		                         : null;
		final Intent launch = activity.getIntent();
		NewWindowActivity.opened(launch); // package 8.1: the new-window launch that made it
		this.ownWindow = (savedInstanceState != null)
		                     ? savedInstanceState.getBoolean(STATE_OWN, false)
		                     : launch != null &&
		                           (launch.getFlags() & Intent.FLAG_ACTIVITY_MULTIPLE_TASK) != 0 &&
		                           !launch.getBooleanExtra(EXTRA_SESSION_WINDOW, false);
		if (shown != null)
			activity.setIntent(shown);
		else if (savedInstanceState != null && savedInstanceState.getBoolean(STATE_PAGE, false))
			activity.setIntent(pageIntent(activity, false)); // package 8.1: it showed the page
		Log.i(TAG, "window open: " + name + (shown != null ? " (recreated)" : "") +
		               (ownWindow ? ", a window of its own" : ", the session window") + ", on " +
		               Displays.where(activity) + ", desktop windowing " +
		               SessionLauncher.describeWindowing(activity) + ", task " +
		               activity.getTaskId());
		// Its sessions as tabs (package 6.1b); a recreated window takes back its own (6.2).
		SessionTabs.opened(this, (savedInstanceState != null)
		                             ? savedInstanceState.getStringArray(STATE_TABS)
		                             : null);
		this.tabStrip = new SessionTabStrip(this);
		TabDrag.install(this); // package 8.1: a tab dragged from another window lands here
		this.page = new ConnectionPage(this);

		// The switcher's button on upstream's floating toolbar (floating_toolbar.xml). The toolbar
		// already makes it draggable like its other buttons; a tap opens the switcher. Since
		// package 4.1 that toolbar is not shown (session.xml) and the session bar has the switcher.
		final View sessions = activity.findViewById(R.id.captantan_floating_toolbar_sessions);
		if (sessions != null)
		{
			sessions.setOnClickListener(v -> SessionSwitcher.open(this));
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
				sessions.setTooltipText(sessions.getContentDescription());
		}
	}

	/** How the log names the window. */
	public String getName()
	{
		return name;
	}

	public SessionActivity getActivity()
	{
		return activity;
	}

	/**
	 * The window's system-key capture (package 5.2): {@link KeyCaptureController#setCapture} for a
	 * key combination (5.3).
	 */
	public KeyCaptureController getKeyCapture()
	{
		return keyCapture;
	}

	/** The window's resize controller: its viewport, and the hooks the activity calls into. */
	public SessionResizeController getResizer()
	{
		return resizer;
	}

	/**
	 * The window's session bar (package 4.1): {@link SessionBar#reveal} for a key combination
	 * (5.3), {@link SessionBar#onWindowInsets} from the activity's insets listener.
	 */
	/** The connection statistics panel (package 7.1). */
	StatsPanel getStats()
	{
		return stats;
	}

	public SessionBar getBar()
	{
		return bar;
	}

	/** Whether the window is in its own full screen (a desktop window's, package 6.1). */
	public boolean isOwnFullScreen()
	{
		return ownFullScreen;
	}

	/** Sets the window's own full screen; the caller then applies it (SessionBar). */
	void setOwnFullScreen(boolean on)
	{
		ownFullScreen = on;
		tabStrip.update(on ? "full screen" : "full screen left");
	}

	/** The tab strip's own row (no caption bar), in pixels, for the page (package 8.1). */
	void tabStripRowChanged(int px)
	{
		if (page != null)
			page.setExtraTop(px);
	}

	/** Whether the bar's buttons are on the tab strip instead of the bar (package 6.1b). */
	boolean barInTabStrip()
	{
		return tabStrip != null && tabStrip.holdsBar();
	}

	/** The bar changed a button the tab strip copies (package 6.1b). */
	void tabStripButtonsChanged()
	{
		if (tabStrip != null)
			tabStrip.barButtonsChanged();
	}

	/** Whether the window was opened as a window of its own (package 6.1b). */
	boolean isOwnWindow()
	{
		return ownWindow;
	}

	/** The session this window shows, or null. */
	public SessionHost getHost()
	{
		return host;
	}

	/** Whether the window shows the connection list (package 8.1). */
	public boolean isPageShown()
	{
		return page != null && page.isShown();
	}

	/** The session window of an activity, or null (not a session window, or closed). */
	static SessionWindow of(android.app.Activity activity)
	{
		if (!(activity instanceof SessionActivity))
			return null;
		for (SessionWindow w : SessionTabs.getWindows())
		{
			if (w.activity == activity)
				return w;
		}
		return null;
	}

	/** Package 8.1: a launch that shows the page in the session window it reaches. No flags. */
	static Intent pageIntent(android.content.Context context, boolean search)
	{
		final Intent intent = new Intent(context, SessionActivity.class);
		intent.putExtra(EXTRA_PAGE, true);
		if (search)
			intent.putExtra(EXTRA_PAGE_SEARCH, true);
		return intent;
	}

	// ****************************************************************************
	// Launches

	/** The key under which a launch finds its live session: the link, or the connection reference. */
	static String launchKey(Intent intent)
	{
		if (intent == null)
			return null;
		final Uri data = intent.getData();
		if (data != null)
			return data.toString();
		return intent.getStringExtra(SessionActivity.PARAM_CONNECTION_REFERENCE);
	}

	/**
	 * The same key, from what a session was made of. Not from the window's intent: the bookmark of
	 * a launch is loaded off the UI thread, and the window may have been given another launch by
	 * the time it arrives.
	 */
	static String launchKey(SessionState state)
	{
		final BookmarkBase bookmark = state.getBookmark();
		if (bookmark != null)
		{
			return (bookmark.getId() >= 0)
			    ? ConnectionReference.getBookmarkReference(bookmark.getId())
			    : ConnectionReference.getHostnameReference(bookmark.getHostname());
		}
		final Uri uri = state.getOpenUri();
		return (uri != null) ? uri.toString() : null;
	}

	private static SessionHost lookup(Intent intent)
	{
		if (intent == null)
			return null;
		final SessionHost named = SessionRegistry.findByToken(intent.getStringExtra(EXTRA_SESSION));
		if (named != null)
			return named;
		return SessionRegistry.find(launchKey(intent));
	}

	/**
	 * Hook at the top of processIntent(). If the launch names a session that is live, or a
	 * connection that has a live session, this window shows that session and the launch is done
	 * (true). Otherwise (false) upstream's code goes on and makes a new connection, which ends in
	 * {@link #start}.
	 */
	public boolean attachExisting(Intent intent)
	{
		// Package 8.1: a launch that asks for the page, or for nothing (the launcher icon's
		// window, a restore of a window that showed the page): the window shows the page. Before,
		// a window opened with nothing to show closed.
		if (intent == null || intent.getBooleanExtra(EXTRA_PAGE, false) || !namesALaunch(intent))
		{
			showPage(intent != null && intent.getBooleanExtra(EXTRA_PAGE, false)
			             ? "opened for it"
			             : "opened with no session to show: " + describe(intent),
			         intent != null && intent.getBooleanExtra(EXTRA_PAGE_SEARCH, false));
			return true;
		}
		final SessionHost live = lookup(intent);
		if (live == null)
			return false;
		Log.i(TAG, "launch: " + live + " is live, shown in " + name +
		               (live.getWindow() != null ? " (was in " + live.getWindow().getName() + ")"
		                                         : ""));
		show(live);
		return true;
	}

	/**
	 * Hook in onNewIntent(): the window is reused for another launch. False if it already shows
	 * what the launch asks for, or if the launch asks for nothing (no link, connection reference or
	 * session token: the system bringing the task back). Otherwise the window lets go of its
	 * session, which goes on without it, and the caller processes the launch (true).
	 */
	public boolean leaveFor(Intent intent)
	{
		if (NewWindowActivity.misdelivered(this, intent))
		{
			// Package 8.1: a new-window launch that Android handed to this window: it is sent
			// again from a window of no session; this window keeps what it shows.
			activity.setIntent(host != null ? SessionLauncher.intentFor(activity, host)
			                                : pageIntent(activity, false));
			return false;
		}
		if (intent != null && intent.getBooleanExtra(EXTRA_PAGE, false))
		{
			// Package 8.1: the page is asked for (the switcher, a notification of a session that
			// is gone): the shown session goes on as a tab.
			showPage("a launch asked for it", intent.getBooleanExtra(EXTRA_PAGE_SEARCH, false));
			return false;
		}
		if (!namesALaunch(intent))
		{
			// The system bringing the task back with an intent of its own (seen in desktop
			// windowing on 2026-11-27): nothing is asked for, so the window keeps what it shows.
			Log.i(TAG, "launch names no session, ignored in " + name + " (keeps " +
			               (host != null ? host.toString() : "the connection list") + "): " +
			               describe(intent));
			activity.setIntent(host != null ? SessionLauncher.intentFor(activity, host)
			                                : pageIntent(activity, false));
			return false;
		}
		final SessionHost target = lookup(intent);
		if (host != null && target == host)
		{
			Log.i(TAG, "launch: " + host + " is already shown in " + name);
			activity.setIntent(SessionLauncher.intentFor(activity, host));
			return false;
		}
		final SessionWindow other = (target != null) ? target.getWindow() : null;
		if (host != null && other != null && other != this &&
		    !intent.getBooleanExtra(EXTRA_TAKE, false))
		{
			// A session is shown in at most one window, and a launch that only names a session
			// (the list, a shortcut, a notification) does not take it from the window that shows
			// it: that window comes to the front, and this one keeps what it shows.
			activity.setIntent(SessionLauncher.intentFor(activity, host));
			if (SessionLauncher.bringToFront(other, "a launch that reached " + name))
				return false;
		}
		becomeSessionWindowFor(intent);
		release("window shows another session");
		dropUnstarted();
		return true;
	}

	/**
	 * Package 6.2: a launch that the app hands to this window itself (the session window of the
	 * display a launch is for, {@link SessionLauncher#launch}), as Android hands a launch that
	 * reaches the window's task: through the activity's onNewIntent().
	 */
	void deliver(Intent intent)
	{
		if (destroyed || activity.isFinishing())
			return;
		Log.i(TAG, "launch handed to " + name + " (" + Displays.of(activity) + "): " +
		               describe(intent));
		ports.relaunch(intent);
	}

	/**
	 * Package 6.2 (from the 6.1b review): a plain launch (not a new window) that reaches a window
	 * of its own while its display has no session window makes it the session window of that
	 * display: it collects the tabs of such launches, so it keeps the app's session window bounds
	 * from now on, not its connection's.
	 */
	private void becomeSessionWindowFor(Intent intent)
	{
		if (!ownWindow || intent == null ||
		    ((intent.getFlags() & Intent.FLAG_ACTIVITY_MULTIPLE_TASK) != 0 &&
		     !intent.getBooleanExtra(EXTRA_SESSION_WINDOW, false)))
			return;
		final int display = Displays.idOf(activity);
		for (SessionWindow w : SessionTabs.getWindows())
		{
			if (w != this && !w.isOwnWindow() && Displays.idOf(w.getActivity()) == display)
			{
				Log.i(TAG, "window role: " + name + " stays a window of its own (a plain launch " +
				               "reached it while " + w.getName() + " is the session window of " +
				               Displays.of(activity) + ")");
				return;
			}
		}
		ownWindow = false;
		Log.i(TAG, "window role: " + name + " is the session window of " + Displays.of(activity) +
		               " now (a plain launch reached it and the display has no session window)");
	}

	/**
	 * Whether a launch asks for something that upstream's processIntent() would act on: a link, a
	 * connection reference, a session token, or upstream's instance number.
	 */
	private static boolean namesALaunch(Intent intent)
	{
		return intent != null &&
		    (intent.getData() != null ||
		     intent.hasExtra(SessionActivity.PARAM_CONNECTION_REFERENCE) ||
		     intent.hasExtra(EXTRA_SESSION) || intent.hasExtra(SessionActivity.PARAM_INSTANCE));
	}

	/** An intent for the log: what it is and who sent it, no values (a link can hold a password). */
	private String describe(Intent intent)
	{
		if (intent == null)
			return "no intent";
		final Bundle extras = intent.getExtras();
		final android.content.ComponentName component = intent.getComponent();
		final Uri referrer = activity.getReferrer();
		return "action " + intent.getAction() + ", categories " + intent.getCategories() +
		    ", flags 0x" + Integer.toHexString(intent.getFlags()) + ", component " +
		    (component != null ? component.getShortClassName() : null) + ", extras " +
		    (extras != null ? extras.keySet() : "none") + ", from " +
		    (referrer != null ? referrer.getHost() : "unknown");
	}

	/**
	 * Hook that replaces the body of connectWithTitle(): upstream has created the native instance
	 * and its SessionState for a new connection; make it a session of the process, show it here and
	 * start connecting.
	 */
	public void start(SessionState state, String progressTitle)
	{
		if (state == null)
			return;

		final String key = launchKey(state);

		// The bookmark of a launch is loaded off the UI thread (and a permission question can sit
		// in between). By the time upstream's code gets here the window may have been closed (Back
		// on the still empty window, or destroyed) or given another launch (onNewIntent). Such a
		// late arrival must not become a session: nobody is asking for it any more.
		final String asked = launchKey(activity.getIntent());
		final String stale =
		    destroyed ? "its window was closed"
		              : activity.isFinishing() ? "its window is closing"
		              : (asked == null && activity.getIntent() != null &&
		                 activity.getIntent().getBooleanExtra(EXTRA_PAGE, false))
		                  ? "its window shows the connection list again" // package 8.1
		                                       : (asked != null && !asked.equals(key))
		                                             ? "its window was given another launch"
		                                             : null;
		if (stale != null)
		{
			Log.i(TAG, "launch dropped before it connected, in " + name + ": " + stale);
			// upstream's connect() has already put it into the activity's session field
			ports.setSession(host != null ? host.getState() : null);
			SessionRegistry.free(state);
			return;
		}

		final SessionHost live = SessionRegistry.find(key);
		if (live != null)
		{
			// Two launches of one connection raced (a double tap while the bookmark was loading):
			// one session, not two.
			Log.i(TAG, "launch: " + live + " is already live, not connecting again");
			if (live.getState() != state)
				SessionRegistry.free(state);
			show(live);
			return;
		}

		final SessionHost created = SessionRegistry.start(state, titleOf(state, progressTitle), key);
		show(created);
		// At the size the session view really gets: a desktop window's caption bar inset arrives
		// after its first layout (package 6.1), and a permission question may have come between.
		resizer.connectWhenSized(created, created::connect);
	}

	private static String titleOf(SessionState state, String fallback)
	{
		final BookmarkBase bookmark = state.getBookmark();
		if (bookmark != null)
		{
			if (!bookmark.getLabel().isEmpty())
				return bookmark.getLabel();
			if (!bookmark.getHostname().isEmpty())
				return bookmark.getHostname();
		}
		// A link's authority can carry a user name; the host alone names the session.
		final Uri uri = state.getOpenUri();
		if (uri != null && uri.getHost() != null)
			return uri.getHost();
		return (fallback != null) ? fallback : "";
	}

	// ****************************************************************************
	// Attach and detach

	/**
	 * Switch (package 2.2, the session switcher): this window shows {@code target} from now on,
	 * without a reconnect; the session it showed goes on in no window. If another window shows the
	 * target, that window comes to the front instead and this one is left as it is.
	 */
	public void switchTo(SessionHost target, String askedFrom)
	{
		if (destroyed || target == null || !target.isLive() || target == host)
			return;
		final SessionWindow other = target.getWindow();
		if (other != null && other != this)
		{
			if (SessionLauncher.bringToFront(other, name + " (" + askedFrom + ")"))
				return;
		}
		Log.i(TAG, "switch: " + name + " " + (host != null ? host.toString() : "(no session)") +
		               " -> " + target + " (" + askedFrom + ", no reconnect)");
		show(target);
	}

	/**
	 * Shows a live session in this window (attach). The window lets go of the session it showed;
	 * the window that showed the target lets go of it and closes. This is also "switch" for the
	 * session switcher (package 2.2).
	 */
	public void show(SessionHost target)
	{
		if (destroyed || target == null || !target.isLive())
			return;
		if (host == target)
		{
			ports.setSession(target.getState());
			return;
		}

		release("window shows another session");
		// Package 8.1: the page goes; the session takes the tab.
		final boolean fromPage = hidePage(target);

		host = target;
		// It is this window's tab from now on (package 6.1b); before attach(), so that a window
		// that showed it and lets go of it knows it is no longer its tab.
		SessionTabs.take(target, this, "shown");
		ports.setSession(target.getState());
		// The window's intent names what it shows (see the class comment).
		activity.setIntent(SessionLauncher.intentFor(activity, target));
		// And its task is labelled with it (package 6.1).
		titleChanged();

		// Before attach(): attaching shows the session's open questions (certificate, login) in
		// this window at once, and a dialog shown later lies on top of one shown earlier. The
		// progress dialog is modal and cannot be dismissed, so it has to be the one underneath.
		final boolean connected = (target.getPhase() == SessionHost.Phase.CONNECTED);
		if (!connected)
			dialogs.showProgress(target.getTitle(), () -> target.disconnect("connecting cancelled"));

		target.attach(this);
		target.setPainting(started);
		// The bar takes the mode, edge and opacity of the session it now shows.
		bar.onShown(target);
		// And its touch mode (package 4.3).
		touchModes.onShown(target);
		// And what a stylus is to it (pen input).
		pen.onShown(target);
		// And whether system keys are captured for it (package 5.2).
		keyCapture.onShown(target);

		if (connected)
			bind();

		SessionRegistry.focusedSessionChanged(this);
		tabStrip.update("shown");
		// The statistics follow the shown session (package 7.1).
		stats.onShownChanged("shown");
		if (fromPage)
			Log.i(TAG, "page: " + name + "'s tab becomes " + target + " (" +
			               (connected ? "connected, no reconnect" : "connecting") + ")");
	}

	// ****************************************************************************
	// The page (package 8.1)

	/**
	 * The window shows the connection list: the session it shows, if any, goes on as its tab
	 * (Back, "+", the switcher's links), and nothing of the window reaches a session any more.
	 */
	void showPage(String why, boolean search)
	{
		if (destroyed || activity.isFinishing())
			return;
		final SessionHost was = host;
		if (was != null)
		{
			beforePage = was;
			release("the connection list is shown (" + why + ")");
		}
		// A connection still loading for this window is not wanted any more.
		dropUnstarted();
		stats.close("the connection list");
		// Keyboard focus to the page: nothing is typed into the session view behind it.
		sessionView.clearFocus();
		sessionView.setFocusable(false);
		page.show(why, search);
		activity.setIntent(pageIntent(activity, false));
		// The page is a normal screen: the system bars show (FullScreen asks isPageShown).
		activity.hideSystemBars();
		ViewCompat.requestApplyInsets(activity.getWindow().getDecorView());
		tabStrip.update("the connection list");
		SessionRegistry.focusedSessionChanged(this);
		SessionRegistry.changed(); // the switcher and other pages say where sessions are
	}

	/** The page goes because {@code target} takes the window. True if it was shown. */
	private boolean hidePage(SessionHost target)
	{
		if (!page.isShown())
			return false;
		page.hide(target + " takes the window");
		sessionView.setFocusable(true);
		sessionView.setFocusableInTouchMode(true);
		sessionView.requestFocus();
		// The system bars go again as the settings say; a connect waits for those insets.
		resizer.expectInsets("the connection list closed",
		                     FullScreen.hideStatusBar(activity, this) ||
		                         FullScreen.hideNavigationBar(activity, this));
		activity.hideSystemBars();
		ViewCompat.requestApplyInsets(activity.getWindow().getDecorView());
		return true;
	}

	/**
	 * A connection chosen on the page (a tap, Enter in the search, the row menu's Connect): it
	 * opens in this window, or where "Open new connections" says ({@link
	 * SessionLauncher#launchFromPage}).
	 */
	void openFromPage(String connectionReference)
	{
		if (destroyed || !page.isShown())
			return;
		SessionLauncher.launchFromPage(this, connectionReference, null);
	}

	/**
	 * Package 8.1: the page was used to open a connection in another window (the setting "In a
	 * new window"): the window goes back to the tab it showed, or closes if the page was all it had.
	 */
	void pageOpenedElsewhere()
	{
		if (destroyed || !page.isShown())
			return;
		closePage("its connection opened in another window");
	}

	/**
	 * The page closes (Back on it in a desktop window, its tab's ×, a connection opened from it in
	 * another window): the window shows the tab it showed before, else another of its tabs; with
	 * none the window closes.
	 */
	void closePage(String why)
	{
		if (destroyed || !page.isShown())
			return;
		final java.util.List<SessionHost> tabs = SessionTabs.tabsOf(this);
		final SessionHost back = (beforePage != null && tabs.contains(beforePage))
		                             ? beforePage
		                             : (tabs.isEmpty() ? null : tabs.get(tabs.size() - 1));
		if (back != null)
		{
			Log.i(TAG, "page: " + name + " closes the connection list (" + why + "), back to " +
			               back);
			switchTo(back, "the connection list closed");
			return;
		}
		closeWindow(why);
	}

	/** Package 8.1: the window closes from its page (with nothing to show, or after Back). */
	private void closeWindow(String why)
	{
		Log.i(TAG, "page: " + name + " closes the connection list (" + why + "): the window " +
		               "closes, " + SessionRegistry.getSessions().size() + " session(s) live");
		activity.finish();
	}

	/**
	 * Back in a session (package 8.1): the window shows the connection list, and the session goes
	 * on as its tab, without a question (before, Back asked "Leave running" or "Disconnect"). A
	 * session that redirects the microphone or the camera says so: they stay on.
	 */
	public void leave()
	{
		final SessionHost was = host;
		if (was == null)
			return;
		Log.i(TAG, "Back: " + name + " " + was + " -> the connection list (" + was +
		               " keeps running" + (was.redirectsMicrophoneOrCamera()
		                                       ? ", with its microphone or camera on)"
		                                       : ")"));
		showPage("Back from " + was, false);
		if (was.redirectsMicrophoneOrCamera())
			toast(activity.getText(R.string.captantan_back_capture_note));
	}

	/** Package 8.1: the other open session windows, the one used last first (the tab menu). */
	java.util.List<SessionWindow> otherWindows()
	{
		final java.util.List<SessionWindow> all = SessionTabs.getWindows();
		final java.util.List<SessionWindow> out = new java.util.ArrayList<>();
		for (int i = all.size() - 1; i >= 0; i--)
		{
			final SessionWindow w = all.get(i);
			if (w != this && !w.destroyed && !w.activity.isFinishing())
				out.add(w);
		}
		return out;
	}

	/** Package 8.1: how the tab menu names this window: what it shows. */
	String describeForMenu()
	{
		if (host != null)
			return host.getTitle();
		final java.util.List<SessionHost> tabs = SessionTabs.tabsOf(this);
		return tabs.isEmpty() ? activity.getString(R.string.captantan_tab_page)
		                      : tabs.get(tabs.size() - 1).getTitle();
	}

	/**
	 * Package 8.1 (the owner's review): one of this window's tabs moves to {@code to}, which shows
	 * it and comes to the front. If this window showed it, it shows its next tab, or closes if it
	 * was its only one (as for the eject).
	 */
	/** Package 8.1 (TabDrag): whether this window's tab strip is at {@code x, y} (window px). */
	boolean tabStripUnder(int x, int y)
	{
		return tabStrip != null && tabStrip.isUnder(x, y);
	}

	void moveTab(SessionHost tab, SessionWindow to, String askedFrom)
	{
		if (destroyed || to == null || to == this || to.destroyed || tab == null ||
		    !tab.isLive() || tab.isEnding())
			return;
		Log.i(TAG, "move: " + tab + " from " + name + " to " + to.getName() + " (" + askedFrom +
		               "; " + Displays.of(activity) + " -> " + Displays.of(to.activity) + ")");
		to.show(tab);
		SessionLauncher.bringToFront(to, name + " (a tab moved there)");
	}

	/**
	 * The session is being shown in another window. The window closes; in a desktop window with
	 * other tabs it shows the next one instead (package 6.1b: the eject).
	 */
	void lose(String reason)
	{
		final SessionHost was = host;
		// The session goes with its own bounds; this window's are not its any more.
		release(reason, false);
		if (destroyed)
			return;
		if (showNextTab(was, reason))
			return;
		activity.finish();
	}

	/**
	 * Package 6.1b: a desktop window whose shown session left it (ejected, ended) shows its next
	 * tab, as a browser does, instead of closing. False if it has none, or is not a desktop
	 * window (then it closes, as before).
	 */
	private boolean showNextTab(SessionHost gone, String why)
	{
		if (destroyed || activity.isFinishing() || !SessionLauncher.isDesktopWindowing(activity))
			return false;
		final SessionHost next = SessionTabs.neighbour(this, gone);
		if (next == null)
			return false;
		Log.i(TAG, "tabs: " + name + " shows its tab " + next + " (" + gone + ": " + why +
		               "; not closing)");
		// Posted: this runs inside another window's attach or the session's last callback.
		sessionView.post(() -> {
			if (destroyed || host != null)
				return;
			if (next.isLive() && !next.isEnding())
				show(next);
			else if (!showNextTab(next, "gone too"))
				showPage(next + " is gone too", false); // package 8.1: was finish()
		});
		return true;
	}

	/** Detach: the window shows no session afterwards. The session is not touched. */
	private void release(String reason)
	{
		release(reason, true);
	}

	private void release(String reason, boolean rememberBounds)
	{
		final SessionHost was = host;
		if (was == null)
			return;
		// Its connection's next window opens where this one is now (package 6.1): a window of
		// its own only (6.1b); the session window's bounds are the app's (onStop).
		if (!destroyed && rememberBounds && ownWindow)
			WindowBounds.remember(activity, was, name, reason);
		unbind(true);
		host = null;
		bar.onReleased();
		touchModes.onReleased();
		ports.setSession(null);
		was.detach(this, reason);
		titleChanged();
	}

	// ****************************************************************************
	// The window's title (package 6.1)

	/**
	 * The task's label follows the session the window shows, so the caption bar, the taskbar and
	 * Recents tell the windows apart; with no session it is the app's name again. Posted, so that
	 * a switch (a release and a show in one go) sets it once.
	 */
	private void titleChanged()
	{
		if (destroyed || titlePending)
			return;
		titlePending = true;
		sessionView.post(applyTitle);
	}

	private void applyTitle()
	{
		titlePending = false;
		if (destroyed || activity.isFinishing())
			return;
		final String label =
		    (host != null && !host.getTitle().isEmpty()) ? host.getTitle() : null;
		if (java.util.Objects.equals(label, title))
			return;
		title = label;
		final ActivityManager.TaskDescription description =
		    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
		        ? new ActivityManager.TaskDescription.Builder().setLabel(label).build()
		        : new ActivityManager.TaskDescription(label);
		activity.setTaskDescription(description);
		Log.i(TAG, "window title: " + name + " " +
		               (label != null ? "\"" + label + "\" (" + host + ")"
		                              : "the app's name (no session)") +
		               ", task " + activity.getTaskId());
	}

	/**
	 * A native instance that upstream created for this window but that never became a session (the
	 * window was reused or closed while the permission question was open) is freed here; nothing
	 * else knows it.
	 */
	private void dropUnstarted()
	{
		final SessionState state = ports.getSession();
		if (host != null || state == null)
			return;
		ports.setSession(null);
		Log.i(TAG, "launch dropped before it connected, in " + name);
		SessionRegistry.free(state);
	}

	/** Attached and connected: put the surface into the view and give the instance the input. */
	private void bind()
	{
		bound = true;
		ports.connected();
		host.replayPointer(activity);
		trackpad.onBound(host);
		touchscreen.onBound(host);
		sessionView.invalidate();
		// The session is resized to this window's viewport if it differs (package 3.2).
		resizer.onBound(host);
		// System keys go to it while the window has focus (package 5.2).
		keyCapture.onBound(host);
	}

	/**
	 * Takes the session out of the view and cuts this window's input off from its instance. After
	 * this nothing in the window holds the native instance, which is what allows a session that
	 * has ended to be freed.
	 *
	 * @param sessionGoesOn false when the session has ended (nothing more is sent to it)
	 */
	private void unbind(boolean sessionGoesOn)
	{
		dialogs.dismissProgress();
		if (backDialog != null)
		{
			backDialog.dismiss();
			backDialog = null;
		}
		if (!bound)
			return;
		bound = false;
		resizer.onUnbound();
		// Android's shortcuts are Android's again before the window lets go (package 5.2).
		keyCapture.onUnbound(sessionGoesOn ? "session released" : "session ended");

		if (sessionGoesOn)
		{
			// While the session can still be told: release what a physical keyboard holds down on
			// it (captantan/PhysicalKeyboard; usually done already, when the window lost focus)
			// and the modifiers toggled on the key bar. Nothing may stay down on a session that
			// this window no longer shows.
			input.releasePhysicalKeys("the window let go of the session");
			if (!destroyed)
				input.hideKeyboards();
		}
		// Also makes PhysicalKeyboard forget its keys: from here on it has nothing it could send
		// to this instance, which may be freed once its session has ended.
		// A pen the session was told about leaves it while the session can still be told (pen
		// input). Before the trackpad forgets the session's handle.
		pen.onUnbound(sessionGoesOn);
		// No finger stays down on the session either (package 8.4).
		touchscreen.onUnbound(sessionGoesOn);
		// A button the trackpad holds is released while the session can still be told (4.3).
		trackpad.onUnbound(sessionGoesOn);
		input.cancelPendingEvents();
		input.attachSession(0, null);

		// Upstream's own clearing of the remote-app overlays.
		activity.OnRailSessionEnd();
		sessionView.setDefaultCursor();
		touchPointerView.setRemoteCursor(null, 0, 0, 0, 0);

		// The view must not go on drawing a session that this window no longer shows.
		sessionView.onSurfaceChange(blankSurface());
		scrollView.requestLayout();
		sessionView.invalidate();

		activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
	}

	/** SessionView has no "no surface"; a one-pixel one stands in. */
	private SessionState blankSurface()
	{
		if (blank == null)
		{
			blank = new SessionState(0L, (Uri)null);
			blank.setSurface(
			    new BitmapDrawable(activity.getResources(),
			                       Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)));
		}
		return blank;
	}

	// ****************************************************************************
	// From the session (SessionHost), on the UI thread

	/** The session connected, or connected again after a drop. */
	void onSessionConnected(SessionHost from)
	{
		if (from == host)
			bind();
	}

	/** The session has a new bitmap (the remote desktop changed size). */
	void onSurfaceChanged(SessionHost from)
	{
		if (from != host || !bound)
			return;
		input.setBitmap(from.getBitmap());
		sessionView.onSurfaceChange(from.getState());
		resizer.onSurfaceChanged(from);
		trackpad.onSurfaceChanged();
		scrollView.requestLayout();
		sessionView.invalidate();
	}

	/** Part of the frame changed. */
	void onFrame(SessionHost from, Rect area)
	{
		if (from != host || !bound)
			return;
		sessionView.addInvalidRegion(area);
		sessionView.invalidateRegion();
	}

	/** The server set another pointer shape: the trackpad draws it (package 4.3). */
	void onPointerChanged(SessionHost from)
	{
		if (!destroyed)
			trackpad.onPointerChanged(from);
	}

	/** Pointer, clipboard, remote-app and "reconnecting" callbacks: upstream's handling of them. */
	void forward(Consumer<LibFreeRDP.UIEventListener> callback)
	{
		if (!destroyed)
			callback.accept(activity);
	}

	void toast(CharSequence text)
	{
		Toast.makeText(activity.getApplicationContext(), text, Toast.LENGTH_LONG).show();
	}

	/** The session is over. Upstream's reaction closes the window. */
	void onSessionEnded(SessionHost from, boolean failed, boolean quiet)
	{
		if (from != host)
			return;
		// What upstream's handlers would say (onSessionFailed's toast), without closing the
		// window: a desktop window with other tabs shows the next one (package 6.1b), any other
		// window the connection list (package 8.1; before, it closed).
		if (failed && !quiet)
			toast(activity.getText(R.string.error_connection_failure));
		unbind(false);
		host = null;
		bar.onReleased();
		touchModes.onReleased();
		ports.setSession(null);
		from.detach(this, "session ended");
		titleChanged();
		stats.onShownChanged("session ended");
		final String why = failed ? "its session failed or was ended" : "its session ended";
		if (SessionLauncher.isDesktopWindowing(activity) &&
		    SessionTabs.neighbour(this, from) != null)
		{
			showNextTab(from, why);
			return;
		}
		// Posted: this runs inside the session's last callback.
		sessionView.post(() -> {
			if (!destroyed && host == null && !page.isShown())
				showPage(from + ": " + why, false);
		});
	}

	/**
	 * Package 8.3: a message at the bottom of this window (a snackbar). A window nobody sees
	 * (minimised) shows it when it is next visible; a later message replaces one not shown yet.
	 */
	void say(CharSequence text, String why)
	{
		if (destroyed || activity.isFinishing())
			return;
		if (!started)
		{
			Log.i(TAG, "say: " + name + " is not visible; its message waits (" + why + ")");
			toSay = text;
			return;
		}
		Log.i(TAG, "say: " + name + " shows a message (" + why + ")");
		final View root = activity.findViewById(android.R.id.content);
		if (root != null)
			Snackbar.make(root, text, Snackbar.LENGTH_LONG).show();
	}

	/**
	 * Hook at the top of upstream's closeSessionActivity(), which closed the window when a launch
	 * could not be opened (a shortcut or a list row of a connection that was deleted, a reference
	 * it does not know). Package 8.3: the window stays and shows the connection list with a
	 * message (true); since 8.1 a window does not close because it has nothing to show, and closing
	 * the last one raised "Close all sessions?". False (upstream closes the window) only for a window
	 * that closes anyway.
	 */
	public boolean launchNotOpened()
	{
		if (destroyed || activity.isFinishing())
			return false;
		final Intent intent = activity.getIntent();
		final String ref = (intent != null)
		                       ? intent.getStringExtra(SessionActivity.PARAM_CONNECTION_REFERENCE)
		                       : null;
		final boolean gone = ref != null && ConnectionReference.isBookmarkReference(ref);
		Log.i(TAG, "launch: " + describe(intent) + " not opened in " + name + " (" +
		               (gone ? "its connection no longer exists" : "nothing it can open") +
		               "): " + (host != null ? "it keeps " + host : "the connection list"));
		if (host == null)
			showPage(gone ? "its connection no longer exists" : "a launch it could not open",
			         false);
		else
			activity.setIntent(SessionLauncher.intentFor(activity, host));
		say(activity.getString(gone ? R.string.captantan_launch_gone
		                            : R.string.captantan_launch_not_opened),
		    "a launch not opened");
		return true;
	}

	// ****************************************************************************
	// From the activity

	/** Hook in onStart(). */
	public void onStart()
	{
		started = true;
		resizer.onStart();
		keyCapture.onStart();
		stats.onStart();
		page.onStart();
		if (toSay != null)
		{
			final CharSequence text = toSay;
			toSay = null;
			say(text, "the window is visible again");
		}
		if (host != null)
		{
			host.setPainting(true);
			// The bitmap was kept current while the window was stopped; show it.
			sessionView.invalidate();
		}
	}

	/** Hook in onStop(): a window nobody sees paints nothing. */
	public void onStop()
	{
		started = false;
		// Closed, minimised or hidden: its connection's next window opens here (package 6.1), or,
		// for the session window, the next session window (6.1b).
		if (ownWindow)
			WindowBounds.remember(activity, host, name, "window stopped");
		else
			WindowBounds.rememberTabWindow(activity, name, "window stopped");
		resizer.onStop();
		keyCapture.onStop();
		// Package 8.4: a window nobody sees keeps no finger down on its session.
		touchscreen.cancel("the window was hidden");
		stats.onStop();
		page.onStop();
		if (host != null)
			host.setPainting(false);
	}

	/**
	 * Hook in onSaveInstanceState(): remembers the session the window shows, so that a recreated
	 * window shows it again (or connects it again, if the process has died in between).
	 */
	public void onSaveInstanceState(Bundle outState)
	{
		if (host != null && host.isLive())
			outState.putParcelable(STATE_SHOWN, SessionLauncher.intentFor(activity, host));
		outState.putBoolean(STATE_OWN, ownWindow);
		outState.putBoolean(STATE_PAGE, host == null && page.isShown()); // package 8.1
		// Package 6.2: the tabs, for a window that replaces this one (SessionTabs.closed).
		final java.util.List<SessionHost> tabs = SessionTabs.tabsOf(this);
		final String[] tokens = new String[tabs.size()];
		for (int i = 0; i < tokens.length; i++)
			tokens[i] = tabs.get(i).getToken();
		outState.putStringArray(STATE_TABS, tokens);
	}

	/**
	 * Hook in onConfigurationChanged(), in place of upstream's resize for "Fit screen" (package
	 * 3.2). The activity handles every change that comes with a new window size, display, density,
	 * font scale or night mode itself (configChanges in the manifest), so it is not recreated
	 * during a session. A change of window size resizes the session through the layout pass that
	 * follows ({@link SessionResizeController}); here it is logged. A change between light and dark
	 * makes the views that took their colours when they were built take them again.
	 */
	public void onConfigurationChanged(Configuration newConfig)
	{
		resizer.onConfigurationChanged(newConfig);
		if (!destroyed && (newConfig.densityDpi != densityDpi || newConfig.fontScale != fontScale))
		{
			final String what = densityDpi + " -> " + newConfig.densityDpi + " dpi, font scale " +
			                    fontScale + " -> " + newConfig.fontScale;
			densityDpi = newConfig.densityDpi;
			fontScale = newConfig.fontScale;
			onDensityChanged(what);
		}
		tabStrip.onConfigurationChanged();
		final int nightNow = newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK;
		if (nightNow != night && !destroyed)
		{
			night = nightNow;
			onUiModeChanged();
		}
	}

	/**
	 * Package 6.2: the window moved to a display of another density (or the font scale changed,
	 * which a move between displays also does). The window is not recreated (configChanges), so the
	 * views that took their sizes in pixels when they were built would keep the old display's
	 * sizes: they are built again. The tab strip is made anew; the session bar, the key bar, the
	 * touch pointer and the statistics panel are inflated again; the touchpad's distances follow.
	 */
	private void onDensityChanged(String what)
	{
		final int at = tabStrip.discard();
		tabStrip = new SessionTabStrip(this, at);
		final View keyboard = activity.findViewById(R.id.extended_keyboard);
		if (keyboard instanceof ExtendedKeyboardView)
			((ExtendedKeyboardView)keyboard).rebuild(); // captantan fork method
		touchPointerView.rebuild();                    // captantan fork method
		bar.rebuild();
		tabStrip.barButtonsChanged(); // the bar was inflated again
		stats.rebuild();
		trackpad.densityChanged();
		page.rebuild("density changed");
		if (host != null && bound)
			host.replayPointer(activity);
		Log.i(TAG, "density changed in " + name + " (" + what + ", " + Displays.of(activity) +
		               "): tab strip made anew; session bar, key bar, touch pointer, statistics " +
		               "and touchpad sizes rebuilt");
	}

	/**
	 * Light or dark changed without a recreation. Dialogs and sheets made from now on take the
	 * theme as it is; the views that exist are made to take it too: the theme is applied again
	 * with the new configuration, and the key bar and the touch pointer, which read their colours
	 * once when built, are built again (upstream classes, one marked method each).
	 */
	private void onUiModeChanged()
	{
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
			activity.getTheme().rebase();
		final View keyboard = activity.findViewById(R.id.extended_keyboard);
		if (keyboard instanceof ExtendedKeyboardView)
			((ExtendedKeyboardView)keyboard).rebuild(); // captantan fork method
		touchPointerView.rebuild();                    // captantan fork method
		bar.rebuild();
		tabStrip.rebuild();
		stats.rebuild();
		page.rebuild("ui mode changed");
		if (host != null && bound)
			host.replayPointer(activity);
		Log.i(TAG, "ui mode changed in " + name + ": key bar, touch pointer and session bar rebuilt");
	}

	/** Hook in onWindowFocusChanged(). */
	public void onFocusChanged(boolean hasFocus)
	{
		if (destroyed)
			return;
		SessionRegistry.setFocus(this, hasFocus);
		if (hasFocus)
			SessionTabs.focused(this);
		keyCapture.onFocusChanged(hasFocus);
	}

	/**
	 * Hook in handleBackPressed(), after upstream's own uses of Back (hide the keyboards, Alt+F4).
	 * An open statistics panel is closed first (package 7.1, {@link StatsPanel}). In full screen
	 * Back then leaves full screen ({@link SessionBar#leaveFullScreen}). Back never
	 * ends a session by itself: it asks whether to leave it running and go to the connection list,
	 * or to disconnect it. Always true (handled).
	 */
	public boolean onBack()
	{
		final SessionHost shownNow = host;
		if (shownNow == null)
		{
			// Package 8.1: the page. An open search closes first; then in a desktop window with
			// tabs the page closes (back to a tab). Else the window closes: if sessions would go
			// on, it asks first (ClosePrompts); if not, as upstream's list did, it asks only if
			// upstream's "ask on exit" setting is on.
			if (page.onBack())
				return true;
			if (!page.isShown())
			{
				activity.finish(); // a window still opening
				return true;
			}
			if (SessionLauncher.isDesktopWindowing(activity) &&
			    !SessionTabs.tabsOf(this).isEmpty())
			{
				closePage("Back");
				return true;
			}
			if (backDialog != null && backDialog.isShowing())
				return true;
			if (ClosePrompts.askBeforeClosing(this, () -> closeWindow("Back")))
				return true;
			if (com.freerdp.freerdpcore.presentation.ApplicationSettingsActivity.getAskOnExit(
			        activity))
			{
				backDialog = new MaterialAlertDialogBuilder(activity)
				                 .setTitle(R.string.dlg_title_exit)
				                 .setMessage(R.string.dlg_msg_exit)
				                 .setPositiveButton(R.string.yes, (d, w) -> closeWindow("Back"))
				                 .setNegativeButton(R.string.no, null)
				                 .create();
				backDialog.show();
				return true;
			}
			closeWindow("Back");
			return true;
		}
		// An open statistics panel closes first (package 7.1).
		if (stats.close("Back"))
			return true;
		if (bar.leaveFullScreen("Back"))
			return true;
		// Package 8.1: no question; the session goes on as a tab, the page shows.
		leave();
		return true;
	}

	/**
	 * Hook in onDestroy(): closing a window lets go of its session and does not end it. Only
	 * {@link SessionHost#disconnect}, the server or a failure ends a session.
	 */
	public void onDestroy()
	{
		if (destroyed)
			return;
		destroyed = true;
		SessionSwitcher.closeFor(activity);
		ClosePrompts.windowClosing(this);
		TabDrag.uninstall(this);
		release("window closed");
		// Its other tabs go to the session window used last (package 6.1b), on the same display
		// first; a window the system recreates keeps them for its successor (6.2).
		SessionTabs.closed(this, activity.isFinishing());
		tabStrip.onDestroy();
		stats.onDestroy();
		page.onDestroy();
		keyCapture.onDestroy();
		resizer.onDestroy();
		bar.onDestroy();
		dropUnstarted();
		SessionRegistry.setFocus(this, false);
		Log.i(TAG, "window closed: " + name + " (" + Displays.of(activity) + ", finishing " +
		               activity.isFinishing() + ", changing configurations " +
		               activity.isChangingConfigurations() + ")");
	}
}
