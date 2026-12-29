package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.daily.MarkdownTables
import com.bspblueprint.aihelper.daily.TableTalk
import com.bspblueprint.aihelper.daily.TableTalk.Step
import com.bspblueprint.aihelper.voice.SpokenText
import com.bspblueprint.aihelper.web.TableCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Loans month by month and the other tables. All amounts are made up. */
class TableTalkTest {
    private fun show(q: String, before: TableTalk.Loan? = null) = TableTalk.step(q, before).let { s -> s as? Step.Show ?: throw AssertionError("$q gives ${s?.let { it.toString() + " " + ((it as? Step.Say)?.text ?: (it as? Step.Ask)?.text) }}") }
    private fun cells(row: List<String>) = row.map { it.replace(",", "").toLongOrNull() ?: 0L }

    @Test fun aLoanIsWorkedOutUntilItIsClosed() {
        val months = TableTalk.schedule(600_000, 9.0, 25_000)!!
        assertEquals(TableTalk.Month(4500, 20_500, 579_500), months.first())
        assertEquals(27, months.size)
        assertEquals(0L, months.last().balance)
        assertEquals(600_000L, months.sumOf { it.principal })
        assertTrue(months.dropLast(1).all { it.paid == 25_000L })
        assertTrue(months.last().paid in 1L..25_000L)
        months.zipWithNext().forEach { (a, b) -> assertEquals(a.balance - b.principal, b.balance); assertEquals((a.balance * 9.0 / 1200).let { Math.round(it) }, b.interest) }
    }

    @Test fun anEmiThatNeverClosesTheLoan() {
        assertNull(TableTalk.schedule(1_000_000, 12.0, 10_000))
        assertNull(TableTalk.schedule(1_000_000, 12.0, 9_000))
        // closes, but only after more than fifty years
        assertNull(TableTalk.schedule(1_000_000, 12.0, 10_001))
        val s = TableTalk.step("loan of 10 lakh at 12% with EMI 9000, make a table") as Step.Say
        assertEquals("₹9,000 a month doesn't even cover the first month's interest of ₹10,000, so this loan would never close. The EMI has to be more than ₹10,000.", s.text)
    }

    @Test fun theQuestionWithItsSlipsAndCommas() {
        val s = show("The current outstanding loan balance is 600,000 at an interest rate of 9%, with a monthly EMI of 25,000. please make pricipal and interest in every month till loan closure")
        assertEquals(listOf("Month", "Interest", "Principal", "Balance"), s.table.columns)
        assertEquals(listOf("1", "4,500", "20,500", "5,79,500"), s.table.rows.first())
        assertEquals(28, s.table.rows.size)
        assertEquals("Total", s.table.rows.last()[0])
        assertEquals(600_000L, cells(s.table.rows.last())[2])
        assertEquals(cells(s.table.rows.last())[1], s.table.rows.dropLast(1).sumOf { cells(it)[1] })
        assertTrue(s.text, s.text.startsWith("The loan closes in 27 months (2 years and 3 months): 26 payments of ₹25,000 and a last one of ₹"))
    }

    @Test fun manyWaysOfAsking() {
        val first = show("loan 600000, 9%, emi 25000, show it month by month").table.rows
        listOf(
            "Loan balance 6 lakh, interest 9 percent, EMI 25000. Make a table",
            "I have a home loan of Rs. 6,00,000 at 9% and I pay 25,000 per month. Show the schedule till it closes",
            "outstanding 6L at 9% emi 25k principal and interest every month",
            "how long to close a loan of 6 lakh at 9 percent interest if EMI is 25000",
            "When will my loan of 600000 close? Interest 9%, EMI 25000",
            "give me the amortization table: loan amount 600000, rate 9, EMI 25000",
            "Balance on my car loan is 600000.\nRate 9%.\nEMI 25000.\nPut the breakup in a table.",
            "25000 emi, 600000 loan, 9% interest, month wise table please",
            "emi 25000 loan 600000 at 9%",
            "six lakh loan at nine percent with twenty five thousand emi, in table format",
            "6 லட்சம் கடன் 9% வட்டி மாதம் 25000 EMI, மாதம் மாதம் அசல் வட்டி அட்டவணை",
        ).forEach { q -> assertEquals(q, first.dropLast(1), show(q).table.rows.dropLast(1)) }
    }

    @Test fun aTermInPlaceOfAnEmi() {
        val s = show("show the repayment schedule for a loan of 5 lakh at 9% for 5 years")
        assertEquals(61, s.table.rows.size)
        assertEquals("0", s.table.rows[59][3])
        assertTrue(s.text, s.text.startsWith("The loan closes in 60 months (5 years): 59 payments of ₹10,380 and a last one of ₹"))
        assertEquals(5, show("yearly break up of a 5 lakh loan at 9% for 5 years").table.rows.size - 1)
        assertEquals("Year", show("loan 5 lakh 9% 5 years, year wise table").table.columns[0])
    }

    @Test fun severalTermsSideBySide() {
        val s = show("EMI table for a 5 lakh loan at 9% for 1 to 5 years")
        assertEquals(listOf("1", "2", "3", "4", "5"), s.table.rows.map { it[0] })
        assertEquals("10,379", s.table.rows[4][1])
        assertEquals(listOf("10", "15", "20"), show("compare in a table the emi of a 30 lakh loan at 8.5% for 10, 15 and 20 years").table.rows.map { it[0] })
    }

    @Test fun whatIsMissingIsAskedFor() {
        val a = TableTalk.step("make a table for my loan of 6 lakh till closure") as Step.Ask
        assertEquals("At what interest rate a year?", a.text)
        val b = TableTalk.step("9", a.loan) as Step.Ask
        assertEquals("What is the monthly EMI? Or tell me for how many years the loan runs.", b.text)
        assertEquals(27, show("25000", b.loan).table.rows.size - 1)
        assertEquals(36, show("3 years", b.loan).table.rows.size - 1)
        val c = TableTalk.step("make an emi table") as Step.Ask
        assertEquals("How much is the loan balance?", c.text)
        assertEquals(27, show("600000 at 9% with 25000 emi", c.loan).table.rows.size - 1)
        assertNull(TableTalk.step("what is I2C?", a.loan))
        assertNull(TableTalk.step("set an alarm for 7", a.loan))
        assertNull(TableTalk.step("open i2c 1", a.loan))
        assertEquals(27, show("it's 9 percent and the EMI is 25000", a.loan).table.rows.size - 1)
    }

    @Test fun whatIsSaidBackInTamil() {
        val s = show("6 லட்சம் கடன் 9% வட்டி 25000 EMI அட்டவணை")
        assertEquals("மாதம்", s.table.columns[0])
        assertTrue(s.text, s.text.startsWith("27 மாதத்தில்"))
    }

    @Test fun showItInATable() {
        val shown = show("loan 600000 at 9% emi 25000")
        listOf("show it in a table", "Table please", "in table format", "month wise", "can you put that in a table?", "show the schedule", "principal and interest every month till loan closure", "give me the break up").forEach { q -> assertNotNull(q, TableTalk.again(q, shown.loan, null)) }
        assertEquals("Year", (TableTalk.again("year wise", shown.loan, null) as Step.Show).table.columns[0])
        // without a loan that is remembered, the question before it is worked out again
        val again = TableTalk.again("show that in a table", null, "EMI for 5 lakh at 9% for 5 years") as Step.Show
        assertEquals(61, again.table.rows.size)
        assertNotNull(TableTalk.again("in a table", null, "SIP of 5000 a month for 10 years at 12%"))
        assertNull("not a calculation: the model's", TableTalk.again("show it in a table", null, "list three Linux distributions"))
        assertNull(TableTalk.again("show it in a table", null, null))
        assertNull(TableTalk.again("make a table of the planets", shown.loan, null))
    }

    @Test fun savingsAndInterest() {
        val sip = show("SIP of 5000 a month for 10 years at 12%, show in a table")
        assertEquals(10, sip.table.rows.size)
        assertTrue(sip.text, sip.text.startsWith("₹11,61,695 after 10 years"))
        val fd = show("fixed deposit of 1 lakh at 7% for 3 years in a table")
        assertEquals("1,23,144", fd.table.rows.last()[3])
        val ci = show("compound interest on 10000 at 10% for 3 years table")
        assertEquals(listOf("11,000", "12,100", "13,310"), ci.table.rows.map { it[3] })
        assertEquals(listOf("11,000", "12,000", "13,000"), show("simple interest table for 10000 at 10% for 3 years").table.rows.map { it[3] })
    }

    @Test fun timesTablesAndTotals() {
        val t = show("multiplication table of 17")
        assertEquals(listOf("17 × 10", "170"), t.table.rows.last())
        assertEquals(20, show("12 times table up to 20").table.rows.size)
        assertEquals(10, show("17 ஆம் வாய்ப்பாடு").table.rows.size)
        val l = show("make a table with total: rent 12000, food 8,500, travel 3000 and phone 500")
        assertEquals(listOf("Rent", "12,000"), l.table.rows[0])
        assertEquals(listOf("Total", "24,000"), l.table.rows.last())
        assertEquals(listOf("Total", "300"), show("my expenses milk 100 and eggs 200 in a table").table.rows.last())
    }

    @Test fun whatIsNotATableOfTheApps() {
        listOf(
            "EMI for 5 lakh at 9% for 5 years", "what will be the emi if I take a 25 lakh home loan for 20 years at 9 percent", "monthly EMI on 3.5 lakh personal loan at 11% for 3 years",
            "EMI for 10 lakh", "EMI for a car loan of 6 lakhs", "What is EMI?", "What is a loan amortization table?", "Should I prepay my loan of 6 lakh at 9% or invest?",
            "write a python script that prints an EMI table", "how to make an amortization table in excel", "make a table of Linux commands", "what is a partition table?",
            "show the routing table", "add a table for the timetable", "book a table for 2 at 8", "What's on my shopping list?", "set an alarm for 6 AM",
            "Compare I2C and SPI in a table", "what is 15% of 3400", "SIP of 5000 a month for 10 years at 12%", "How do I reduce EMI noise on my board at 100 MHz?",
        ).forEach { q -> assertNull(q, TableTalk.step(q)) }
        val extra = TableTalk.step("loan 6 lakh 9% emi 25000, and I pay extra 10000 every month, make a table") as Step.Say
        assertTrue(extra.text, extra.text.startsWith("I can't put extra or part payments"))
    }

    @Test fun aTableThatTheModelWrote() {
        val text = "Here they are:\n\n| Bus | Wires | Tool |\n|---|:---:|---|\n| **I2C** | 2 | `i2cdetect -l | head` |\n| SPI | 4 | spidev_test |\n\nBoth are common."
        assertTrue(MarkdownTables.has(text))
        val pieces = MarkdownTables.split(text)
        assertEquals(3, pieces.size)
        val t = (pieces[1] as MarkdownTables.Piece.Table).card
        assertEquals(listOf("Bus", "Wires", "Tool"), t.columns)
        assertEquals(listOf("I2C", "2", "i2cdetect -l | head"), t.rows[0])
        assertEquals(MarkdownTables.UNCHECKED, t.from)
        assertTrue(!MarkdownTables.has("a | b\njust words") && !MarkdownTables.has("ls | grep x\n---"))
        assertEquals(listOf(MarkdownTables.Piece.Words("No table here.")), MarkdownTables.split("No table here."))
    }

    @Test fun aTableIsNotReadAloud() {
        assertEquals(listOf("Here they are:", "The table is on the screen.", "Both are common."), SpokenText.sentences("Here they are:\n\n| Bus | Wires |\n|---|---|\n| I2C | 2 |\n\nBoth are common."))
    }

    @Test fun aTableIsKeptWithTheChat() {
        val t = show("loan 600000 at 9% emi 25000").table
        val back = TableCard.fromJson(t.toJson())
        assertEquals(t.rows, back.rows); assertTrue(back.figures && back.total)
        assertTrue(back.asText().startsWith("Month | Interest | Principal | Balance\n1 | 4,500 | 20,500 | 5,79,500"))
    }
}
