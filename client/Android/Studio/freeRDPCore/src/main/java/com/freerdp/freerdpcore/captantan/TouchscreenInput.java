/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * captantan fork: fingers sent to the host as touch (roadmap 8.4, the "Touchscreen" input mode).
 */

package com.freerdp.freerdpcore.captantan;

import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.ViewParent;

import com.freerdp.freerdpcore.R;
import com.freerdp.freerdpcore.application.GlobalApp;
import com.freerdp.freerdpcore.presentation.SessionView;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The "Touchscreen" input mode ({@link TouchMode#TOUCHSCREEN}): every finger on the session goes
 * to the host as a touch contact through the [MS-RDPEI] input channel (captantan_touch.c), and the
 * host does with it what it does with its own touchscreen: Windows its taps, scrolling with
 * inertia, pinch, press and hold for a right click, its touch keyboard; GNOME Remote Desktop from
 * version 49 hands the contacts to the compositor. One per {@link SessionWindow};
 * {@link TouchModeSwitch} turns it on and off.
 *
 * <ul>
 * <li><b>Only fingers</b> of a touch screen (tool type finger, source touchscreen). A mouse, a
 * touchpad (a mouse source, even with finger tool types) and a stylus keep their paths: the
 * stylus is {@link PenInput}'s, which sees every event first.</li>
 * <li><b>Every finger</b>: down, move and up for each pointer of a gesture, with the pointer id
 * plus one as the contact id (stable for the gesture), in remote desktop pixels (view pixels over
 * the session view's zoom, clamped to the desktop, as SessionView.mapTouchEvent and the pen map
 * them). The app's own pinch zoom and pan of the picture are not reached in this mode (the
 * owner's choice); the bar's reset zoom still works. The scroll view is asked not to take the
 * gesture.</li>
 * <li><b>No contact stays down on the host.</b> Every contact is cancelled when Android cancels
 * the gesture, when the window lets go of the session (Back, another tab, the connection list,
 * the window closing; {@link #onUnbound}), when it is hidden ({@link #cancel} from onStop), when
 * the mode changes ({@link #setOn}) and, natively, when the input channel closes. The rest of a
 * gesture cancelled that way does nothing.</li>
 * <li><b>Fallback.</b> A gesture that begins while the host has no input channel open (a host
 * without it, GNOME Remote Desktop before 49; a channel that closed, which some hosts do about a
 * second into a session and then open again) is left to the direct touch path (SessionView's own
 * handlers and {@link DirectTouchDrag}, which treat this mode as direct touch), and once per
 * session the window says so. Not in the first {@link #SAY_AFTER_MS} after the connect, while the
 * channel may still be opening. A gesture whose channel closes half way is dropped, not turned
 * into a mouse.</li>
 * </ul>
 *
 * <p><b>Where events come from.</b> The session view's touch listener, which {@link PenInput}
 * sets and which offers every event it does not take to {@link #onTouch} first; so SessionView is
 * not edited for this mode.
 *
 * <p>Log (tag {@code captantan.touch}, INFO; windows and sessions by number, no titles): the path
 * a session's fingers take whenever it changes ({@code path: w<n> s<n>: fingers as touch (...) |
 * fingers as in direct touch (<why>)}), one line per gesture ({@code gesture: ...}: contacts, the
 * most at once, duration, moves sent, how it ended), the fallback's message. From the native
 * side: contacts cancelled because the channel closed.
 */
public final class TouchscreenInput
{
	public static final String TAG = "captantan.touch";

	/** The fallback is said only after a session has been connected this long. */
	static final long SAY_AFTER_MS = 5000;

	// captantan_touch.c mirrors these values
	private static final int KIND_DOWN = 1;
	private static final int KIND_MOVE = 2;
	private static final int KIND_UP = 3;
	private static final int KIND_CANCEL_ALL = 5;
	private static final int MAX_CONTACTS = 10;

	private enum Gesture
	{
		/** None, or one this class did not take (the fallback, or not a finger's). */
		NONE,
		/** Sent to the host as touch. */
		SENT,
		/** The rest of a gesture that was cancelled or lost its channel: does nothing. */
		DROPPED
	}

	private final SessionWindow window;
	private final SessionView view;
	private final TrackpadInput trackpad;
	private final Map<SessionHost, Boolean> told = new WeakHashMap<>();
	private final int[] buffer = new int[MAX_CONTACTS * 4];

	private boolean on;
	private SessionHost host;
	private long boundAt;
	private String loggedPath;

	private Gesture gesture = Gesture.NONE;
	/** Pointer ids (0 to 63) whose contact is down on the host. */
	private long down;
	private int contacts, mostAtOnce, moves;
	private long downTime;

	TouchscreenInput(SessionWindow window, SessionView view, TrackpadInput trackpad)
	{
		this.window = window;
		this.view = view;
		this.trackpad = trackpad;
	}

	// ****************************************************************************
	// From TouchModeSwitch, SessionWindow and PenInput

	/** The mode is turned on or off; a gesture in progress is cancelled. */
	void setOn(boolean on)
	{
		if (this.on == on)
			return;
		cancel("the input mode changed");
		this.on = on;
		loggedPath = null;
	}

	boolean isOn()
	{
		return on;
	}

	/** The window shows {@code shown} from now on (not connected yet, perhaps). */
	void onShown(SessionHost shown)
	{
		cancel("the window shows another session");
		host = shown;
		boundAt = 0;
		loggedPath = null;
	}

	/** The session is connected and the window sends its input to it. */
	void onBound(SessionHost bound)
	{
		if (bound == host)
			boundAt = SystemClock.uptimeMillis();
	}

	/**
	 * The window stops sending input to its session. Call before the trackpad forgets the
	 * session's handle: a session that goes on is told its contacts are cancelled.
	 */
	void onUnbound(boolean sessionGoesOn)
	{
		if (sessionGoesOn)
			cancel("the window let go of the session");
		else
			forget("the session ended");
		boundAt = 0;
		loggedPath = null;
	}

	/** Cancels every contact of the gesture in progress on the host; its rest does nothing. */
	void cancel(String why)
	{
		if (gesture != Gesture.SENT)
			return;
		if (down != 0)
		{
			final long instance = aliveInstance();
			if (instance != 0)
			{
				buffer[0] = KIND_CANCEL_ALL;
				buffer[1] = 0;
				buffer[2] = 0;
				buffer[3] = 0;
				nativeTouch(instance, buffer, 1);
			}
		}
		end("cancelled (" + why + ")");
		gesture = Gesture.DROPPED;
	}

	/** As {@link #cancel}, for a session nothing can be sent to any more. */
	private void forget(String why)
	{
		if (gesture == Gesture.SENT)
		{
			end("ended (" + why + ")");
			gesture = Gesture.DROPPED;
		}
	}

	// ****************************************************************************
	// Touch

	/** From PenInput's touch listener, for every event it did not take. True if taken. */
	boolean onTouch(MotionEvent ev)
	{
		final int action = ev.getActionMasked();
		if (action == MotionEvent.ACTION_DOWN)
		{
			gesture = Gesture.NONE;
			down = 0;
			if (!on || !isFinger(ev, 0))
				return false;
			final long instance = aliveInstance();
			final String why = whyNot(instance);
			if (why != null)
			{
				fallback(why);
				return false;
			}
			path("fingers as touch (input channel)");
			final ViewParent parent = view.getParent();
			if (parent != null)
				parent.requestDisallowInterceptTouchEvent(true); // never a pan of the picture
			gesture = Gesture.SENT;
			downTime = ev.getEventTime();
			contacts = mostAtOnce = moves = 0;
			if (!send(instance, put(ev, 0, KIND_DOWN, 0)))
			{
				// the channel closed since whyNot: the rest of this gesture does nothing
				end("dropped (the input channel closed)");
				gesture = Gesture.DROPPED;
			}
			return true;
		}
		switch (gesture)
		{
			case NONE:
				return false;
			case DROPPED:
				if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
					gesture = Gesture.NONE;
				return true;
			default:
				break;
		}

		final long instance = aliveInstance();
		if (instance == 0)
		{
			forget("not connected");
			return true;
		}
		int n = 0;
		switch (action)
		{
			case MotionEvent.ACTION_POINTER_DOWN:
				if (isFinger(ev, ev.getActionIndex()))
					n = put(ev, ev.getActionIndex(), KIND_DOWN, n);
				break;
			case MotionEvent.ACTION_MOVE:
				for (int i = 0; i < ev.getPointerCount(); i++)
					if (isDown(ev.getPointerId(i)))
						n = put(ev, i, KIND_MOVE, n);
				if (n > 0)
					moves++;
				break;
			case MotionEvent.ACTION_POINTER_UP:
				if (isDown(ev.getPointerId(ev.getActionIndex())))
					n = put(ev, ev.getActionIndex(), KIND_UP, n);
				break;
			case MotionEvent.ACTION_UP:
				if (isDown(ev.getPointerId(0)))
					n = put(ev, 0, KIND_UP, n);
				break;
			case MotionEvent.ACTION_CANCEL:
				cancel("Android cancelled the gesture");
				gesture = Gesture.NONE;
				return true;
			default:
				break;
		}
		if (!send(instance, n))
		{
			end("dropped (the input channel closed)");
			gesture = (action == MotionEvent.ACTION_UP) ? Gesture.NONE : Gesture.DROPPED;
			return true;
		}
		if (action == MotionEvent.ACTION_UP)
		{
			end("lifted");
			gesture = Gesture.NONE;
		}
		return true;
	}

	/** Adds pointer {@code index} as a contact of the given kind at {@code n}; the new count. */
	private int put(MotionEvent ev, int index, int kind, int n)
	{
		if (n >= MAX_CONTACTS)
			return n;
		final int id = ev.getPointerId(index);
		if (id < 0 || id > 63)
			return n;
		if (kind == KIND_DOWN)
		{
			if (Long.bitCount(down) >= MAX_CONTACTS)
				return n;
			down |= 1L << id;
			contacts++;
			mostAtOnce = Math.max(mostAtOnce, Long.bitCount(down));
		}
		else if (kind == KIND_UP)
			down &= ~(1L << id);
		final int o = n * 4;
		buffer[o] = kind;
		buffer[o + 1] = id + 1; // 0 is no contact to FreeRDP
		buffer[o + 2] = remote(ev.getX(index), trackpad.desktopWidth());
		buffer[o + 3] = remote(ev.getY(index), trackpad.desktopHeight());
		return n + 1;
	}

	/** False if the host has no input channel open (nothing could be sent). */
	private boolean send(long instance, int n)
	{
		return n == 0 || nativeTouch(instance, buffer, n);
	}

	private boolean isDown(int id)
	{
		return id >= 0 && id <= 63 && (down & (1L << id)) != 0;
	}

	/** A finger on a touch screen (a touchpad's fingers come from a mouse source). */
	static boolean isFinger(MotionEvent ev, int index)
	{
		return ev.getToolType(index) == MotionEvent.TOOL_TYPE_FINGER &&
		    ev.isFromSource(InputDevice.SOURCE_TOUCHSCREEN);
	}

	/** Why fingers cannot go to the host as touch now, or null if they can. */
	private String whyNot(long instance)
	{
		if (instance == 0 || !trackpad.connected())
			return "not connected";
		if ((PenInput.nativeState(instance) & PenInput.STATE_CHANNEL) == 0)
			return "the host has no input channel open";
		return null;
	}

	/** A gesture left to the direct touch path. Said once per session, and logged. */
	private void fallback(String why)
	{
		path("fingers as in direct touch (" + why + ")");
		if (host == null || boundAt == 0 || told.containsKey(host))
			return;
		if (SystemClock.uptimeMillis() - boundAt < SAY_AFTER_MS)
			return;
		told.put(host, Boolean.TRUE);
		window.say(window.getActivity().getText(R.string.captantan_touchscreen_fallback),
		           "touchscreen: " + trackpad.windowNumbers() + " " + why);
	}

	private void path(String path)
	{
		if (path.equals(loggedPath))
			return;
		loggedPath = path;
		Log.i(TAG, "path: " + trackpad.windowNumbers() + ": " + path);
	}

	private void end(String how)
	{
		Log.i(TAG, String.format(Locale.ROOT,
		                         "gesture: %s, %d contact%s (%d at once), %d ms, %d moves, %s",
		                         trackpad.windowNumbers(), contacts, contacts == 1 ? "" : "s",
		                         mostAtOnce, SystemClock.uptimeMillis() - downTime, moves, how));
		down = 0;
	}

	/** A view coordinate in remote desktop pixels, as SessionView.mapTouchEvent maps it. */
	private int remote(float viewCoordinate, int size)
	{
		final int v = (int)(viewCoordinate / view.getZoom());
		if (v < 0)
			return 0;
		return (size > 0 && v >= size) ? size - 1 : v;
	}

	/** The window's connected session, if it has not been freed; else 0. */
	private long aliveInstance()
	{
		final long instance = trackpad.getInstance();
		return (instance != 0 && GlobalApp.getSession(instance) != null) ? instance : 0;
	}

	// captantan_touch.c
	private static native boolean nativeTouch(long instance, int[] contacts, int count);
}
