package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.daily.DailyList
import com.bspblueprint.aihelper.daily.ListTalk
import com.bspblueprint.aihelper.daily.ListTalk.Do
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListTalkTest {
    private fun told(d: Do?) = when (d) { null -> null; is Do.New -> "new ${d.list}"; is Do.Add -> "add ${d.list ?: "-"}: ${d.items.joinToString("|")}"; is Do.Remove -> "off ${d.list ?: "-"}: ${d.items.joinToString("|")}"; is Do.Read -> "read ${d.list ?: "-"}"; is Do.Has -> "has ${d.list ?: "-"}: ${d.items.joinToString("|")}"; is Do.Clear -> "clear ${d.list ?: "-"}" }
    private fun all(vararg l: Pair<String, String?>, names: List<String> = emptyList(), recent: Boolean = false, technical: Boolean = false) {
        val wrong = l.mapNotNull { (q, w) -> val g = told(ListTalk.wish(q, names, recent, technical)); if (g == w) null else "$q\n   wanted $w\n   got    $g" }
        assertTrue(wrong.joinToString("\n", "${wrong.size} wrong:\n"), wrong.isEmpty())
    }

    @Test fun adding() = all(
        "Add milk to my shopping list" to "add Shopping: Milk", "add milk to the shopping list" to "add Shopping: Milk", "Add milk, eggs and bread to my shopping list." to "add Shopping: Milk|Eggs|Bread", "please add 2 kg rice to my list" to "add -: 2 kg rice", "Can you put tomatoes on the grocery list?" to "add Shopping: Tomatoes",
        "add milk to shopping list" to "add Shopping: Milk", "add milk in shopping list" to "add Shopping: Milk", "Hey Thunai, add some onions to my shopping list please" to "add Shopping: Onions", "put passport on my trip list" to "add Trip: Passport", "add The Hobbit to my books list" to "add Books: Hobbit",
        "add milk to my list" to "add -: Milk", "add milk to the list" to "add -: Milk", "write down soap on my shopping list" to "add Shopping: Soap", "add 1,5 litre oil to my shopping list" to "add Shopping: 1,5 litre oil", "Add to my shopping list: milk, eggs" to "add Shopping: Milk|Eggs", "on my shopping list, put sugar" to "add Shopping: Sugar", "add camera to a list called Goa trip" to "add Goa trip: Camera",
        // as someone says it who is still learning English
        "add milk in my shopping list" to "add Shopping: Milk", "adding milk to my shopping list" to "add Shopping: Milk", "please to add the milk in the shopping list" to "add Shopping: Milk",
    )

    @Test fun readingAndRemoving() = all(
        "What's on my shopping list?" to "read Shopping", "What is on my list" to "read -", "whats in my shopping list" to "read Shopping", "read my shopping list" to "read Shopping", "Show me my list" to "read -", "show my shopping list please" to "read Shopping", "read out my grocery list" to "read Shopping", "what is there in my shopping list" to "read Shopping", "my shopping list" to "read Shopping", "What do I have on my trip list" to "read Trip", "show my lists" to "read -",
        "Is there milk on my shopping list?" to "has Shopping: Milk",
        "Take milk off my shopping list" to "off Shopping: Milk", "remove milk from my shopping list" to "off Shopping: Milk", "delete the eggs from the list" to "off -: Eggs", "remove milk and eggs from my list" to "off -: Milk|Eggs", "cross off bread from my shopping list" to "off Shopping: Bread",
        "clear my shopping list" to "clear Shopping", "empty the shopping list" to "clear Shopping", "delete my trip list" to "clear Trip", "remove everything from my shopping list" to "clear Shopping", "clear the whole list" to "clear -",
    )

    @Test fun tamil() = all(
        "ஷாப்பிங் லிஸ்ட்ல பால் சேர்" to "add Shopping: பால்", "பால் ஷாப்பிங் லிஸ்ட்ல சேர்த்துடு" to "add Shopping: பால்", "ஷாப்பிங் லிஸ்ட்ல பால், முட்டை மற்றும் பிரட் சேர்க்கவும்" to "add Shopping: பால்|முட்டை|பிரட்", "மளிகை லிஸ்டில் தக்காளியைச் சேர்" to "add Shopping: தக்காளி",
        "என் லிஸ்ட்ல அரிசி add பண்ணு" to "add -: அரிசி", "shopping list ல milk add பண்ணு" to "add Shopping: Milk", "லிஸ்ட்ல என்ன இருக்கு" to "read -", "ஷாப்பிங் லிஸ்ட்ல என்ன இருக்கு?" to "read Shopping", "என் ஷாப்பிங் லிஸ்ட் படி" to "read Shopping",
        "ஷாப்பிங் லிஸ்ட்ல இருந்து பாலை எடுத்துடு" to "off Shopping: பாலை", "லிஸ்ட்ல இருந்து முட்டையை நீக்கு" to "off -: முட்டை", "ஷாப்பிங் லிஸ்ட்ல எல்லாத்தையும் நீக்கு" to "clear Shopping", "shopping list la milk add pannu" to "add Shopping: Milk", "shopping list la enna irukku" to "read Shopping",
        "ஷாப்பிங் லிஸ்ட்ல வெங்காயத்தை சேர்" to "add Shopping: வெங்காயம்",
    )

    @Test fun leavesTheRestAlone() = all(*listOf(
        "How do I add an element to a list in Python?", "add 5 to the linked list", "append an item to the list in Python", "What is a linked list?", "list the I2C buses", "Which Linux command lists the I2C buses?", "show the list of loaded modules", "Write a list of ideas for my channel", "make a list of 5 fruits", "Give me a list of movies", "add a to-do list app to my phone",
        "Correct this: add milk in my shopping list", "Translate to Tamil: add milk to my shopping list", "what is on my to-do list", "add the driver to the module list", "read the process list", "Is there a list of commands?", "Remind me to buy milk", "What is the price list of ITC", "add buy milk to my to-do list", "லிஸ்ட் என்றால் என்ன", "Don't add milk to my shopping list", "show my watch list", "open the playlist",
    ).map { it to null }.toTypedArray())

    @Test fun rightAfterwards() {
        all("and eggs too" to "add -: Eggs", "add bread" to "add -: Bread", "also some sugar" to "add -: Sugar", "remove milk" to "off -: Milk", "take off the eggs" to "off -: Eggs", "I bought milk" to "off -: Milk", "add bread and butter to it" to "add -: Bread|Butter", "பாலும் சேர்" to "add -: பால்",
            "What is I2C?" to null, "thanks" to null, "call Amma" to null, "And what is the time?" to null, "add 5 and 6?" to null, "remove the kernel module with rmmod and load it again" to null, recent = true)
        all("add bread" to null, "remove milk" to null, "and eggs too" to null)
        all("add 5 to the list" to null, "add milk to my list" to "add -: Milk", "add milk to the shopping list" to "add Shopping: Milk", technical = true)
    }

    @Test fun findsTheListAndTheThing() {
        val names = listOf("Shopping", "Goa trip", "Books")
        assertEquals("Goa trip", ListTalk.find("trip", names)); assertEquals("Shopping", ListTalk.find("shoping", names)); assertEquals("Books", ListTalk.find("book", names)); assertEquals(null, ListTalk.find("Friends", names))
        val l = DailyList("Shopping", listOf("2 litres of milk", "Eggs", "Brown bread", "White bread", "பால்").map { DailyList.Item(it) })
        assertEquals(listOf("2 litres of milk"), ListTalk.matches("Milk", l).map { it.text }); assertEquals(listOf("Eggs"), ListTalk.matches("egg", l).map { it.text }); assertEquals(2, ListTalk.matches("bread", l).size); assertEquals(listOf("பால்"), ListTalk.matches("பாலை", l).map { it.text }); assertTrue(ListTalk.matches("rice", l).isEmpty())
    }

    @Test fun says() {
        assertEquals("Added milk, eggs and bread to your shopping list.", ListTalk.added("Shopping", listOf("Milk", "Eggs", "Bread"), emptyList(), false, false)); assertEquals("Added passport to a new list, trip.", ListTalk.added("Trip", listOf("Passport"), emptyList(), true, false))
        assertEquals("Added eggs to your shopping list. Milk is already on it.", ListTalk.added("Shopping", listOf("Eggs"), listOf("Milk"), false, false)); assertEquals("Milk is already on your shopping list.", ListTalk.added("Shopping", emptyList(), listOf("Milk"), false, false))
        assertEquals("On your shopping list: milk and eggs.", ListTalk.read(listOf(DailyList("Shopping", listOf(DailyList.Item("Milk"), DailyList.Item("Eggs"), DailyList.Item("Bread", done = true)))), false)); assertEquals("Your shopping list is empty.", ListTalk.read(listOf(DailyList("Shopping", emptyList())), false))
        assertEquals("Took milk off your shopping list.", ListTalk.removed("Shopping", listOf("Milk"), emptyList(), false)); assertEquals("I don't see rice on your shopping list.", ListTalk.removed("Shopping", emptyList(), listOf("Rice"), false))
        assertEquals("பால்: ஷாப்பிங் லிஸ்டில் சேர்த்துவிட்டேன்.", ListTalk.added("Shopping", listOf("பால்"), emptyList(), false, true))
    }
}
