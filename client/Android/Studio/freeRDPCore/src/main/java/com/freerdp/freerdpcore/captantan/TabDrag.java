/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: dragging a session tab to another window, or out to a window of its own
 * (roadmap 8.1).
 */

package com.freerdp.freerdpcore.captantan;

import android.content.ClipData;
import android.content.ClipDescription;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.Log;
import android.view.DragEvent;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.android.material.color.MaterialColors;

import java.util.List;

/**
 * Dragging a session tab between desktop windows, as a browser's tabs (package 8.1, the owner's
 * wish after the fourth test build). A tab of the strip ({@link SessionTabStrip}) pressed and
 * moved further than the touch slop is picked up (Android's drag and drop, its picture under the
 * finger or pointer); where it is let go:
 * <ul>
 * <li><b>on another session window</b> (anywhere in it): the session moves there, as the tab
 * menu's "Move to window" ({@link SessionWindow#moveTab}); that window is outlined while the tab
 * is over it;</li>
 * <li><b>on its own window, off the tab strip</b>, or <b>where no window of the app is</b> (the
 * desktop, another app): the session opens in a new window, as "Open in new window"
 * ({@link SessionLauncher#openInNewWindow}); for a window's only tab nothing happens (it would
 * only move the window). Package 8.3 (the owner's choice): let go in its own window, the new
 * window's top left corner is where the tab was let go ({@link WindowBounds#forLaunchAt}); where no
 * window of the app is, Android gives no position, and it opens at its connection's bounds;</li>
 * <li><b>on its own tab strip</b>: nothing happens.</li>
 * </ul>
 * A text field of a session window (the page's search) would take the drag itself, as an empty
 * insert, and the tab would stay (8.1's runs). Package 8.3: when a tab is picked up, every text
 * field of the session windows passes a tab's drag on to its window ({@link #guardTextFields});
 * any other drag reaches the field as before. A tab's drag is told by {@link #current} and the
 * clip's type, never by {@code DragEvent.getLocalState()}: Android gives the local state only to
 * the window that started the drag (null in every other window), so it cannot tell a tab let go
 * on another window's field.
 * The drag crosses only the app's own windows ({@code DRAG_FLAG_GLOBAL_SAME_APPLICATION}, API 35;
 * {@code DRAG_FLAG_GLOBAL} before it) and carries no text: what is dragged is kept here, since
 * every window is in this process. The tab menu stays on a touch screen's long press (a move
 * before it is a drag) and on a right click; a touchpad's or mouse's long press opens nothing,
 * so a slow drag with one finger on the touchpad still picks the tab up. UI thread.
 *
 * <p>Log (tag {@code captantan.session}, INFO): {@code drag: ...}, and {@code move: ...} from the
 * window.
 */
final class TabDrag
{
	private static final String TAG = SessionRegistry.TAG;
	/**
	 * The drag's only type: no other app's window is offered anything (and a session window's
	 * text fields hand it to their window, {@link #guardTextFields}).
	 */
	static final String MIME = "application/vnd.dev.captantan.session-tab";
	private static final int OUTLINE_DP = 3;

	/** A tab being dragged. */
	private static final class Dragged
	{
		final SessionWindow from;
		final SessionHost host;
		boolean done;

		Dragged(SessionWindow from, SessionHost host)
		{
			this.from = from;
			this.host = host;
		}
	}

	private static Dragged current;
	/** The window outlined while a tab is over it, and its outline. */
	private static SessionWindow outlined;
	private static GradientDrawable outline;

	private TabDrag()
	{
	}

	// ****************************************************************************
	// Picking a tab up

	/** One per tab view: picks the tab up when a press on it moves. */
	static final class Starter
	{
		private final SessionWindow window;
		private final View view;
		private final SessionHost host;
		private final int slop;
		private float downX, downY;
		private boolean armed;
		/** The press is a touchpad's or a mouse's, and it was held past the long press. */
		private boolean pointer, heldLong;

		Starter(SessionWindow window, View view, SessionHost host)
		{
			this.window = window;
			this.view = view;
			this.host = host;
			this.slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
		}

		/**
		 * From the tab's long press: true if it is a touchpad's or a mouse's press, which opens no
		 * menu (their menu is the right click), as a browser's tabs. A one-finger press on the
		 * touchpad moves little at first, so its long press came before the drag and opened the
		 * menu (the owner, fifth test build: the drag needed a second finger). The press goes
		 * on: a move picks the tab up, a release is the click.
		 */
		boolean longPressIsPointer()
		{
			if (!pointer)
				return false;
			heldLong = true;
			return true;
		}

		/** From the tab's touch listener: true once the tab was picked up (the touch is used). */
		boolean onTouch(MotionEvent ev)
		{
			switch (ev.getActionMasked())
			{
				case MotionEvent.ACTION_DOWN:
					downX = ev.getRawX();
					downY = ev.getRawY();
					pointer = ev.isFromSource(InputDevice.SOURCE_MOUSE);
					heldLong = false;
					// Its long press is no menu: no buzz for it either.
					view.setHapticFeedbackEnabled(!pointer);
					// A right or middle button press is the menu, not a drag.
					armed = (ev.getButtonState() & (MotionEvent.BUTTON_SECONDARY |
					                                MotionEvent.BUTTON_TERTIARY)) == 0;
					return false;
				case MotionEvent.ACTION_MOVE:
					if (!armed || ev.getPointerCount() > 1)
						return false;
					final float dx = ev.getRawX() - downX, dy = ev.getRawY() - downY;
					if (dx * dx + dy * dy <= (float)slop * slop)
						return false;
					armed = false;
					if (!start(window, view, host, ev))
						return false;
					view.cancelLongPress();
					view.setPressed(false);
					return true;
				case MotionEvent.ACTION_UP:
					armed = false;
					// Held still and let go: the long press opened nothing, so it is the click.
					if (heldLong)
					{
						heldLong = false;
						view.performClick();
					}
					return false;
				case MotionEvent.ACTION_CANCEL:
				case MotionEvent.ACTION_POINTER_DOWN:
					armed = false;
					heldLong = false;
					return false;
				default:
					return false;
			}
		}
	}

	private static boolean start(SessionWindow window, View view, SessionHost host,
	                             MotionEvent ev)
	{
		if (!host.isLive() || host.isEnding())
			return false;
		final ClipData clip = new ClipData(new ClipDescription("session tab", new String[] { MIME }),
		                                   new ClipData.Item(""));
		final int flags = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM)
		                      ? View.DRAG_FLAG_GLOBAL_SAME_APPLICATION
		                      : View.DRAG_FLAG_GLOBAL;
		final Dragged d = new Dragged(window, host);
		current = d;
		// Package 8.3: before Android offers the drag to the views of the windows.
		for (SessionWindow w : SessionTabs.getWindows())
			guardTextFields(w, w.getActivity().getWindow().getDecorView());
		// Package 8.3: the shadow is drawn from the tab view here; a press ripple still animating
		// then has its animator bound to the shadow's drawing, and the tab's next draw crashed
		// ("Target already set!" in RippleForeground, the owner's run, after a drag that could not
		// be picked up). End the press and its ripple first.
		view.cancelLongPress();
		view.setPressed(false);
		view.jumpDrawablesToCurrentState();
		final boolean ok = view.startDragAndDrop(clip, new View.DragShadowBuilder(view), d, flags);
		if (!ok)
		{
			current = null;
			Log.w(TAG, "drag: " + host + " in " + window.getName() + " could not be picked up");
			return false;
		}
		Log.i(TAG, "drag: " + host + " picked up from " + window.getName() + "'s tab strip (tool " +
		               ev.getToolType(0) + ", source 0x" + Integer.toHexString(ev.getSource()) +
		               ")");
		return true;
	}

	// ****************************************************************************
	// Letting it go

	/** Every session window takes a dragged tab, anywhere in it. */
	static void install(SessionWindow window)
	{
		window.getActivity().getWindow().getDecorView().setOnDragListener(
		    (v, e) -> onDrag(window, v, e));
	}

	static void uninstall(SessionWindow window)
	{
		if (outlined == window)
			unoutline();
		window.getActivity().getWindow().getDecorView().setOnDragListener(null);
	}

	/**
	 * Package 8.3: the text fields under {@code view} hand a dragged tab to their window, as if
	 * it were let go anywhere else in it; other drags reach the field's own handling (the
	 * listener returns false for them, and the field's onDragEvent runs).
	 */
	private static void guardTextFields(SessionWindow window, View view)
	{
		if (view instanceof TextView && view.onCheckIsTextEditor())
			view.setOnDragListener((field, e) -> onFieldDrag(window, field, e));
		if (view instanceof ViewGroup)
		{
			final ViewGroup group = (ViewGroup)view;
			for (int i = 0; i < group.getChildCount(); i++)
				guardTextFields(window, group.getChildAt(i));
		}
	}

	/**
	 * A tab's drag: one is being dragged and the event's clip is a tab's. Not the local state,
	 * which only the window that started the drag gets (see the class comment). At
	 * ACTION_DRAG_ENDED there is no clip description: false, so a field ends any drag with its own
	 * handling, which does nothing then (the window's decor view ends a tab's).
	 */
	private static boolean isTab(DragEvent e)
	{
		final ClipDescription c = e.getClipDescription();
		return current != null && c != null && c.hasMimeType(MIME);
	}

	private static boolean onFieldDrag(SessionWindow window, View field, DragEvent e)
	{
		if (!isTab(e))
			return false; // not a tab, or its end: the field's own handling
		final View decor = window.getActivity().getWindow().getDecorView();
		switch (e.getAction())
		{
			case DragEvent.ACTION_DROP:
			{
				// In the decor view's coordinates, as the window's own drop.
				final int[] at = new int[2];
				final int[] origin = new int[2];
				field.getLocationInWindow(at);
				decor.getLocationInWindow(origin);
				Log.i(TAG, "drag: let go on a text field of " + window.getName() +
				               ", taken as a drop on the window");
				return onDrag(window, decor, e.getAction(),
				              at[0] - origin[0] + e.getX(), at[1] - origin[1] + e.getY(), false);
			}
			default:
				return onDrag(window, decor, e.getAction(), e.getX(), e.getY(), false);
		}
	}

	private static boolean onDrag(SessionWindow window, View decor, DragEvent e)
	{
		if (e.getAction() == DragEvent.ACTION_DRAG_STARTED)
			return isTab(e);
		return onDrag(window, decor, e.getAction(), e.getX(), e.getY(),
		              e.getAction() == DragEvent.ACTION_DRAG_ENDED && e.getResult());
	}

	private static boolean onDrag(SessionWindow window, View decor, int action, float x, float y,
	                              boolean result)
	{
		final Dragged d = current;
		switch (action)
		{
			case DragEvent.ACTION_DRAG_STARTED:
				return d != null; // a text field's: isTab said it is a tab's
			case DragEvent.ACTION_DRAG_ENTERED:
				if (d != null && d.from != window)
					outline(window, decor);
				return true;
			case DragEvent.ACTION_DRAG_EXITED:
				if (outlined == window)
					unoutline();
				return true;
			case DragEvent.ACTION_DROP:
				unoutline();
				if (d == null || d.done)
					return false;
				d.done = true;
				dropped(d, window, decor, (int)x, (int)y);
				return true;
			case DragEvent.ACTION_DRAG_ENDED:
				if (outlined == window)
					unoutline();
				if (d != null && d.from == window)
				{
					if (!d.done)
					{
						d.done = true;
						if (result)
							Log.i(TAG, "drag: " + d.host + " was taken by something else; " +
							               "it stays");
						else
							newWindow(d, "let go where no window of the app is", null);
					}
					if (current == d)
						current = null;
				}
				return true;
			default:
				return true;
		}
	}

	private static void dropped(Dragged d, SessionWindow on, View decor, int x, int y)
	{
		final SessionWindow owner = ownerOf(d);
		if (owner == null)
		{
			Log.i(TAG, "drag: " + d.host + " let go on " + on.getName() + ", but it is no " +
			               "window's tab any more");
			return;
		}
		if (on == owner)
		{
			if (on.tabStripUnder(x, y))
			{
				Log.i(TAG, "drag: " + d.host + " let go on " + on.getName() +
				               "'s own tab strip; it stays");
				return;
			}
			// Package 8.3: the new window's corner where the tab was let go (screen pixels).
			final int[] origin = new int[2];
			decor.getLocationOnScreen(origin);
			newWindow(d, "let go in its own window, off the tab strip",
			          new android.graphics.Point(origin[0] + x, origin[1] + y));
			return;
		}
		Log.i(TAG, "drag: " + d.host + " let go on " + on.getName() + " (from " +
		               owner.getName() + ")");
		owner.moveTab(d.host, on, "its tab dragged there");
	}

	/** {@code at}: where on the display the new window's top left goes, or null (its bounds). */
	private static void newWindow(Dragged d, String why, android.graphics.Point at)
	{
		final SessionWindow owner = ownerOf(d);
		if (owner == null || !d.host.isLive() || d.host.isEnding())
		{
			Log.i(TAG, "drag: " + d.host + " " + why + ", but it is no window's tab any more");
			return;
		}
		final List<SessionHost> tabs = SessionTabs.tabsOf(owner);
		if (tabs.size() <= 1)
		{
			Log.i(TAG, "drag: " + d.host + " " + why + "; the only tab of " + owner.getName() +
			               ", it stays (a new window would only move it)");
			return;
		}
		Log.i(TAG, "drag: " + d.host + " " + why + ": a new window");
		SessionLauncher.openInNewWindow(owner.getActivity(), d.host,
		                                "its tab dragged out of " + owner.getName(), at);
	}

	private static SessionWindow ownerOf(Dragged d)
	{
		final SessionWindow owner = SessionTabs.ownerOf(d.host);
		if (owner == null || owner.getActivity().isFinishing() || owner.getActivity().isDestroyed())
			return null;
		return owner;
	}

	// ****************************************************************************
	// The outline of the window under the tab

	private static void outline(SessionWindow window, View decor)
	{
		unoutline();
		final float density = decor.getResources().getDisplayMetrics().density;
		outline = new GradientDrawable();
		outline.setColor(0);
		outline.setStroke(Math.round(OUTLINE_DP * density),
		                  MaterialColors.getColor(decor, androidx.appcompat.R.attr.colorPrimary));
		outline.setBounds(0, 0, decor.getWidth(), decor.getHeight());
		decor.getOverlay().add(outline);
		outlined = window;
	}

	private static void unoutline()
	{
		if (outlined != null && outline != null)
			outlined.getActivity().getWindow().getDecorView().getOverlay().remove(outline);
		outlined = null;
		outline = null;
	}
}
