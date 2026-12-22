package io.lyrnox.keyflow

// No Android dependencies. Deadlines use uptimeMillis, never wall time.
data class Rules(val bindings: Map<String,String> = emptyMap(), val gap:Int=280,
                 val hold:Int=550, val replace:Boolean=false) {
    val maxPower = (3 downTo 1).firstOrNull { "p$it" in bindings } ?: 1
    fun wants(k:String) = bindings.keys.any { it.startsWith(k) || it.startsWith("b") || it.startsWith("c") }
}
class Gestures(private val r:Rules, private val emit:(String)->Unit) {
    private var held=0
    private var kind=""
    private var count=0
    private var downAt=0L
    private var done=false
    var due=Long.MAX_VALUE
        private set
    private fun finish(suffix:String) {
        val action=r.bindings[kind+suffix]
        if(action!=null) emit(action)
        else if(r.replace && kind!="b") repeat(count.coerceAtLeast(1)) { emit(if(kind=="u") "volUp" else "volDown") }
        else if(r.replace && kind=="b") { emit("volUp"); emit("volDown") }
        done=true; count=0; due=Long.MAX_VALUE
    }
    fun tick(now:Long) {
        if(now<due) return
        if(held==0) finish(count.toString())
        else if(kind+"L" in r.bindings) finish("L")
        else finish("1")
    }
    fun reset() { held=0; count=0; done=false; due=Long.MAX_VALUE }
    /** 音量键仍按住且尚未触发任何手势时，返回可用的电源组合键。 */
    fun comboKey():String? = if(held!=0 && !done) when(held) { 1->"cu"; 2->"cd"; 3->"cb"; else->null } else null
    /** 组合键已接管，保留 held 让随后到来的松开事件被替换模式吞掉。 */
    fun cancelCombo() { count=0; done=true; due=Long.MAX_VALUE }
    fun key(bit:Int,down:Boolean,now:Long):Boolean {
        tick(now)
        val k=if(bit==1) "u" else "d"
        if(!r.wants(k)) return false
        if(down) {
            if(held and bit != 0) return r.replace
            if(held!=0) {
                if(!done && now-downAt<=120 && ("b1" in r.bindings || "bL" in r.bindings || "cb" in r.bindings)) {
                    kind="b"; held=3; count=0; due=now+r.hold; return r.replace
                }
                return false
            }
            if(count!=0 && k!=kind) finish(count.toString())
            kind=k; held=bit; done=false; downAt=now; due=now+r.hold
        } else {
            if(held and bit==0) return false
            held=held and bit.inv()
            if(!done) {
                count++
                if((count+1..3).any { kind+it in r.bindings }) due=now+r.gap
                else finish(count.toString())
            }
        }
        return r.replace
    }
}
