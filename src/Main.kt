package io.lyrnox.keyflow

import android.app.Activity
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.os.Bundle
import android.webkit.*
import android.widget.Toast
import io.github.libxposed.service.*
import org.json.*
import java.io.File

class Main:Activity() {
    companion object {
        @Volatile private var framework:XposedService?=null
        private val listener=object:XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(s:XposedService) { framework=s }
            override fun onServiceDied(s:XposedService) { framework=null }
        }
        init { XposedServiceHelper.registerListener(listener) }
    }
    private lateinit var web:WebView
    private val prefs by lazy { getSharedPreferences("rules",MODE_PRIVATE) }
    private var export:String?=null
    private val pattern=Regex("KF-[0-9]+\\.m4a")
    private var request=0
    private fun probe(raw:String?=null) = runOnUiThread {
        if(isDestroyed) return@runOnUiThread
        val id=++request
        fun show(text:String){ if(id==request && !isDestroyed) web.evaluateJavascript("document.getElementById('diag').textContent="+JSONObject.quote(text),null) }
        val i=Intent(Config.SYNC).setPackage("android").addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY or Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra("expected",prefs.getString("json",""))
        if(raw!=null) i.putExtra("json",raw)
        show("正在确认系统端…")
        var done=false
        try {
            sendOrderedBroadcast(i,null,object:BroadcastReceiver(){
                override fun onReceive(c:Context,i:Intent){
                    done=true; show(resultData ?: "系统端未回执。覆盖升级后需重启一次，再按音量键并刷新。")
                }
            },null,0,null,null)
            web.postDelayed({ if(!done) show("系统端未及时回执，请刷新") },3500)
        } catch(t:Exception){ show("回执请求失败 ${t.javaClass.simpleName}") }
    }
    private inner class Bridge {
        @JavascriptInterface fun checkHooks(){ probe() }
        @JavascriptInterface fun read():String {
            val s=framework
            val info=runCatching { if(s==null) "未连接框架" else "${s.frameworkName} · API ${s.apiVersion} · ${if(s.scope.any { it=="android" || it=="system" }) "已选系统作用域" else "请核对系统作用域"}" }.getOrDefault("框架状态未知")
            return JSONObject().put("state",info).put("names",JSONObject(Config.names)).put("raw",prefs.getString("json","")).put("files",JSONArray(filesDir.list().orEmpty().filter { pattern.matches(it) }.sortedDescending().drop(if(Recorder.active) 1 else 0))).toString()
        }
        @JavascriptInterface fun save(raw:String):String = try {
            Config.parse(raw)
            check(prefs.edit().putString("json",raw).commit())
            val s=framework
            val ok=s!=null && runCatching { s.getRemotePreferences("rules").edit().putString("json",raw).putLong("rev",System.currentTimeMillis()).commit() }.getOrDefault(false)
            probe(raw)
            if(ok) "已写入框架，请查看系统端回执" else "本地已存，框架写入失败。重启后可能恢复旧规则。"
        } catch(t:Exception) { "保存失败，请检查参数" }
        @JavascriptInterface fun export(name:String) { if(pattern.matches(name)) runOnUiThread {
            export=name; startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/mp4").putExtra(Intent.EXTRA_TITLE,name),2)
        } }
        @JavascriptInterface fun testRecord() { runOnUiThread { startActivity(Intent(this@Main,ActionActivity::class.java).setAction("record_setup")) } }
    }
    override fun onCreate(b:Bundle?) {
        super.onCreate(b); export=b?.getString("export")
        web=WebView(this); setContentView(web)
        web.setOnApplyWindowInsetsListener { v,insets -> val p=insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout()); v.setPadding(p.left,p.top,p.right,p.bottom); insets }
        web.setBackgroundColor(0xff101619.toInt())
        web.settings.apply { javaScriptEnabled=true; allowFileAccess=false; allowContentAccess=false; blockNetworkLoads=true }
        web.webViewClient=object:WebViewClient(){ override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest)=true }
        web.addJavascriptInterface(Bridge(),"KF")
        web.loadDataWithBaseURL("https://keyflow.invalid/",assets.open("index.html").bufferedReader().use { it.readText() },"text/html","utf-8",null)
    }
    override fun onResume() { super.onResume(); web.evaluateJavascript("window.refresh && refresh()",null) }
    override fun onDestroy() { web.destroy(); super.onDestroy() }
    override fun onSaveInstanceState(b:Bundle) { b.putString("export",export); super.onSaveInstanceState(b) }
    override fun onActivityResult(req:Int,result:Int,data:Intent?) {
        super.onActivityResult(req,result,data)
        val name=export ?: return; val uri=data?.data ?: return
        if(req==2 && result==RESULT_OK && pattern.matches(name)) Thread {
            val ok=runCatching { contentResolver.openOutputStream(uri)!!.use { out -> File(filesDir,name).inputStream().use { it.copyTo(out) } } }.isSuccess
            runOnUiThread { Toast.makeText(this,if(ok) "已导出" else "导出失败",Toast.LENGTH_SHORT).show() }
        }.start()
    }
}
