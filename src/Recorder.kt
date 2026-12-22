package io.lyrnox.keyflow

import android.Manifest.permission.*
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.*
import android.util.Log
import android.widget.Toast
import java.io.File
import java.util.concurrent.TimeUnit

/** 首次授权和 Root 触摸开关使用；实体键录音走 SilentActivity。 */
class ActionActivity:Activity() {
    private var started=false
    private fun allowedCaller():Boolean {
        val uid=if(Build.VERSION.SDK_INT>=34) launchedFromUid else (callingActivity?.let { packageManager.getApplicationInfo(it.packageName,0).uid } ?: -1)
        return uid==Process.SYSTEM_UID || uid==Process.myUid() || uid==0
    }
    override fun onCreate(b:Bundle?) {
        super.onCreate(b)
        if(!allowedCaller()) finish()
    }
    override fun onPostResume() {
        super.onPostResume()
        if(started || isFinishing) return
        started=true
        if(intent.action=="touch") {
            Thread {
                val ok=runCatching {
                    val p=ProcessBuilder("su","-c","if [ \"$(settings get system show_touches)\" = 1 ]; then settings put system show_touches 0; else settings put system show_touches 1; fi").start()
                    if(!p.waitFor(30,TimeUnit.SECONDS)) { p.destroy(); false } else p.exitValue()==0
                }.getOrDefault(false)
                runOnUiThread { Toast.makeText(this,if(ok) "已切换触摸显示" else "Root 动作失败",Toast.LENGTH_SHORT).show(); finish() }
            }.start(); return
        }
        if(intent.action!="record_setup") { finish(); return }
        val needed=listOf(RECORD_AUDIO,POST_NOTIFICATIONS).filter { checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED }
        if(needed.isNotEmpty()) requestPermissions(needed.toTypedArray(),1) else { toggle(this); finish() }
    }
    override fun onRequestPermissionsResult(code:Int,p:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,p,results)
        if(results.isNotEmpty() && results.all { it==0 }) toggle(this)
        else Toast.makeText(this,"录音需要麦克风与通知权限",Toast.LENGTH_LONG).show()
        finish()
    }
    companion object {
        fun toggle(c:Context) {
            if(Recorder.active) c.stopService(Intent(c,Recorder::class.java))
            else runCatching { c.startForegroundService(Intent(c,Recorder::class.java)) }.onFailure { Log.w("KeyFlow","Recorder start",it) }
        }
    }
}

/** 透明、无动画、不点亮屏幕；仅用于启动或停止录音服务，不绘制任何内容。 */
class SilentActivity:Activity() {
    override fun onCreate(b:Bundle?) {
        super.onCreate(b)
        val uid=if(Build.VERSION.SDK_INT>=34) launchedFromUid else (callingActivity?.let { packageManager.getApplicationInfo(it.packageName,0).uid } ?: -1)
        if(uid!=Process.SYSTEM_UID && uid!=Process.myUid() && uid!=0) { finish(); return }
        var hold=false
        if(intent.action=="record") {
            val missing=listOf(RECORD_AUDIO,POST_NOTIFICATIONS).filter { checkSelfPermission(it)!=PackageManager.PERMISSION_GRANTED }
            if(missing.isEmpty()) {
                hold=!Recorder.active
                ActionActivity.toggle(this)
            }
            else notifyPermission()
        }
        if(hold) window.decorView.postDelayed({ finish() },900) else finish()
        @Suppress("DEPRECATION") overridePendingTransition(0,0)
    }
    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION") overridePendingTransition(0,0)
    }
    private fun notifyPermission() {
        try {
            val nm=getSystemService(NotificationManager::class.java)!!
            nm.createNotificationChannel(NotificationChannel("status","录音权限提示",NotificationManager.IMPORTANCE_DEFAULT))
            val open=PendingIntent.getActivity(this,0,Intent(this,Main::class.java),PendingIntent.FLAG_IMMUTABLE)
            nm.notify(8,Notification.Builder(this,"status").setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("KeyFlow 录音尚未就绪").setContentText("点此打开 KeyFlow 授予麦克风与通知权限").setContentIntent(open).setAutoCancel(true).build())
        } catch(t:Throwable) { Log.w("KeyFlow","Permission notice",t) }
    }
}

class Recorder:Service() {
    companion object { @Volatile var active=false }
    private var mic:MediaRecorder?=null
    private var output:File?=null
    override fun onBind(i:Intent?)=null
    override fun onStartCommand(i:Intent?,flags:Int,id:Int):Int {
        if(i?.action=="stop") { stopSelf(); return START_NOT_STICKY }
        if(active) return START_NOT_STICKY
        try {
            val nm=getSystemService(NotificationManager::class.java)!!
            nm.createNotificationChannel(NotificationChannel("rec","录音状态",NotificationManager.IMPORTANCE_LOW))
            val stop=PendingIntent.getService(this,0,Intent(this,Recorder::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
            startForeground(7,Notification.Builder(this,"rec").setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("KeyFlow 正在录音").setContentText("点此停止并保存").setContentIntent(stop).setOngoing(true).setUsesChronometer(true).build())
            val file=File(filesDir,"KF-${System.currentTimeMillis()}.m4a"); output=file
            mic=MediaRecorder(this)
            mic!!.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC); setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC); setOutputFile(file); prepare(); start()
            }
            active=true
            Log.i("KeyFlow","Recording started")
        } catch(t:Exception) { Log.w("KeyFlow","Recording failed",t); stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        val ok=active && runCatching { mic!!.stop() }.isSuccess
        active=false; runCatching { mic?.release() }.onFailure { Log.w("KeyFlow","Recorder release",it) }
        if(ok) Log.i("KeyFlow","Recording saved ${output?.name}") else output?.delete()
        super.onDestroy()
    }
}
