/* SPDX-License-Identifier: Apache-2.0 */
/**
 * captantan fork: pen input for the Android client, through the [MS-RDPEI] input channel.
 *
 * The Java side (captantan/PenInput.java) decides whether a stylus is sent as a pen and maps its
 * events to remote desktop pixels. This file knows whether the host has opened the input channel,
 * queues pen events for the session thread and sends them there with
 * freerdp_client_handle_pen, in the order the X11 client uses (client/X11/xf_input.c). See
 * captantan_pen.c.
 */

#ifndef CAPTANTAN_PEN_H
#define CAPTANTAN_PEN_H

#include <freerdp/freerdp.h>
#include <freerdp/api.h>
#include <freerdp/client/rdpei.h>

#include "android_event.h"

/* Far from upstream's EVENT_TYPE_* values (1 to 6 at 3.33.1) and next to
 * EVENT_TYPE_CAPTANTAN_KEYBOARD (0x4B01) and EVENT_TYPE_CAPTANTAN_DISP (0x4B02). */
#define EVENT_TYPE_CAPTANTAN_PEN 0x4B03

/* What nativeState reports. PenInput.STATE_* in Java mirror these values. */
#define CAPTANTAN_PEN_STATE_CHANNEL 0x01 /* the host has opened the input channel */
#define CAPTANTAN_PEN_STATE_CHECKED 0x02 /* the session thread has looked at what it offers */
#define CAPTANTAN_PEN_STATE_PENS 0x04    /* its protocol version has pen events (2.0 or later) */
#define CAPTANTAN_PEN_STATE_MULTIPEN 0x08 /* it announced multipen injection */
#define CAPTANTAN_PEN_STATE_WINDOWS 0x10  /* the host's capabilities name Windows as its system */
/* PenInput's "always" pen mode (package 8.4) sends a pen as a pen without that last flag; the
 * native side never asks for it, so nothing here had to be widened. */

/* The start of every event of type EVENT_TYPE_CAPTANTAN_PEN: a pen event (captantan_pen.c) or,
 * with the action CAPTANTAN_INPUT_TOUCH, touch contacts (captantan_touch.c, package 8.4). One
 * event type for both, so android_event.c needs no case of its own for touch. */
typedef struct
{
	int type;   /* EVENT_TYPE_CAPTANTAN_PEN; first, as in ANDROID_EVENT */
	int action; /* captantan_pen.c's CAPTANTAN_PEN_ACTION, or CAPTANTAN_INPUT_TOUCH */
} CAPTANTAN_INPUT_EVENT;

#define CAPTANTAN_INPUT_TOUCH 7

/* Per-session state: created with the client context, freed with it (android_freerdp.c). */
FREERDP_LOCAL BOOL captantan_pen_new(freerdp* inst);
FREERDP_LOCAL void captantan_pen_free(freerdp* inst);

/* Called by android_event.c for an event of type EVENT_TYPE_CAPTANTAN_PEN. */
FREERDP_LOCAL BOOL captantan_pen_process_event(freerdp* inst, const ANDROID_EVENT* event);
FREERDP_LOCAL void captantan_pen_event_free(ANDROID_EVENT* event);

/* For captantan_touch.c: the input channel as captantan_pen.c knows it.
 *
 * captantan_input_state: CAPTANTAN_PEN_STATE_*, from any thread (0 without per-session state).
 *
 * captantan_input_enter takes the lock that is held around every call into the channel (FALSE,
 * and nothing taken, without per-session state). *rdpei is the channel's interface while the host
 * has it open, else nullptr; *active whether the connection is active; *channel which channel it
 * is (a count of the times one was opened). Pair each TRUE with captantan_input_leave. */
FREERDP_LOCAL UINT32 captantan_input_state(freerdp* inst);
FREERDP_LOCAL BOOL captantan_input_enter(freerdp* inst, RdpeiClientContext** rdpei, BOOL* active,
                                         LONG* channel);
FREERDP_LOCAL void captantan_input_leave(freerdp* inst);

#endif /* CAPTANTAN_PEN_H */
