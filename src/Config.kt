package io.lyrnox.keyflow

import org.json.JSONObject

object Config {
    const val APP="io.lyrnox.keyflow"
    const val SYNC="$APP.SYNC"
    val names=linkedMapOf("torch" to "开关手电筒", "shot" to "系统截图", "record" to "开始 / 停止录音", "recorder" to "打开真我录音机", "camera" to "打开相机", "play" to "播放 / 暂停", "prev" to "上一首", "next" to "下一首", "mute" to "切换静音", "volUp" to "音量增加", "volDown" to "音量减少", "home" to "返回桌面", "back" to "返回", "recent" to "最近任务", "notify" to "展开通知", "settings" to "系统设置", "sleep" to "关闭屏幕", "vibrate" to "短振动 · 测试", "touch" to "显示触摸位置开关 · Root")
    fun parse(raw:String):Rules {
        val o=JSONObject(raw); val m=o.getJSONObject("map"); val b=mutableMapOf<String,String>()
        for(k in m.keys()) {
            require(k in listOf("u1","u2","u3","uL","d1","d2","d3","dL","b1","bL","p1","p2","p3","cu","cd","cb"))
            val a=m.getString(k); require(a in names); b[k]=a
        }
        val gap=o.getInt("gap"); val hold=o.getInt("hold")
        require(gap in 160..500 && hold in 300..1500)
        return if(o.getBoolean("enabled")) Rules(b,gap,hold,o.getBoolean("replace")) else Rules()
    }
}
