package com.bspblueprint.aihelper
import com.bspblueprint.aihelper.web.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
class LabOthersTest {
    @Test fun live() {
        val out = StringBuilder()
        runBlocking {
            for (talk in listOf(listOf("I want to invest 25,000", "Any other stocks?", "another suggestion", "something else", "others"), listOf("Invest 5,000 in IT stocks", "another IT stock", "Any others?"), listOf("எந்த பங்கு வாங்கலாம்", "வேற பங்கு சொல்லு"))) {
                val earlier = mutableListOf<String>(); var last: PlanCard? = null
                out.append("=================\n")
                for (q in talk) {
                    val l = WebQuestion.of(q, earlier) as Lookup.Plan; val t = System.currentTimeMillis()
                    val f = Web.find(l.leaving(last)); earlier += q
                    out.append("> $q   $l  ${(System.currentTimeMillis() - t) / 1000.0} s\n${if ('ப' in q || 'ஷ' in q) f?.tamil else f?.text}\n${f?.plan?.toJson()?.let { "left ${it.get("left")} deep ${it.get("deep")} wait ${it.getJSONArray("wait").length()} out ${it.getJSONArray("out").length()} ${it.getJSONArray("notes")}" }}\n\n")
                    if (f?.plan != null) last = f.plan; kotlinx.coroutines.delay(45_000)
                }
            }
        }
        java.io.File("/tmp/others.txt").writeText(out.toString())
    }
}
