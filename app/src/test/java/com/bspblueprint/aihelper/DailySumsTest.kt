package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.daily.DailySums
import com.bspblueprint.aihelper.daily.DailySums.Step
import com.bspblueprint.aihelper.daily.Digits
import com.bspblueprint.aihelper.phone.PhoneNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class DailySumsTest {
    // Saturday, 26 December 2026, 10:56 AM in India
    private val now = PhoneNow(1_798_262_780_000, TimeZone.getTimeZone("Asia/Kolkata"), false)
    private fun told(s: Step?) = when (s) { null -> null; is Step.Say -> s.text; is Step.Ask -> "? ${s.text}" }
    private fun fits(want: String?, got: String?) = got == want || want != null && want.endsWith("*") && got?.startsWith(want.dropLast(1)) == true
    private fun all(vararg l: Pair<String, String?>) { val wrong = l.mapNotNull { (q, w) -> val g = told(DailySums.step(q, now)); if (fits(w, g)) null else "$q\n   wanted $w\n   got    $g" }; assertTrue(wrong.joinToString("\n", "\n"), wrong.isEmpty()) }

    @Test fun numbersAsWords() = mapOf(
        "ten lakh" to "1000000", "10 lakhs at 8.5%" to "1000000 at 8.5%", "two thousand four hundred between five" to "2400 between 5", "twenty five" to "25", "one hundred and twenty people" to "120 people", "1.5 crore" to "15000000", "10,000" to "10000",
        "eight point five percent" to "8.5 percent", "50k" to "50000", "5 kg" to "5 kg", "two lakh fifty thousand" to "250000", "twenty four hundred" to "2400", "10 லட்சம்" to "1000000", "ஐந்து பேர்" to "5 பேர்", "5 6" to "5 6", "from 3 to 4" to "from 3 to 4", "milk and eggs" to "milk and eggs",
        "twenty percent of three thousand" to "20 percent of 3000",
    ).forEach { (q, w) -> assertEquals(q, w, Digits.of(q)) }

    @Test fun loans() = all(
        "EMI for 10 lakh at 8.5% for 20 years" to "₹8,678 a month for 20 years. That is for ₹10,00,000 at 8.5% a year: you pay ₹20,82,776 in all, and ₹10,82,776 of it is interest.*",
        "What is the EMI on 5,00,000 at 9 percent interest for 5 years?" to "₹10,379 a month for 5 years.*", "home loan of 30 lakhs, 8.5%, 20 years, EMI" to "₹26,035 a month for 20 years.*", "calculate emi for ten lakh rupees at eight point five percent for twenty years" to "₹8,678 a month*",
        "What is the EMI for a 2 lakh loan at 12% for 18 months" to "₹12,196 a month for 1 year and 6 months.*", "EMI for 12000 at 0% for 12 months" to "₹1,000 a month for 1 year.*",
        "EMI for 10 lakh" to "? At what interest rate a year?", "calculate my EMI" to "? How much is the loan?", "EMI for 5 lakh at 9%" to "? For how many years?",
        "10 லட்சம் கடன் 8.5% வட்டி 20 வருஷம் EMI எவ்வளவு" to "மாதம் ₹8,678, 20 வருடம்.*",
        "What is EMI?" to null, "How do I reduce EMI at 100 MHz on my board?" to null, "EMI filter for a 5 V supply" to null, "Explain EMI" to null,
    )

    @Test fun aLoanInSteps() {
        var s = DailySums.step("EMI for 10 lakh", now) as Step.Ask
        s = DailySums.step("8.5", now, s.loan) as Step.Ask; assertEquals("For how many years?", s.text)
        assertTrue(told(DailySums.step("20 years", now, s.loan))!!.startsWith("₹8,678 a month")); assertTrue(told(DailySums.step("twenty", now, s.loan))!!.startsWith("₹8,678 a month"))
        assertEquals(null, DailySums.step("What is I2C?", now, s.loan))
        s = DailySums.step("calculate my EMI", now) as Step.Ask; s = DailySums.step("5 lakh", now, s.loan) as Step.Ask; assertEquals("At what interest rate a year?", s.text); assertTrue(told(DailySums.step("9 percent for 5 years", now, s.loan))!!.startsWith("₹10,379 a month"))
    }

    @Test fun bills() = all(
        "Split 2,400 between 5 people" to "₹480 each.", "split 2400 among 5" to "480 each.", "Split a bill of 1,000 rupees between three friends" to "About ₹333.33 each.", "divide 3000 by 4 people" to "₹750 each.", "split 1200 among 4 friends with 10% tip" to "₹330 each. With 10% on top the bill is ₹1,320.",
        "split the bill of two thousand four hundred between five" to "₹480 each.", "2400 split between 5" to "480 each.", "2400 ரூபாயை 5 பேருக்கு பிரி" to "ஒருவருக்கு ₹480.", "How do I split a string in C" to null, "split the kernel log into 3 files" to null,
    )

    @Test fun prices() = all(
        "20% off 1,500" to "₹1,200. 20% of ₹1,500 is ₹300.", "What is 1500 minus 20%?" to "1,200. 20% of 1,500 is 300.", "1500 plus 18% GST" to "₹1,770 in all. 18% of ₹1,500 is ₹270.", "18% GST on 1500" to "₹1,770 in all.*", "add 18 percent gst to 1,500 rupees" to "₹1,770 in all.*", "1500 with a 20% discount" to "₹1,200.*",
        "5% of 2 lakh" to "10,000.*", "3400 ல 15% எவ்வளவு" to "510. 3,400 இல் 15%.", "1500 ரூபாய்க்கு 20% தள்ளுபடி எவ்வளவு" to "₹1,200. 20% என்பது ₹300.",
        // these are for the sums that were there before
        "What is 15% of 3,400?" to null, "What percent is 45 of 180?" to null, "What is the total of 1,250, 2,300 and 450?" to null, "12 * 14" to null,
    )

    @Test fun units() = all(
        "Convert 5 feet 8 inches to cm" to "5 feet 8 inches is 172.72 centimetres.", "10 km in miles" to "10 kilometres is about 6.2137 miles.", "72 kg to pounds" to "72 kilograms is about 158.73 pounds.", "100 F to C" to "100°F is about 37.778°C.", "How many grams in 1 sovereign?" to "1 sovereign is 8 grams.*",
        "2 acres in cents" to "2 acres is 200 cents.", "1 ground in square feet" to "1 ground is 2,400 square feet.*", "172 cm in feet" to "172 centimetres is about 5.643 feet (5 feet 8 inches).", "Convert 50 ms to seconds." to "50 milliseconds is 0.05 seconds.", "how many minutes in 3 hours" to "3 hours is 180 minutes.", "32 psi to bar" to "32 psi is about 2.2063 bar.",
        "37 degrees celsius to fahrenheit" to "37°C is 98.6°F.", "how many feet are there in a mile" to "1 mile is 5,280 feet.", "60 mph in kmph" to "60 mph is about 96.561 km/h.", "10 km எத்தனை மைல்" to "10 kilometres = சுமார் 6.2137 miles.", "5 பவுன் எத்தனை கிராம்" to "5 sovereigns = 40 grams.*",
        "10 dollars to rupees" to null, "How many bytes in 1 KB" to null, "5 kg in cm" to null, "convert the dtb to dts" to null, "How many days in a leap year" to null, "1 gram of gold" to null, "1 sovereign gold price" to null, "set the clock to 100 MHz" to null,
    )

    @Test fun dates() = all(
        "How many days until 14 January?" to "19 days from today, until Thursday, 14 January 2027.", "how many days to Christmas" to "364 days from today, until Saturday, 25 December 2027.", "how many weeks are left till March 3rd" to "9 weeks and 4 days from today*", "days between 5 January and 3 March" to "57 days, from Tuesday, 5 January 2027 to Wednesday, 3 March 2027.",
        "How many days since 12 September 1989?" to "13,619 days, since Tuesday, 12 September 1989.", "what date is 45 days from today" to "Tuesday, 9 February 2027.", "What date is 3 weeks from now?" to "Saturday, 16 January 2027.", "what day is 14 January 2027" to "Thursday, 14 January 2027.", "which day is Feb 9" to "Tuesday, 9 February 2027.",
        "date after 90 days" to "Friday, 26 March 2027.", "how many days from 01/01/2027 to 31/03/2027" to "89 days, from Friday, 1 January 2027 to Wednesday, 31 March 2027.", "what day was 15 August 1947" to "Friday, 15 August 1947.", "what is the date next Friday" to null, "what date is next Friday" to "Friday, 1 January 2027.",
        "ஜனவரி 14 க்கு இன்னும் எத்தனை நாள் இருக்கு" to "இன்னும் 19 நாட்கள். ஜனவரி 14, 2027, வியாழக்கிழமை.", "How many days until 24 December?" to "363 days*", "how many days until 24 December 2026" to "That day is over: Thursday, 24 December 2026 was 2 days ago.",
        "what is the date today" to null, "What day is it" to null, "what day is tomorrow" to null, "How many days to learn Yocto" to null, "how many days are there in February" to null, "what is the time" to null, "When is Diwali" to "Thursday, 28 October 2027.", "When is Diwali 2030" to null,
    )

    @Test fun leavesTheRestAlone() = all(*listOf(
        "What is I2C?", "Correct this: split the bill between 5 people", "How do I load a kernel over TFTP in U-Boot?", "2 GB of RAM is enough?", "Which is better, 8 GB or 12 GB?", "What is the capital of France?", "Write a letter to my bank about 2 lakh", "set an alarm for 6 AM", "ITC share price", "1 gram 22 carat gold in Chennai", "gdb break main.c:42",
    ).filter { !it.startsWith("Correct") }.map { it to null }.toTypedArray())
}
