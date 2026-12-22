import io.lyrnox.keyflow.*
fun main() {
    var passed=0
    fun verify(expected:String,vararg sequence:Int,replace:Boolean=true,bindings:Map<String,String> = mapOf("u1" to "A","u2" to "B","u3" to "C","dL" to "D","bL" to "E","b1" to "F")) {
        val out=mutableListOf<String>()
        val g=Gestures(Rules(bindings,replace=replace)) { out.add(it) }
        sequence.forEachIndexed { index,value ->
            if(index%2==0) {
                val time=sequence[index+1].toLong()
                if(value==0) g.tick(time) else if(value==9) g.reset() else check(g.key(kotlin.math.abs(value),value>0,time)==replace)
            }
        }
        check(out.joinToString()==expected) { "$expected vs $out" }; passed++
    }
    verify("A",1,0,-1,55,0,340)
    verify("",1,0,-1,55,0,334)
    verify("B",1,0,-1,50,1,120,-1,210,0,500)
    verify("C",1,0,-1,10,1,60,-1,80,1,100,-1,160)
    verify("D",2,0,2,100,0,550,0,600,-2,700)
    verify("E",1,0,2,105,0,655,-2,800,-1,910)
    verify("F",2,0,1,120,-2,180,-1,190)
    verify("volDown",2,0,-2,70)
    verify("",2,0,-2,70,replace=false)
    verify("",2,0,9,20,0,660)
    verify("A, volDown",1,0,-1,70,2,130,-2,210)
    verify("volUp, volUp",1,0,-1,40,1,140,-1,200,0,600,bindings=mapOf("u3" to "C"))
    verify("B",1,0,-1,55,1,150,-1,170,replace=false,bindings=mapOf("u2" to "B"))
    check(Rules(mapOf("p3" to "C")).maxPower==3)
    run {
        val out=mutableListOf<String>()
        val g=Gestures(Rules(mapOf("cu" to "R","cd" to "S","cb" to "T"),replace=true)) { out.add(it) }
        check(g.key(1,true,0) && g.comboKey()=="cu"); g.cancelCombo(); check(g.comboKey()==null)
        check(g.key(1,false,50))
        check(g.key(2,true,100) && g.comboKey()=="cd"); g.cancelCombo(); check(g.key(2,false,150))
        check(g.key(2,true,200) && g.comboKey()=="cd")
        check(g.key(1,true,250) && g.comboKey()=="cb"); g.cancelCombo()
        g.key(1,false,300); g.key(2,false,310); g.tick(1000)
        check(out.isEmpty()) { "combo consumed unexpected action: $out" }
        passed++
    }
    println("Passed $passed gesture traces and power-count check")
}
