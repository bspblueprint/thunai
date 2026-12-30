package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.voice.TongueRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What the two models really wrote for the same sound: recordings of FLEURS and SVQ, and sentences said by a computer voice. */
class TongueRuleTest {
    companion object { val rule by lazy { TongueRule(File("src/main/assets/tongue.tsv").bufferedReader()) } }

    @Test fun tamilIsKnown() {
        listOf(
            "எந்த ஆண்டில் இந்திய மக்கள் வதந்திகளை பாடுகிறார்கள்" to "In the handle in the mukal were negligal.",
            "பங்களாதேஷைச் சேர்ந்த சல்லீ முலா கான் எழுதிய முதல் புத்தகம் எது" to "Bangladesi share the Salimul Khan Yedi Mudal Putaham Yedu.",
            "அதே வரிசையில் ஆண்கள் முழங்கால்களை மறைக்கும் கால் சட்டை அணிய வேண்டும்" to "A day where is he Long Mulani Maricum calcity any window?",
            "ஸ்பரிங் போக்ஸை பொறுத்தவரை அது ஐந்து போட்டிகளில் தோல்வியடைந்தது" to "Spring Book say Porter other girl told me it.",
            "கனல் மாற்றியோல் என்றால் என்ன" to "Conal Martule, Endrol En.",
            // English words in it, and an English model that makes English of the rest
            "யூ டிூ ஓபன் பண்ணு" to "You would you won't punle",
            "அம்மாவுக்கு கால் பண்ணு" to "Amawakar Panda.",
            "நன்றி" to "",
        ).forEach { (ta, en) -> assertTrue(ta, rule.isTamil(ta, en)) }
    }

    @Test fun englishIsKnownThoughItComesInTamilLetters() {
        listOf(
            "வென் டுூ சில்ட்ரன் ்டா டூ ட்டன் மெமரிீஸ்" to "When do children start to write in memories?",
            "வெட்ச ஸ்பீசிஸ் ஆப் மாஸ்கெட் ஆ கேரி மலேரியா" to "With species of mosquito carry malaria.",
            "வாட் இஸ் த டெவைை்ட்ரே" to "What is the device tree?",
            "ஹவ் யூ ஐ ஸ்டார் இன்வெஸ்டிங் இன் இந்த ஸ்டாக் மார்க்கெட்" to "How do I start investing in the stock market?",
            "சர சேமிழர் புட்ஹன் மைன்யூஸ்" to "Set a timer for ten minutes.",
        ).forEach { (ta, en) -> assertFalse(en, rule.isTamil(ta, en)) }
        assertFalse(rule.isTamil("", "Okay.")); assertFalse(rule.isTamil("", ""))
    }
}
