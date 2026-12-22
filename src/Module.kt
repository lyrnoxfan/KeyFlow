package io.lyrnox.keyflow

import android.content.*
import android.os.*
import android.util.Log
import android.view.KeyEvent
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam
import java.lang.reflect.Field

class Module:XposedModule() {
    private lateinit var contextField:Field
    private var ctx:Context?=null
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    @Volatile private var rules=Rules()
    private var engine=Gestures(rules) {}
    private val timer=Runnable { guarded { synchronized(this) { engine.tick(SystemClock.uptimeMillis()) } } }
    private val listener=SharedPreferences.OnSharedPreferenceChangeListener { prefs,_ -> handler.post { reload(prefs) } }
    @Volatile private var ready=false
    @Volatile private var volumeHook=false
    @Volatile private var powerHook=false
    @Volatile private var event="等待实体按键"
    @Volatile private var source="未读到配置"
    @Volatile private var powerComboSwallow=false
    private var applied=""
    private var events=0L
    private val receiver=object:BroadcastReceiver(){
        override fun onReceive(c:Context,i:Intent){
            if(i.action!=Config.SYNC || !isOrderedBroadcast) return
            try {
                val raw=i.getStringExtra("json")
                if(raw!=null) { require(raw.length<=4096); applyRules(raw,"直接同步") }
                val same=i.getStringExtra("expected")==applied
                setResult(1,"系统端 0.3 · 音量${if(volumeHook) "已挂接" else "失败"} · 电源${if(powerHook) "已挂接" else "失败"}\n${source} · ${rules.bindings.size} 条生效 · ${if(same) "与保存一致" else "配置不一致"}\n$event\n${Actions.last}",null)
            } catch(t:Throwable){ setResult(2,"同步异常 ${t.javaClass.simpleName}",null) }
        }
    }
    private fun note(text:String){ Log.i("KeyFlow",text); try { log(Log.INFO,"KeyFlow",text) } catch(_:Throwable) {} }
    private fun setup(owner:Any?) = guarded {
        val c=context(owner)
        handler.post { guarded {
            if(!ready) try {
                c.registerReceiver(receiver,IntentFilter(Config.SYNC),Config.SYNC,handler,Context.RECEIVER_EXPORTED)
                ready=true; note("Control ready, volume=$volumeHook power=$powerHook")
            } catch(t:Throwable){ note("Receiver ${t.javaClass.simpleName}") }
            if(prefs==null) try {
                prefs=getRemotePreferences("rules").also { it.registerOnSharedPreferenceChangeListener(listener); reload(it) }
            } catch(t:Throwable){ note("Preferences ${t.javaClass.simpleName}") }
        } }
    }
    private var prefs:SharedPreferences?=null
    private fun guarded(work:()->Unit) { try { work() } catch(t:Throwable) { event="异常 ${t.javaClass.simpleName}"; Log.e("KeyFlow","Fail open",t); note(event) } }
    private fun reload(p:SharedPreferences) = guarded { p.getString("json",null)?.let { if(it!=applied) applyRules(it,"框架读取") } }
    @Synchronized private fun applyRules(raw:String,origin:String) {
        val next=Config.parse(raw)
        handler.removeCallbacks(timer)
        engine=Gestures(next) { action -> ctx?.let { Actions.run(it,action) } }
        rules=next
        applied=raw; source=origin
        note("Loaded ${next.bindings.size} bindings via $origin")
    }
    private fun context(owner:Any?):Context = ctx ?: (contextField.get(owner) as Context).also { ctx=it }
    private fun ownerUser():Boolean = Class.forName("android.app.ActivityManager").getMethod("getCurrentUser").invoke(null)==0
    @Synchronized private fun volume(owner:Any?,e:KeyEvent):Boolean {
        if(e.deviceId<0) return false
        if(!ownerUser()) return false
        event="${++events} · 音量${if(e.keyCode==24) "+" else "−"} ${if(e.action==0) "按下" else "松开"}"
        if(!rules.wants(if(e.keyCode==24) "u" else "d")) return false
        val c=context(owner)
        if(e.isCanceled || c.getSystemService(android.media.AudioManager::class.java)?.mode!=0) {
            event+=" · 取消或通话中"; engine.reset(); handler.removeCallbacks(timer); return false
        }
        handler.removeCallbacks(timer)
        val eat=engine.key(if(e.keyCode==24) 1 else 2,e.action==KeyEvent.ACTION_DOWN,e.eventTime)
        if(engine.due!=Long.MAX_VALUE) handler.postAtTime(timer,engine.due)
        return eat
    }
    override fun onSystemServerStarting(param:SystemServerStartingParam) = guarded {
        note("System entry 0.3")
        val pwm=param.classLoader.loadClass("com.android.server.policy.PhoneWindowManager")
        contextField=pwm.getDeclaredField("mContext").apply { isAccessible=true }
        val i=Int::class.javaPrimitiveType!!
        for(name in listOf("systemReady","systemBooted")) guarded {
            hook(pwm.getDeclaredMethod(name)).intercept { chain ->
                val result=chain.proceed(); setup(chain.thisObject); result
            }
        }
        guarded {
        val queue=pwm.getDeclaredMethod("interceptKeyBeforeQueueing",KeyEvent::class.java,i)
        require(queue.returnType==i)
        hook(queue).intercept { chain ->
            var eat=false
            guarded {
                val e=chain.getArg(0) as KeyEvent
                if(e.keyCode==24 || e.keyCode==25) {
                    if(!ready && e.repeatCount==0 && e.action==0) setup(chain.thisObject)
                    eat=volume(chain.thisObject,e)
                } else if(e.keyCode==26) {
                    if(e.action==KeyEvent.ACTION_DOWN && !e.isCanceled) {
                        val combo=engine.comboKey()
                        val action=if(combo==null) null else rules.bindings[combo]
                        if(action!=null) {
                            powerComboSwallow=true
                            engine.cancelCombo()
                            event="组合键 · "+when(combo) { "cu"->"音量+ + 电源"; "cd"->"音量- + 电源"; else->"双音量 + 电源" }
                            Actions.run(context(chain.thisObject),action)
                            eat=true
                        }
                    } else if(e.action==KeyEvent.ACTION_UP && powerComboSwallow) {
                        powerComboSwallow=false
                        eat=true
                    }
                }
            }
            if(eat) 0 else chain.proceed()
        }
        volumeHook=true
        }
        try {
            val press=pwm.getDeclaredMethod("powerPress",Long::class.javaPrimitiveType!!,i,i)
            require(press.returnType==Void.TYPE)
            hook(press).intercept { chain ->
                var eat=false
                guarded {
                    val n=chain.getArg(1) as Int
                    val r=rules; val a=r.bindings["p$n"]
                    if(n in 1..3 && ownerUser()) {
                        event="电源 · ${n}击"
                        if(a==null || (n==1 && a=="sleep")) return@guarded
                        Actions.run(context(chain.thisObject),a)
                        // Keep single power press available even with replacement enabled.
                        eat=r.replace && n>1
                    }
                }
                if(eat) null else chain.proceed()
            }
            val max=pwm.getDeclaredMethod("getMaxMultiPressPowerCount")
            require(max.returnType==i)
            hook(max).intercept { chain -> maxOf(chain.proceed() as Int,rules.maxPower) }
            powerHook=true
        } catch(t:Throwable) { Log.w("KeyFlow","Power support incomplete",t) }
        note("Hooks volume=$volumeHook power=$powerHook")
    }
}
