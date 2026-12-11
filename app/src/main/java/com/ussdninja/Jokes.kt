package com.ussdninja

/** The personality department. Handle with sunglasses. */
object Jokes {
    val tagline = listOf(
        "Dialing so your thumbs can retire.",
        "Stealthy. Swift. Slightly caffeinated.",
        "Asterisks up, hashes down.",
        "Your keypad called. It's filing for overtime."
    )
    val idle = listOf(
        "Standing by. Sharpening the asterisks. 🥷",
        "Idle ninja is a suspicious ninja.",
        "Awaiting orders, Commander. Snacks optional."
    )
    val start = listOf(
        "Ninja deployed! Nobody tell the keypad. 🥷",
        "Showtime. Cracking knuckles I don't have.",
        "Dialing initiated. The hashtags shall be avenged."
    )
    val running = listOf(
        "Smashing digits at ludicrous speed…",
        "Whispering sweet nothings to the network…",
        "Asterisk, asterisk, number, hash — poetry in motion.",
        "Telecom gods, please be gentle.",
        "Typing faster than your cousin on WhatsApp.",
        "Still dialing. Still fabulous."
    )
    val pausing = listOf(
        "Hold up — finishing this move, THEN freezing. ⏳",
        "Pause requested. Ninja is landing the kick first."
    )
    val pause = listOf(
        "Paused. The ninja is sipping tea. 🍵",
        "Frozen mid-kick. Very dramatic.",
        "Queue on ice. Progress saved. Breathe."
    )
    val resume = listOf(
        "Tea break over. Back to the shadows! 🥷",
        "Un-paused. The asterisks rejoice."
    )
    val cancel = listOf(
        "Cancelled! The ninja vanishes in a puff of airtime smoke. 💨",
        "Mission aborted. We never speak of this.",
        "Run cancelled. Cleanly. Quietly. Dramatically."
    )
    val finished = listOf(
        "Mission complete! Take a bow, Commander. 🎉",
        "All rounds done. The network is tired, you are legendary.",
        "Finished. Go drink water. Or tea. Or chai."
    )
    val interrupted = listOf(
        "Found an interrupted mission. Resume it or cancel it, boss?"
    )
    val busy = listOf("Easy, tiger — a run is already in progress.")
    val noReply = listOf("No reply number saved. I can't press OK on thin air! 🫥")
    val noLast = listOf("No last-number saved. The USSD string would end up with a sad empty tail.")
    val noRounds = listOf("Rounds (wareeg) must be a whole number ≥ 1. Zero rounds is just napping.")
    val roundsTooBig = listOf("Rounds above 9999? Calm down, Terminator.")
    val noNumbers = listOf("The vault is empty. Even ninjas need targets. 🎯")
    val a11yOff = listOf(
        "Accessibility helper is OFF. The ninja has no hands! Enable it in the guide below, or use dial-only mode. 🙌"
    )
    val noCallPerm = listOf("Call permission denied. A dialer that can't dial is just a very nervous calculator.")
    val emptyField = listOf("Nothing typed. Even ninjas can't hit an invisible target.")
    val notDigits = listOf(
        "Letters? Symbols? In MY number vault? Digits only, comrade.",
        "That's not a number, that's a cry for help. Digits 0–9 only."
    )
    fun tooShort6(n: Int) = listOf(
        "Only $n digits? That's a ninja star, not a katana. Exactly 6 please.",
        "$n digits… we need exactly 6. Close, but this isn't horseshoes."
    ).random()
    fun tooLong6(n: Int) = listOf(
        "$n digits? Easy tiger — exactly 6, not a phone book.",
        "Whoa, $n digits! Trim it down to exactly 6."
    ).random()
    fun tooShort4(n: Int) = listOf(
        "$n digits? Reply number needs EXACTLY 4. Math is math.",
        "Too short ($n)! Four digits or the ninja sulks."
    ).random()
    fun tooLong4(n: Int) = listOf(
        "$n digits? Reply number is exactly 4, not a lottery ticket.",
        "Too long ($n)! Four digits. Not five. Not fourteen."
    ).random()
    fun tooShortLast(n: Int) = listOf(
        "$n digits is too shy. Last-number needs MORE than 3 digits (4+).",
        "Only $n? We need at least 4 digits. Dig deeper."
    ).random()
    val tooLongLast = listOf("That's over 20 digits. Even a bank would blink. Keep it ≤ 20.")
    val multiReply = listOf(
        "ONE reply number at a time! This isn't a buffet. 🍽️",
        "Whoa — multiple numbers? The slot fits exactly one 4-digit hero."
    )
    val multiLast = listOf(
        "ONE last-number only. We're not collecting Pokémon here.",
        "Two numbers? Greedy! The slot holds exactly one."
    )
    val replySaved = listOf("Reply number locked in. 🔐", "Saved! That 4-digit gem is now on duty.")
    val replyUpdated = listOf(
        "Updated! Only ONE reply number allowed — the old one was escorted out. 🚪",
        "Swapped! One slot, one number, zero drama."
    )
    val replySame = listOf("That's already the saved reply number. Déjà vu!")
    val replyDeleted = listOf("Reply number deleted. The slot is lonely now.")
    val lastSaved = listOf("Last-number saved. The tail of every USSD is set. 🐍")
    val lastUpdated = listOf(
        "Last-number updated! The old one has left the building. 🎤",
        "Swapped! Only ONE last-number lives here."
    )
    val lastSame = listOf("Same last-number as before. Consistency is sexy.")
    val lastDeleted = listOf("Last-number deleted. USSDs now end in existential dread.")
    val noSlotToDelete = listOf("Nothing to delete. The slot is already empty. Zen.")
    val addedOne = listOf("Number added to the vault. 🎯", "Got it. Another one for the collection.")
    val dup = listOf("Already in the vault. No clones allowed. 🧬")
    val cleared = listOf("Vault cleared. Fresh start, clean slate, new ninja.")
    val crash = listOf("The ninja tripped over a cable. Run stopped. 💥")
    val stepOk = listOf("Reply delivered. Smooth like butter. 🧈", "Done! Next victim…", "Boom. Next.")
    val stepFail = listOf("That one slipped away. Moving on, ninjas don't cry.", "Hiccup! Logged it, skipping on.")
    val autoPaused = listOf("5 failures in a row — auto-paused. Something's off. Check the guide, then resume. 🚑")
}
