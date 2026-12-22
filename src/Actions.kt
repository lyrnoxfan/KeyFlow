package io.lyrnox.keyflow

import android.app.KeyguardManager
import android.content.*
import android.hardware.camera2.*
import android.media.AudioManager
import android.os.*
import android.util.Log
import android.view.*

object Actions {
    @Volatile var last="暂无动作"
    // No worker until an action fires. Retire after a short idle period.
    private val worker=java.util.concurrent.ThreadPoolExecutor(0,1,8,java.util.concurrent.TimeUnit.SECONDS,
        java.util.concurrent.ArrayBlockingQueue<Runnable>(16),java.util.concurrent.ThreadPoolExecutor.DiscardPolicy())
    private val torchState=java.util.concurrent.ConcurrentHashMap<String,Boolean>()
    private var watching=false
    @Synchronized private fun torch(c:Context) {
        val cm=c.getSystemService(CameraManager::class.java)!!
        val id=cm.cameraIdList.first { val x=cm.getCameraCharacteristics(it)
            x[CameraCharacteristics.FLASH_INFO_AVAILABLE]==true && x[CameraCharacteristics.LENS_FACING]==CameraCharacteristics.LENS_FACING_BACK }
        if(!watching) {
            cm.registerTorchCallback(object:CameraManager.TorchCallback(){
                override fun onTorchModeChanged(cameraId:String,enabled:Boolean) { torchState[cameraId]=enabled }
            },Handler(Looper.getMainLooper()))
            watching=true
        }
        val on=torchState[id]!=true
        cm.setTorchMode(id,on); torchState[id]=on
    }
    private fun key(c:Context,code:Int) {
        val im=c.getSystemService(Context.INPUT_SERVICE)
        val inject=im.javaClass.getMethod("injectInputEvent",InputEvent::class.java,Int::class.javaPrimitiveType)
        val t=SystemClock.uptimeMillis()
        for(a in 0..1) check(inject.invoke(im,KeyEvent(t,t,a,code,0),0)==true)
    }
    @Suppress("DEPRECATION") fun run(c:Context,a:String) {
        worker.execute {
            val token=Binder.clearCallingIdentity()
            try {
                last="${Config.names[a]} · 正在执行"
                if(a in listOf("touch","recorder","settings","home","shot") && c.getSystemService(KeyguardManager::class.java)!!.isDeviceLocked) { last="${Config.names[a]} · 锁屏跳过"; return@execute }
                fun launch(i:Intent) = c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                val audio=c.getSystemService(AudioManager::class.java)!!
                when(a) {
                    "torch" -> torch(c)
                    "shot" -> key(c,KeyEvent.KEYCODE_SYSRQ)
                    "back" -> key(c,KeyEvent.KEYCODE_BACK)
                    "recent" -> key(c,KeyEvent.KEYCODE_APP_SWITCH)
                    "home" -> launch(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
                    "settings" -> launch(Intent(android.provider.Settings.ACTION_SETTINGS))
                    "camera" -> launch(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                    "recorder" -> launch(c.packageManager.getLaunchIntentForPackage("com.coloros.soundrecorder")!!)
                    "record" -> launch(Intent(a).setClassName(Config.APP,Config.APP+".SilentActivity").addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS))
                    "touch" -> launch(Intent(a).setClassName(Config.APP,Config.APP+".ActionActivity").addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK))
                    "play","prev","next" -> {
                        val code=when(a){"play"->85;"prev"->88;else->87}
                        for(v in 0..1) audio.dispatchMediaKeyEvent(KeyEvent(v,code))
                    }
                    "mute","volUp","volDown" -> audio.adjustVolume(when(a){"mute"->AudioManager.ADJUST_TOGGLE_MUTE;"volUp"->1;else->-1},AudioManager.FLAG_SHOW_UI)
                    "sleep" -> PowerManager::class.java.getMethod("goToSleep",Long::class.javaPrimitiveType).invoke(c.getSystemService(PowerManager::class.java),SystemClock.uptimeMillis())
                    "notify" -> c.getSystemService("statusbar").let { it.javaClass.getMethod("expandNotificationsPanel").invoke(it) }
                    "vibrate" -> c.getSystemService(Vibrator::class.java)!!.vibrate(VibrationEffect.createOneShot(55,180))
                }
                last="${Config.names[a]} · 调用已返回"
            } catch(t:Throwable) { last="${Config.names[a]} · ${t.javaClass.simpleName}"; Log.w("KeyFlow","Action failed: $a",t) } finally { Binder.restoreCallingIdentity(token) }
        }
    }
}
