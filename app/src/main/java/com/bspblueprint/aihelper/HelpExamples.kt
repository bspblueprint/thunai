package com.bspblueprint.aihelper

/** The example questions on the Help page. A tap puts one into the box, to be changed before it is sent. The names in them are made up. */
internal object HelpExamples {
    /** [about] is what has to be known before it is asked, and null for most. */
    class Example(val text: String, val about: String? = null)
    class Group(val title: String, val examples: List<Example>)

    private fun e(text: String, about: String? = null) = Example(text, about)

    val groups = listOf(
        Group("Your day", listOf(
            e("What's on my calendar tomorrow?"),
            e("Set an alarm for 6 AM"),
            e("Remind me to call the bank tomorrow at 5 PM"),
            e("Add milk to my shopping list"),
            e("Remember that the spare key is with Ravi", "Later, ask \u201cWho has the spare key?\u201d"),
        )),
        Group("English and Tamil", listOf(
            e("Let's practise English"),
            e("Correct my English: I am having two brothers."),
            e("Make this professional: send me the file fast."),
            e("Translate to Tamil: The meeting is at 10 AM tomorrow."),
            e("இன்னைக்கு என்ன மீட்டிங் இருக்கு"),
        )),
        Group("Maths and loans", listOf(
            e("Solve x/3 + (x + 2)/4 = 5"),
            e("EMI for 5 lakh at 9% for 5 years"),
            e("Loan balance 6 lakh at 9% with EMI 25,000, month by month till closure", "Shown as a table"),
        )),
        Group("Stocks and money", listOf(
            e("ITC share price and fundamentals"),
            e("Compare ITC and HUL", "Side by side in a table"),
            e("IT stocks with P/E below 25 sorted by dividend yield", "Needs your Tickertape account"),
            e("Review my portfolio", "Needs your shares: from Tickertape, or added in Settings, Shares"),
            e("I want to invest 25,000 today"),
            e("1 gram 22 carat gold in Chennai"),
        )),
        Group("Linux and code", listOf(
            e("Which Linux command lists the I2C buses?"),
            e("Write a shell loop that renames all .txt files."),
        )),
        Group("Phone", listOf(
            e("Open YouTube"),
            e("Torch on"),
            e("Call Amma", "Opens the dialer. You press the call button."),
            e("What is the processor in this mobile?"),
        )),
    )
}
