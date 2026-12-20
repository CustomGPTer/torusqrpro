// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Process-scoped ownership; no unrelated clipboard entry is cleared. */
internal object OwnedClipboard {
    private val handler=Handler(Looper.getMainLooper())
    private var marker:String?=null
    private var deadline=0L
    fun track(context:Context,label:String,seconds:Int){handler.removeCallbacksAndMessages(null);marker=label;deadline=if(seconds>0)SystemClock.elapsedRealtime()+seconds*1000L else 0L;if(seconds>0)handler.postDelayed({clear(context.applicationContext)},seconds*1000L)}
    fun clear(context:Context){val owned=marker?:return;if(deadline==0L||SystemClock.elapsedRealtime()<deadline)return;val clipboard=context.getSystemService(ClipboardManager::class.java)?:return;runCatching{val label=clipboard.primaryClipDescription?.label?.toString();if(label==owned){clipboard.clearPrimaryClip();marker=null}else if(label!=null)marker=null}}
}
