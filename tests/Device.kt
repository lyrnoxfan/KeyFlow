import io.lyrnox.keyflow.*
fun main(){
    val out=mutableListOf<String>()
    val r=Rules(mapOf("u1" to "volUp","d1" to "volDown","p1" to "sleep","u2" to "torch","p2" to "torch","b1" to "camera"),replace=true)
    val g=Gestures(r){out.add(it)}
    fun tap(t:Long){check(g.key(1,true,t));check(g.key(1,false,t+55))}
    tap(100);tap(300);check(out==listOf("torch"));tap(600);g.tick(935)
    g.key(2,true,1000);g.key(1,true,1080);g.key(2,false,1140);g.key(1,false,1190)
    check(out==listOf("torch","volUp","camera") && r.maxPower==2)
    val combo=Rules(mapOf("cu" to "record","cd" to "torch","cb" to "camera"),replace=true)
    val cg=Gestures(combo){}
    check(cg.key(1,true,100) && cg.comboKey()=="cu")
    cg.cancelCombo(); check(cg.key(1,false,160) && cg.comboKey()==null)
    println("Six-binding regression passed: $out")
}
