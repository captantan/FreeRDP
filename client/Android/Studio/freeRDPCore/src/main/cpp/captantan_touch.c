/* SPDX-License-Identifier: Apache-2.0 */
/**
 * captantan fork: fingers sent to the host as touch contacts, through the [MS-RDPEI] input
 * channel (roadmap 8.4, the "Touchscreen" input mode).
 *
 * The Java side (captantan/TouchscreenInput.java) sends, for each finger event, the contacts that
 * went down, moved, lifted or were cancelled, with their ids (the Android pointer id plus one) and
 * remote desktop pixels. They are queued for the session thread as one event and handed to the
 * channel there, under captantan_pen.c's lock (the one held around every call into the channel,
 * and by its close).
 *
 * Why the channel's interface and not FreeRDP's touch helper (freerdp_client_handle_touch in
 * client/common/client.c):
 *  - Without the channel the helper sends a mouse event instead. A gesture that loses the channel
 *    half way would turn into mouse buttons; here it is dropped, and the Java side decides per
 *    gesture whether fingers go to the host as touch or take the direct touch path.
 *  - Its cancel sends UPDATE | CANCELED, the cancel of a hovering contact ([MS-RDPEI] 3.1.1.1). A
 *    finger is an engaged contact, cancelled with UP | CANCELED (the channel's TouchCancel). And
 *    UPDATE | CANCELED frees neither the helper's slot nor the channel's (rdpei_add_frame frees a
 *    contact only once it has sent UP), so the channel would send the cancelled contact again
 *    every 20 ms for good.
 *
 * Pacing. The channel keeps one state per contact and sends every 20 ms, but unlike the pen
 * (captantan_pen.c, PEN_FLUSH_MS) it guards touch itself: a contact whose waiting state has other
 * flags is sent as a frame of its own before the new state is stored (rdpei_add_contact). So a
 * tap (down, then up a few milliseconds later: the channel's TouchEnd sends UPDATE then UP) goes
 * out as three frames, down, update and up, and no press is lost. Moves with the same flags are
 * merged into the next frame, which is what the channel is for. Each finger has a slot of its own,
 * so a quick change of fingers is a frame with several contacts; a finger that lifts and a new one
 * that goes down at once with the same Android id find the lifted one's slot, which the channel
 * sends as up before it takes the new down. Nothing more is needed here.
 *
 * The channel keeps a contact that is down across a close (rdpei_on_close only drops its
 * callback) and would send it again on the next channel the host opens. So when the channel
 * closes, every contact still down is cancelled through its interface
 * (captantan_touch_channel_closing, from captantan_pen.c's close handler), and the contacts of an
 * older channel are forgotten. The host is not told: drdynvc (dvcman_channel_close) runs the
 * channel's OnClose before the ChannelDisconnected event, so the channel's callback is already
 * gone and rdpei_send_frame drops the cancel's frame. The cancel only frees the channel's own
 * slots, so nothing is sent on the next channel; the host drops the contacts of a channel it
 * closed itself.
 *
 * While the connection is not active (a reactivation), new contacts and moves are not sent, but
 * a lift or a cancel of a contact that is down still is, while the channel is open.
 *
 * The host can pause and resume touch input ([MS-RDPEI] SUSPEND_INPUT and RESUME_INPUT). The
 * channel hands those to its interface's SuspendTouch and ResumeTouch, which FreeRDP's client code
 * leaves unset; this file sets them (captantan_touch_channel_opened) to log them, and nothing
 * else: contacts are sent as before during a pause (added after the 8.4 device run, where Windows
 * once ignored touch for about 40 s).
 *
 * Log: tag captantan.touch, INFO, written here directly: contacts cancelled because the channel
 * closed, and the host pausing or resuming touch input. One line per gesture comes from the Java
 * side; no line per contact.
 */

#include <freerdp/config.h>

#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include <android/log.h>

#include <winpr/assert.h>
#include <winpr/crt.h>

#include <freerdp/freerdp.h>
#include <freerdp/channels/rdpei.h>
#include <freerdp/client/rdpei.h>
#include <freerdp/log.h>

#include "android_event.h"
#include "captantan_pen.h"
#include "captantan_touch.h"

#define TAG CLIENT_TAG("android.captantan.touch")

#define TOUCH_LOG_TAG "captantan.touch"
#define TOUCH_INFO(...) __android_log_print(ANDROID_LOG_INFO, TOUCH_LOG_TAG, __VA_ARGS__)

/* Contacts per event and down at once (Android's touch screens report up to ten). */
#define CAPTANTAN_TOUCH_MAX 10

/* TouchscreenInput.KIND_* in Java mirror these values. */
typedef enum
{
	CAPTANTAN_TOUCH_DOWN = 1,
	CAPTANTAN_TOUCH_MOVE = 2,
	CAPTANTAN_TOUCH_UP = 3,
	CAPTANTAN_TOUCH_CANCEL = 4,    /* this contact */
	CAPTANTAN_TOUCH_CANCEL_ALL = 5 /* every contact that is down (the id is not used) */
} CAPTANTAN_TOUCH_KIND;

typedef struct
{
	INT32 kind; /* CAPTANTAN_TOUCH_KIND */
	INT32 id;   /* the Android pointer id plus one; never 0 */
	INT32 x;    /* remote desktop pixels */
	INT32 y;
} CAPTANTAN_TOUCH_CONTACT;

/* Starts as CAPTANTAN_INPUT_EVENT (captantan_pen.h) does. */
typedef struct
{
	int type;   /* EVENT_TYPE_CAPTANTAN_PEN */
	int action; /* CAPTANTAN_INPUT_TOUCH */
	UINT32 count;
	CAPTANTAN_TOUCH_CONTACT contacts[CAPTANTAN_TOUCH_MAX];
} CAPTANTAN_TOUCH_EVENT;

typedef struct
{
	BOOL down;
	INT32 id;
	INT32 x; /* where the host was last told it is */
	INT32 y;
} captantanContact;

/* Used under captantan_pen.c's lock only. */
struct captantan_touch
{
	LONG channel; /* the channel the contacts are down on (captantan_input_enter's count) */
	captantanContact contacts[CAPTANTAN_TOUCH_MAX];
	UINT32 refused; /* calls the channel refused, since the last one logged */
};

captantanTouch* captantan_touch_new(void)
{
	return (captantanTouch*)calloc(1, sizeof(captantanTouch));
}

void captantan_touch_free(captantanTouch* touch)
{
	free(touch);
}

static captantanContact* captantan_touch_find(captantanTouch* touch, INT32 id)
{
	for (size_t i = 0; i < ARRAYSIZE(touch->contacts); i++)
	{
		if (touch->contacts[i].down && (touch->contacts[i].id == id))
			return &touch->contacts[i];
	}
	return nullptr;
}

static captantanContact* captantan_touch_free_slot(captantanTouch* touch)
{
	for (size_t i = 0; i < ARRAYSIZE(touch->contacts); i++)
	{
		if (!touch->contacts[i].down)
			return &touch->contacts[i];
	}
	return nullptr;
}

static void captantan_touch_forget(captantanTouch* touch)
{
	for (size_t i = 0; i < ARRAYSIZE(touch->contacts); i++)
		touch->contacts[i].down = FALSE;
}

static void captantan_touch_refused(captantanTouch* touch, const char* what, INT32 id, UINT rc)
{
	if ((touch->refused++ % 200) == 0)
		WLog_WARN(TAG, "touch %s of contact %" PRId32 " not sent: 0x%08" PRIx32, what, id, rc);
}

/* Lock held. Lifts a contact as cancelled ([MS-RDPEI]: UP | CANCELED), where it was. */
static void captantan_touch_cancel(captantanTouch* touch, RdpeiClientContext* rdpei,
                                   captantanContact* c)
{
	c->down = FALSE;
	if (!rdpei || !rdpei->TouchCancel)
		return;

	INT32 contactId = 0;
	const UINT rc = rdpei->TouchCancel(rdpei, c->id, c->x, c->y, &contactId);
	if (rc != CHANNEL_RC_OK)
		captantan_touch_refused(touch, "cancel", c->id, rc);
}

/* Session thread, lock held, the channel open. */
static void captantan_touch_one(captantanTouch* touch, RdpeiClientContext* rdpei, BOOL active,
                                const CAPTANTAN_TOUCH_CONTACT* in)
{
	captantanContact* c = captantan_touch_find(touch, in->id);
	INT32 contactId = 0;
	UINT rc = CHANNEL_RC_OK;

	/* a down for a contact that is down is a move */
	const INT32 kind =
	    ((in->kind == CAPTANTAN_TOUCH_DOWN) && c) ? CAPTANTAN_TOUCH_MOVE : in->kind;

	switch (kind)
	{
		case CAPTANTAN_TOUCH_DOWN:
			if (!active || !rdpei->TouchRawEvent)
				break;
			c = captantan_touch_free_slot(touch);
			if (!c)
				break;
			rc = rdpei->TouchRawEvent(rdpei, in->id, in->x, in->y, &contactId,
			                          RDPINPUT_CONTACT_FLAG_DOWN | RDPINPUT_CONTACT_FLAG_INRANGE |
			                              RDPINPUT_CONTACT_FLAG_INCONTACT,
			                          0);
			if ((rc != CHANNEL_RC_OK) || (contactId < 0))
			{
				captantan_touch_refused(touch, "down", in->id, rc);
				break;
			}
			c->down = TRUE;
			c->id = in->id;
			c->x = in->x;
			c->y = in->y;
			break;

		case CAPTANTAN_TOUCH_MOVE:
			if (!c || !active || !rdpei->TouchRawEvent)
				break;
			if ((c->x == in->x) && (c->y == in->y))
				break;
			rc = rdpei->TouchRawEvent(rdpei, in->id, in->x, in->y, &contactId,
			                          RDPINPUT_CONTACT_FLAG_UPDATE | RDPINPUT_CONTACT_FLAG_INRANGE |
			                              RDPINPUT_CONTACT_FLAG_INCONTACT,
			                          0);
			if (rc != CHANNEL_RC_OK)
				captantan_touch_refused(touch, "move", in->id, rc);
			c->x = in->x;
			c->y = in->y;
			break;

		case CAPTANTAN_TOUCH_UP:
			if (!c)
				break;
			c->down = FALSE;
			if (!rdpei->TouchEnd)
				break;
			/* the channel sends the contact where it lifted, then up */
			rc = rdpei->TouchEnd(rdpei, in->id, in->x, in->y, &contactId);
			if (rc != CHANNEL_RC_OK)
				captantan_touch_refused(touch, "up", in->id, rc);
			break;

		case CAPTANTAN_TOUCH_CANCEL:
			if (c)
				captantan_touch_cancel(touch, rdpei, c);
			break;

		case CAPTANTAN_TOUCH_CANCEL_ALL:
			for (size_t i = 0; i < ARRAYSIZE(touch->contacts); i++)
			{
				if (touch->contacts[i].down)
					captantan_touch_cancel(touch, rdpei, &touch->contacts[i]);
			}
			break;

		default:
			break;
	}
}

void captantan_touch_process_event(freerdp* inst, captantanTouch* touch, const ANDROID_EVENT* event)
{
	WINPR_ASSERT(inst);
	WINPR_ASSERT(event);

	if (!touch)
		return;

	const CAPTANTAN_TOUCH_EVENT* ev = (const CAPTANTAN_TOUCH_EVENT*)event;
	RdpeiClientContext* rdpei = nullptr;
	BOOL active = FALSE;
	LONG channel = 0;
	if (!captantan_input_enter(inst, &rdpei, &active, &channel))
		return;

	if (channel != touch->channel)
	{
		/* another channel: the contacts of the old one were cancelled when it closed */
		captantan_touch_forget(touch);
		touch->channel = channel;
	}

	if (!rdpei)
		captantan_touch_forget(touch);
	else
	{
		const UINT32 count = (ev->count <= CAPTANTAN_TOUCH_MAX) ? ev->count : CAPTANTAN_TOUCH_MAX;
		for (UINT32 i = 0; i < count; i++)
			captantan_touch_one(touch, rdpei, active, &ev->contacts[i]);
	}

	captantan_input_leave(inst);
}

/* The channel thread, from rdpei_recv_pdu: log only. CHANNEL_RC_OK, as anything else fails the
 * channel's receive. */
static UINT captantan_touch_on_suspend(RdpeiClientContext* rdpei)
{
	TOUCH_INFO("channel: the host paused touch input, session %p", rdpei ? rdpei->custom : nullptr);
	return CHANNEL_RC_OK;
}

static UINT captantan_touch_on_resume(RdpeiClientContext* rdpei)
{
	TOUCH_INFO("channel: the host resumed touch input, session %p", rdpei ? rdpei->custom : nullptr);
	return CHANNEL_RC_OK;
}

void captantan_touch_channel_opened(freerdp* inst, RdpeiClientContext* rdpei)
{
	if (!rdpei)
		return;

	/* The interface lives as long as the channel's plugin, across channels the host closes and
	 * opens again; setting the same values again is harmless. Nothing else in FreeRDP's client
	 * code or this client sets these three for this channel. */
	rdpei->custom = inst;
	rdpei->SuspendTouch = captantan_touch_on_suspend;
	rdpei->ResumeTouch = captantan_touch_on_resume;
}

void captantan_touch_channel_closing(freerdp* inst, captantanTouch* touch,
                                     RdpeiClientContext* rdpei)
{
	if (!touch)
		return;

	UINT32 n = 0;
	for (size_t i = 0; i < ARRAYSIZE(touch->contacts); i++)
	{
		if (touch->contacts[i].down)
		{
			captantan_touch_cancel(touch, rdpei, &touch->contacts[i]);
			n++;
		}
	}

	if (n > 0)
		TOUCH_INFO("channel: the input channel closed with %" PRIu32
		           " contact(s) down, cancelled, session %p",
		           n, (void*)inst);
}

/* The native of com.freerdp.freerdpcore.captantan.TouchscreenInput, found by name. data holds
 * count contacts of four ints each: kind, id, x, y. FALSE if nothing was queued: no session state,
 * or the host has no input channel open (the Java side then drops the rest of the gesture). */
JNIEXPORT jboolean JNICALL Java_com_freerdp_freerdpcore_captantan_TouchscreenInput_nativeTouch(
    JNIEnv* env, jclass cls, jlong instance, jintArray data, jint count)
{
	WINPR_UNUSED(cls);

	freerdp* inst = (freerdp*)instance;
	if (!inst || !inst->context || !data || (count <= 0) || (count > CAPTANTAN_TOUCH_MAX))
		return JNI_FALSE;

	if ((captantan_input_state(inst) & CAPTANTAN_PEN_STATE_CHANNEL) == 0)
		return JNI_FALSE;

	if ((*env)->GetArrayLength(env, data) < count * 4)
		return JNI_FALSE;

	jint values[CAPTANTAN_TOUCH_MAX * 4] = { 0 };
	(*env)->GetIntArrayRegion(env, data, 0, count * 4, values);
	if ((*env)->ExceptionCheck(env))
		return JNI_FALSE;

	CAPTANTAN_TOUCH_EVENT* event = (CAPTANTAN_TOUCH_EVENT*)calloc(1, sizeof(CAPTANTAN_TOUCH_EVENT));
	if (!event)
		return JNI_FALSE;

	event->type = EVENT_TYPE_CAPTANTAN_PEN;
	event->action = CAPTANTAN_INPUT_TOUCH;
	for (jint i = 0; i < count; i++)
	{
		const jint* v = &values[i * 4];
		if ((v[0] < CAPTANTAN_TOUCH_DOWN) || (v[0] > CAPTANTAN_TOUCH_CANCEL_ALL))
			continue;
		if ((v[1] <= 0) && (v[0] != CAPTANTAN_TOUCH_CANCEL_ALL))
			continue;
		CAPTANTAN_TOUCH_CONTACT* c = &event->contacts[event->count++];
		c->kind = v[0];
		c->id = v[1];
		c->x = (v[2] < 0) ? 0 : v[2];
		c->y = (v[3] < 0) ? 0 : v[3];
	}

	if ((event->count == 0) || !android_push_event(inst, (ANDROID_EVENT*)event))
	{
		free(event);
		return JNI_FALSE;
	}

	return JNI_TRUE;
}
