package dev.plume

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout

internal enum class ZapState { CLOSED, OPENING, OPEN, FAST_SCROLLING, NUMERIC_KEYPAD, LAUNCHING_CHANNEL, CLOSING }

/** After a launch, a second OK press would reach the page before the other application takes the screen. */
internal const val zapLaunchGuardMs=1000L

/**
 * NOVA Zapping: a row of channels over the page that stays behind it. The page keeps its Android focus; while
 * the overlay is open every direction, OK and Back is handled here. Nothing opens before OK.
 */
internal class NovaZapping(private val a:NovaHomeActivity) {
    var state=ZapState.CLOSED
        private set
    var view:NovaZapView?=null
        private set
    val open get()=state==ZapState.OPENING || state==ZapState.OPEN || state==ZapState.FAST_SCROLLING
    val selected:LiveChannel? get()=view?.let {v->v.channels.takeIf {it.isNotEmpty()}?.let {it[zapIndex(v.position,it.size)]}}
    private var returnKey:String?=null
    /** The page behind, held as one GPU image while the overlay is drawn over it. */
    private var cached:View?=null
    private var redraw=false
    /** The channel selected when the keypad was opened from the overlay; Back on the keypad returns to it. */
    private var keypadChannel:String?=null
    val fromKeypad get()=keypadChannel!=null
    private val repeat=ZapRepeat()
    private var okKey=0
    private var okDown=0L
    private var backKey=0
    private var numberKey=false
    private var swallowed:Pair<Int,Long>?=null
    private var guard=0L
    private val main=Handler(Looper.getMainLooper())
    private val minute:Runnable=object:Runnable {
        override fun run() { view?.describe();tick() }
    }
    private fun tick() {
        main.removeCallbacks(minute)
        main.postDelayed(minute,60_000-a.live.guideClock.millis()%60_000)
    }
    private val jumps get()=a.prefs.getBoolean("zap_jump",true)

    /** The key that opens the overlay: closes the keypad when it is shown, else opens the row. */
    fun toggle() {
        if(open) return
        if(a.page=="tv:pad") {
            val own=fromKeypad
            a.closeKeypad()
            if(own) return
        }
        show()
    }

    fun show(selection:String?=null) {
        if(open || a.dialog?.isShowing==true || a.live.recording) return
        val host=a.overlayHost() ?: return
        clear()
        val prefs=a.prefs
        val list=zapChannels(a.live.channels)
        a.live.cancelNumber();a.nbaView?.cancelPress()
        returnKey=a.focusedTag()
        val kept=list.indexOfFirst {it.id==selection}
        // NOVA cannot tell what another application plays, so no channel counts as "playing" here.
        val start=if(kept>=0) kept else zapStart(list,null,prefs.getString("tv_opened",null),prefs.getString("zap_selected",null),
            prefs.getString("zap_start","recent")=="first")
        a.live.prepareGuide()
        val next=NovaZapView(a,list,a.pageUnit(),a.motionAllowed(),zapLoops(list.size,prefs.getBoolean("zap_wrap",false)),
            prefs.getString("zap_info","full")=="compact",jumps)
        view=next
        host.addView(next,FrameLayout.LayoutParams(-1,-1))
        cache(a.ui)
        a.ui.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        // The row is placed on the selected channel before the first frame.
        next.select(start,false)
        state=ZapState.OPENING
        next.enter {if(view===next && state==ZapState.OPENING) state=ZapState.OPEN}
        tick()
    }

    /**
     * Every frame of the row repaints what lies under its translucent shade. Drawing the whole page again each time
     * made one frame in two late on the TCL. As one image, which costs one window of graphics memory until the
     * overlay leaves, the page is drawn again only when it changes itself.
     */
    private fun cache(page:View?) {
        cached?.setLayerType(View.LAYER_TYPE_NONE,null)
        cached=page
        page?.setLayerType(View.LAYER_TYPE_HARDWARE,null)
    }
    private fun remember(id:String?) { if(id!=null) a.prefs.edit().putString("zap_selected",id).apply() }
    private fun clear() {
        main.removeCallbacks(minute)
        releaseKeys()
        cache(null)
        view?.let {it.release();(it.parent as? FrameLayout)?.removeView(it)}
        view=null
    }
    /** Gives the page back as it was: its focus, and the rebuild it asked for meanwhile. */
    private fun restore(flush:Boolean) {
        val page=a.ui
        page.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        if(!flush) {
            // The page is being left: a rebuild asked for meanwhile happens on its next visit.
            if(redraw) page.stamp=null
            redraw=false
            return
        }
        val key=returnKey
        if(key!=null && a.focusedTag()!=key) page.findViewWithTag<View>(key)?.takeIf {it.isShown && it.isFocusable}?.requestFocus()
        if(redraw) { redraw=false;a.draw() }
        if(a.ui.findFocus()==null) a.ui.findViewWithTag<View>("nav:"+novaSection(a.page))?.requestFocus() ?: a.ui.requestFocus()
    }

    /** Back: closes without opening anything. */
    fun close() {
        val shown=view ?: return
        if(!open) return
        remember(selected?.id)
        state=ZapState.CLOSING
        main.removeCallbacks(minute)
        restore(true)
        shown.leave {if(view===shown) {clear();state=ZapState.CLOSED}}
    }
    /** Removes the overlay at once, for a navigation, a dialog or NOVA leaving the screen. */
    fun dismiss(flush:Boolean=true) {
        if(view==null) return
        val was=open
        if(was) remember(selected?.id)
        clear();state=ZapState.CLOSED
        if(was) restore(flush)
    }

    private fun launch() {
        val channel=selected ?: return
        state=ZapState.LAUNCHING_CHANNEL
        remember(channel.id)
        clear()
        restore(true)
        state=ZapState.CLOSED
        if(a.live.open(channel,back={show(channel.id)})) guard=SystemClock.uptimeMillis()+zapLaunchGuardMs
    }

    private fun keypad() {
        val id=selected?.id
        dismiss()
        keypadChannel=id.orEmpty()
        state=ZapState.NUMERIC_KEYPAD
        a.go("tv:pad")
    }
    fun leavingPage(next:String) {
        dismiss(false)
        if(next!="tv:pad") takeKeypadChannel()
    }
    fun takeKeypadChannel():String? {
        val id=keypadChannel
        keypadChannel=null
        if(state==ZapState.NUMERIC_KEYPAD) state=ZapState.CLOSED
        return id
    }
    /** A number entered on the keypad opened its channel: the keypad closes without bringing the row back. */
    fun openedFromKeypad(id:String) {
        takeKeypadChannel()
        remember(id)
        a.closeKeypad()
    }

    /** The page behind is not rebuilt while the overlay is open. */
    fun holdRedraw():Boolean {
        if(!open) return false
        redraw=true
        return true
    }
    fun raise() { view?.bringToFront() }
    fun dataChanged() { if(open) view?.describe() }
    fun releaseKeys() {
        repeat.clear();okKey=0;backKey=0;numberKey=false
        if(state==ZapState.FAST_SCROLLING) state=ZapState.OPEN
    }
    fun pause() {
        dismiss()
        swallowed=null;guard=0
    }

    private fun step(delta:Int,fast:Boolean) {
        val shown=view ?: return
        val next=zapStep(shown.position,delta,shown.channels.size,a.prefs.getBoolean("zap_wrap",false))
        if(next.blocked) { shown.boundary(delta>0);return }
        if(fast) state=ZapState.FAST_SCROLLING else if(state==ZapState.FAST_SCROLLING) state=ZapState.OPEN
        shown.select(next.position,true,fast)
    }

    private fun confirmKey(code:Int)=code==KeyEvent.KEYCODE_DPAD_CENTER || code==KeyEvent.KEYCODE_ENTER || code==KeyEvent.KEYCODE_NUMPAD_ENTER

    fun key(e:KeyEvent):Boolean {
        val code=e.keyCode
        val down=e.action==KeyEvent.ACTION_DOWN
        swallowed?.let {(key,since)->if(key==code && since==e.downTime) {if(!down) swallowed=null;return true}}
        if(SystemClock.uptimeMillis()<guard && confirmKey(code)) return true
        if(!open) return false
        if(a.remote.opensZapping(e)) {
            // Only a press that starts here counts: the release of the opening press never arrives.
            if(down) { if(e.repeatCount==0) numberKey=true }
            else if(numberKey) { numberKey=false;if(!e.isCanceled) keypad() }
            return true
        }
        when {
            code==KeyEvent.KEYCODE_DPAD_LEFT || code==KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if(down) {
                    // A repeat that waited in the queue belongs to the past.
                    val fresh=e.repeatCount==0 || SystemClock.uptimeMillis()-e.eventTime<400
                    if(fresh && repeat.press(code,e.repeatCount,e.downTime,e.eventTime,a.prefs.getBoolean("zap_accel",true)))
                        step(if(code==KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1,e.repeatCount>0)
                } else {
                    repeat.release(code)
                    if(state==ZapState.FAST_SCROLLING) state=ZapState.OPEN
                }
            }
            code==KeyEvent.KEYCODE_DPAD_UP || code==KeyEvent.KEYCODE_DPAD_DOWN ->
                if(down && e.repeatCount==0 && jumps) step(if(code==KeyEvent.KEYCODE_DPAD_UP) -ZapRow.jump else ZapRow.jump,false)
            confirmKey(code) -> {
                if(down) {
                    if(e.repeatCount==0) { okKey=code;okDown=e.downTime }
                    else if(okKey==code && okDown==e.downTime && e.eventTime-okDown>=zapHoldOkMs) {
                        okKey=0;swallowed=code to e.downTime;keypad()
                    }
                } else if(okKey==code) { okKey=0;if(!e.isCanceled) launch() }
            }
            code==KeyEvent.KEYCODE_BACK || code==KeyEvent.KEYCODE_ESCAPE -> {
                if(down) { if(e.repeatCount==0) backKey=code }
                else if(backKey==code) { backKey=0;if(!e.isCanceled) close() }
            }
            code==KeyEvent.KEYCODE_MENU -> {}
            else -> {
                // Channel keys, digits and shortcuts keep their usual action; the overlay leaves first.
                val usual=code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 || code in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 ||
                    code==KeyEvent.KEYCODE_CHANNEL_UP || code==KeyEvent.KEYCODE_CHANNEL_DOWN || a.remote.safeKey(code)
                if(usual && down && e.repeatCount==0) dismiss()
                return false
            }
        }
        return true
    }
}
