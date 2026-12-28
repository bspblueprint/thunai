package com.bspblueprint.aihelper.commands

/**
 * Short forms of embedded Linux work and of everyday life, with what they stand for. A small model makes these up: asked what DMA is, it wrote "Design and Manufacturing Automation".
 * "What is DMA?" is answered from here at once; with other questions about one of them, its full form goes to the model. A plain rule, free of Android.
 */
object Terms {
    private class Term(val short: String, val full: String, val what: String)

    // short form | full form | one or two plain sentences
    private val all = """
        DMA|direct memory access|A controller copies data between memory and a device by itself, so the processor is free meanwhile and only gets an interrupt at the end.
        BSP|board support package|It is the software that makes an operating system run on one particular board: the boot loader, the kernel with its device tree and drivers, and the settings to build them.
        I2C|inter-integrated circuit|It is a bus with two wires, SDA for data and SCL for the clock. A controller talks to many chips on it, each with its own address.
        SPI|serial peripheral interface|It is a fast bus with a clock (SCLK), a line for each direction (MOSI and MISO) and a chip select line for each device.
        UART|universal asynchronous receiver-transmitter|It sends data one bit after another over TX and RX without a clock, so both sides must be set to the same baud rate. The serial console of a board uses it.
        GPIO|general-purpose input/output|It is a pin that software can read, or set high or low.
        PWM|pulse-width modulation|A pin is switched on and off quickly, and the share of the time it is on sets the power, for example the brightness of a backlight.
        IRQ|interrupt request|A device uses it to tell the processor that it needs attention. The kernel then runs the handler for it.
        ISR|interrupt service routine|It is the function that runs when an interrupt comes. It should be short, and must not sleep.
        MMU|memory management unit|It turns the virtual addresses of programs into physical ones, and keeps programs apart from each other.
        MPU|memory protection unit|It guards areas of memory on small processors, without translating addresses as an MMU does.
        TLB|translation lookaside buffer|It keeps the newest translations from virtual to physical addresses, so that the MMU needn't walk the page tables each time.
        MMIO|memory-mapped input/output|The registers of a device appear at memory addresses, and are read and written like memory.
        DTS|device tree source|It is a text file that describes the hardware of a board for the kernel. The compiler dtc turns it into a DTB.
        DTB|device tree blob|It is the compiled device tree, which the boot loader hands to the kernel.
        SPL|secondary program loader|It is the small first stage of U-Boot. It sets up the DRAM and loads the full U-Boot into it.
        TF-A|Trusted Firmware-A|It is Arm's reference for secure firmware. Its parts BL1, BL2 and BL31 run before U-Boot.
        ATF|Arm Trusted Firmware|It is the older name of Trusted Firmware-A (TF-A), the secure firmware that runs before U-Boot.
        JTAG|Joint Test Action Group|The name stands for the interface that this group made: with a probe on it one can stop a processor, step through code and read registers.
        SoC|system on a chip|It is one chip that holds the processor, and also controllers for memory, storage, USB, network and more.
        FPGA|field-programmable gate array|It is a chip whose logic can be programmed after it was made.
        PMIC|power management integrated circuit|It is the chip that makes and switches the supply voltages of a board, in the right order.
        RTOS|real-time operating system|It guarantees that a task runs within a known time. FreeRTOS and Zephyr are examples.
        HAL|hardware abstraction layer|It hides the details of the hardware behind the same functions for each board.
        CAN|controller area network|It is a robust two-wire bus for short messages, used in cars and machines.
        PCIe|Peripheral Component Interconnect Express|It is a fast serial link to devices such as network cards and SSDs. Its width is given in lanes, such as x1 or x4.
        eMMC|embedded MultiMediaCard|It is flash storage with its own controller, soldered on the board.
        NAND|not-and|The logic gate gives its name to a kind of flash memory that is read in pages and erased in blocks.
        MTD|memory technology device|It is the part of Linux that handles raw flash chips.
        DRAM|dynamic random access memory|It is the main memory of a board. It loses its content without power, and must be refreshed all the time.
        SRAM|static random access memory|It is fast memory that needs no refresh, and is used for caches and for the first boot stage.
        ROM|read-only memory|What is in it stays without power. The boot ROM of a chip holds the first code that runs.
        RAM|random access memory|It is the working memory of a phone or computer. Running programs are kept in it, and it is empty again after a restart.
        CPU|central processing unit|It is the main processor, which runs the instructions of programs.
        GPU|graphics processing unit|It does many simple sums at the same time, for pictures and also for AI models.
        NPU|neural processing unit|It is a processor made for AI models.
        TPU|tensor processing unit|It is Google's processor for AI models. A small one is in Pixel phones.
        KVM|Kernel-based Virtual Machine|It is the part of Linux that runs virtual machines with the help of the processor.
        ELF|Executable and Linkable Format|It is the file format of programs, libraries and object files in Linux.
        ABI|application binary interface|It sets how compiled programs work together: which registers hold arguments, and how data is laid out.
        API|application programming interface|It is the set of functions or requests by which one program uses another.
        IDE|integrated development environment|It is a program to write, build and debug code in one place.
        SSH|Secure Shell|It gives a protected command line on another computer over the network.
        NFS|Network File System|It lets a computer use the files of another one over the network. Boards often boot with their root filesystem on it.
        TFTP|Trivial File Transfer Protocol|It is a very simple way to load files over the network. U-Boot loads kernels with it.
        MAC address|media access control address|It is the hardware address of a network interface, six bytes long.
        DHCP|Dynamic Host Configuration Protocol|It gives each device its IP address when it joins a network.
        DNS|Domain Name System|It turns names such as example.com into IP addresses.
        IP address|Internet Protocol address|It is the number by which a device is reached in a network.
        USB|Universal Serial Bus|It connects devices with a cable, and can supply them with power.
        LLM|large language model|It is an AI model that writes text one piece at a time, after learning from a large amount of text.
        SIP|systematic investment plan|A fixed amount goes into a mutual fund at regular times, mostly each month.
        NAV|net asset value|It is the value of one unit of a mutual fund, worked out after each market day.
        EMI|equated monthly instalment|It is the fixed amount that is paid back for a loan each month. In electronics it is electromagnetic interference.
        FD|fixed deposit|Money stays in a bank for a set time, at an interest rate that is fixed at the start.
        RD|recurring deposit|A fixed amount is paid into a bank each month, at an interest rate that is fixed at the start.
        SWP|systematic withdrawal plan|A fixed amount is taken out of a mutual fund at regular times.
        ELSS|equity-linked savings scheme|It is a mutual fund that invests in shares, with money locked in for three years. It counts for the tax deduction under section 80C in the old tax regime.
        PPF|Public Provident Fund|It is a savings scheme of the Indian government that runs for 15 years.
        EPF|Employees' Provident Fund|It is a retirement fund into which an employee and the employer pay each month.
        NPS|National Pension System|It is a pension scheme in India whose money goes into shares and bonds.
        ETF|exchange-traded fund|It is a fund that follows an index or a price such as gold's, and is bought and sold like a share.
        IPO|initial public offering|A company sells its shares to the public for the first time.
        GST|goods and services tax|It is India's tax on most goods and services.
        TDS|tax deducted at source|The one who pays, such as an employer or a bank, keeps back the tax and gives it to the government.
        PAN|permanent account number|It is the ten-character number that India's Income Tax Department gives to a taxpayer.
        KYC|know your customer|A bank or fund checks with documents who a customer is.
        UPI|Unified Payments Interface|It is India's system for paying from one bank account to another at once by phone.
        NEFT|National Electronic Funds Transfer|It sends money from one Indian bank account to another, in batches every half hour.
        RTGS|real-time gross settlement|It sends large amounts, from ₹2 lakh, from one Indian bank account to another at once.
        IFSC|Indian Financial System Code|It is the code of a bank branch, with eleven characters, needed for sending money.
        ATM|automated teller machine|It gives out cash and shows an account's balance.
        OTP|one-time password|It is a code that works only once, for a sign-in or a payment. Never tell it to anyone.
        ROE|return on equity|It is a company's profit in a year as a percentage of the shareholders' money in it.
        ROCE|return on capital employed|It is a company's operating profit as a percentage of all the money it works with, also what it borrowed.
        EPS|earnings per share|It is a company's profit divided by the number of its shares.
        NIFTY|National Stock Exchange Fifty|NIFTY 50 is the index of 50 large companies on India's National Stock Exchange. It shows how the market as a whole moves.
        NSE|National Stock Exchange of India|It is India's largest stock exchange. Its main index is the NIFTY 50.
        BSE|Bombay Stock Exchange|It is Asia's oldest stock exchange. Its main index is the SENSEX, with 30 companies.
        SENSEX|Sensitive Index|It is the index of 30 large companies on the Bombay Stock Exchange.
        HCF|highest common factor|It is the largest number that divides two or more numbers without a remainder.
        LCM|least common multiple|It is the smallest number that two or more numbers divide without a remainder.
        BMI|body mass index|It is the weight in kilograms divided by the square of the height in metres.
        ECG|electrocardiogram|It records the electrical activity of the heart.
        MRI|magnetic resonance imaging|It makes pictures of the inside of the body with a strong magnet, without X-rays.
        ISRO|Indian Space Research Organisation|It is India's space agency.
    """.trimIndent().lines().filter { it.isNotBlank() }.map { l -> l.split('|').let { Term(it[0], it[1], it[2]) } }
    private fun plain(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
    private val byShort = all.associateBy { plain(it.short) }

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val HEY = "^(?:(?:hey|hi|ok|okay|so|and|please|thunai|tell me|can you tell me|do you know|explain)[ ,]+)*"
    private const val WHERE = "(?: (?:in|on|for|of) (?:embedded(?: systems?| linux)?|linux|electronics|computers?|computing|hardware|software|banking|finance|mutual funds?|the stock market|stocks?|shares?|maths?|medical|medicine|short|simple words|a (?:board|soc|chip|phone|computer|bank)|boards?))?"
    private val asks = listOf(
        r("$HEY(?:(?:what|whats)(?:'s| is| are| does| do you mean by| do we mean by)?|define|meaning of|(?:the )?(?:full ?forms?|expansion|abbreviation|meaning|definition) (?:of|for)|what(?:'s| is) (?:the |an? )?(?:full ?form|expansion|abbreviation|meaning|definition) (?:of|for)|what(?:'s| is) meant by) (?:the |an? )?([\\p{L}0-9][\\p{L}0-9 -]{1,12}?)(?: (?:means?|stands? for|short for|full ?form|meaning))?$WHERE$"),
        r("$HEY([\\p{L}0-9][\\p{L}0-9-]{1,8}) (?:full ?form|stands? for(?: what)?|means? what|meaning)$"),
    )

    /** The whole answer to "What is DMA?", or null. */
    fun answer(question: String): String? {
        val q = question.trim().trimEnd('?', '.', '!', ' ').replace('\u2019', '\'').replace(Regex("\\s+"), " ")
        if (q.length > 80 || '\n' in question.trim()) return null
        val said = asks.firstNotNullOfOrNull { it.find(q)?.groupValues?.get(1) } ?: return null
        val t = byShort[plain(said)] ?: return null
        // "can", "nav" and "sip" are words as well: then the short form must be written as one
        if (plain(said) in words && said != said.uppercase()) return null
        return "${t.short} is short for ${t.full}. ${t.what}"
    }
    private val words = setOf("can", "nand", "elf", "pan", "hal")

    private val spelled = mapOf("ஐ டூ சி" to "I2C", "ஐ2சி" to "I2C", "ஐடூசி" to "I2C", "எஸ் பி ஐ" to "SPI", "டி எம் ஏ" to "DMA", "டிஎம்ஏ" to "DMA", "யுஏஆர்டி" to "UART", "யூ ஏ ஆர் டி" to "UART", "ஜிபிஐஓ" to "GPIO", "ஜி பி ஐ ஓ" to "GPIO", "பி டபிள்யூ எம்" to "PWM", "ஜேடேக்" to "JTAG")
    /** What goes to the model with [question]: what up to two short forms in it stand for. Only those in capital letters, which is how a text means them. */
    fun note(question: String): String {
        if (question.length > 300) return ""
        // a Tamil question has them as they sound, and needs to be told more
        if (question.any { it in '\u0B80'..'\u0BFF' }) return (spelled.entries.filter { it.key in question }.map { it.value } + Regex("[A-Za-z][A-Za-z0-9-]{1,6}").findAll(question).map { it.value }.filter { it.count(Char::isUpperCase) >= 2 })
            .mapNotNull { byShort[plain(it)] }.distinct().take(2).let { l -> if (l.isEmpty()) "" else "\n\n(" + l.joinToString(" ") { "${it.short} is ${it.full}. ${it.what}" } + ")" }
        val l = Regex("(?<![\\p{L}\\p{N}])[A-Za-z][A-Za-z0-9-]{1,6}(?![\\p{L}\\p{N}])").findAll(question).map { it.value }.filter { it.count(Char::isUpperCase) >= 2 }.mapNotNull { byShort[plain(it)] }.distinct().take(2).toList()
        return if (l.isEmpty()) "" else "\n\n(" + l.joinToString("; ") { "${it.short} is ${it.full}" } + ".)"
    }
}
