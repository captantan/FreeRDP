/* SPDX-License-Identifier: Apache-2.0 */
/**
 * captantan fork: fingers sent to the host as touch contacts, through the [MS-RDPEI] input
 * channel (roadmap 8.4, the "Touchscreen" input mode).
 *
 * The Java side (captantan/TouchscreenInput.java) decides which fingers are sent and maps them to
 * remote desktop pixels. This file queues their contacts for the session thread and hands them to
 * the channel there. It shares captantan_pen.c's note of the channel and its lock, and its event
 * type: a touch event is an EVENT_TYPE_CAPTANTAN_PEN event whose action is CAPTANTAN_INPUT_TOUCH.
 * See captantan_touch.c.
 */

#ifndef CAPTANTAN_TOUCH_H
#define CAPTANTAN_TOUCH_H

#include <freerdp/freerdp.h>
#include <freerdp/api.h>
#include <freerdp/client/rdpei.h>

#include "android_event.h"

typedef struct captantan_touch captantanTouch;

/* Created and freed with captantan_pen.c's per-session state. */
FREERDP_LOCAL captantanTouch* captantan_touch_new(void);
FREERDP_LOCAL void captantan_touch_free(captantanTouch* touch);

/* Session thread: one event of contacts from the Java side (captantan_pen_process_event passes
 * it on). */
FREERDP_LOCAL void captantan_touch_process_event(freerdp* inst, captantanTouch* touch,
                                                 const ANDROID_EVENT* event);

/* The dynamic channel thread, with captantan_pen.c's lock held, when the input channel closes and
 * while its interface is still there: every contact that is down is cancelled. */
FREERDP_LOCAL void captantan_touch_channel_closing(freerdp* inst, captantanTouch* touch,
                                                   RdpeiClientContext* rdpei);

#endif /* CAPTANTAN_TOUCH_H */
