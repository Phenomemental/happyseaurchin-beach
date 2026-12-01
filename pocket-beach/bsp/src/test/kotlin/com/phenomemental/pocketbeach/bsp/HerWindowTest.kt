package com.phenomemental.pocketbeach.bsp

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The app's lines in her turn (the time, the app's line) are never shown as
 * hers when she plays them back.
 */
class HerWindowTest {
    @Test
    fun herTurnPlayedBackIsLeftOut() {
        val turn = "(It is Sunday 1 November 2026, 08:40, morning.)\n" +
            "(The app: your opening line is his to change himself, on the Write screen, so nothing is set out for it and nothing changes now. Say so in a few words, and don't take it on as said.)\n" +
            "Change your opening line to: I'm Gemma"
        val reply = "The app: your opening line is his to change himself, on the Write screen, so nothing is set out for it.\nThat one's yours to change, on the Write screen."
        val shown = Talking.unechoed(reply, "Change your opening line to: I'm Gemma", HelloWorld.SHELL_OPENING, HerWindow.echoLines(turn))
        assertEquals("That one's yours to change, on the Write screen.", shown)
    }

    /** Sundial 0.13.7: the greeting's question beside his first words, as what Sundial asked him, and never shown as hers. */
    @Test
    fun theGreetingsQuestionStandsBesideHisFirstWords() {
        val now = java.time.ZonedDateTime.of(2026, 12, 1, 0, 41, 0, 0, java.time.ZoneId.of("Europe/London"))
        val turn = HerWindow.releasedTurn("it's dark. and I'm looking for a million dollar idea.", now, greetedWith = "What are you noticing in the light right now?")
        val lines = turn.lines()
        assertEquals(3, lines.size, turn)
        assertEquals("(Sundial asked him, as the dial opened: What are you noticing in the light right now?)", lines[1])
        assertEquals("it's dark. and I'm looking for a million dollar idea.", lines[2])
        val reply = "Sundial asked him, as the dial opened: What are you noticing in the light right now?\nA dark room is a good place to start: here are three ideas."
        assertEquals("A dark room is a good place to start: here are three ideas.", Talking.unechoed(reply, "it's dark.", HelloWorld.SHELL_OPENING, HerWindow.echoLines(turn)))
        // Without a greeting, the turn is the time and his words, as before.
        assertEquals(2, HerWindow.releasedTurn("hi", now).lines().size)
    }
}
