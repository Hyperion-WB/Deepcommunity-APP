package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatTrayGeometryTest {
    @Test fun keyboardToStickerMovesOneWayWithShorterAndTallerPickers() {
        val imeFrames = listOf(300, 290, 248, 170, 90, 24, 0)
        for (picker in listOf(195, 300, 410)) {
            val handoff = ChatTrayHandoff.FromIme(300)
            val frames = imeFrames.mapIndexed { i, ime ->
                chatTrayGeometry(ime, 0, picker, i / 6f, stickerOpen = true, handoff)
            }
            assertEquals(300, frames.first().height)
            assertEquals(picker, frames.last().height)
            assertEquals(0f, frames.first().stickerAlpha)
            assertEquals(1f, frames.last().stickerAlpha)
            assertTrue(frames.zipWithNext().all { (a, b) -> if (picker < 300) b.height <= a.height else b.height >= a.height })
            assertTrue(frames.zip(imeFrames).all { (frame, keyboard) -> frame.height >= keyboard })
        }
    }

    @Test fun pickerToKeyboardWaitsForRealInsetThenNeverOvershootsOrRebounds() {
        for (picker in listOf(190, 410)) {
            val waiting = chatTrayGeometry(0, 0, picker, 1f, stickerOpen = false, ChatTrayHandoff.ToIme)
            assertEquals(picker, waiting.height)
            val frames = listOf(0, 26, 80, 142, 230, 300).map { ime ->
                chatTrayGeometry(ime, 300, picker, 1f, stickerOpen = false, ChatTrayHandoff.ToIme)
            }
            assertEquals(picker, frames.first().height)
            assertEquals(300, frames.last().height)
            assertEquals(0f, frames.last().stickerAlpha)
            assertTrue(frames.zipWithNext().all { (a, b) -> if (picker > 300) b.height <= a.height else b.height >= a.height })
            // The temporary outgoing child may still be alive at IME completion.
            val settled = chatTrayGeometry(300, 300, picker, 1f, stickerOpen = false, ChatTrayHandoff.None)
            assertEquals(frames.last(), settled)
        }
    }

    @Test fun noKeyboardUsesOnlyThePickerAnimationAndOrdinaryImeNeedsNoSticker() {
        for ((progress, expected) in listOf(0f to 0, .25f to 65, .5f to 130, 1f to 260)) {
            assertEquals(expected, chatTrayGeometry(0, 0, 260, progress,
                stickerOpen = true, ChatTrayHandoff.None).height)
        }
        assertEquals(ChatTrayGeometry(230, 0f), chatTrayGeometry(230, 0, 0, 0f,
            stickerOpen = false, ChatTrayHandoff.None))
    }
    @Test fun earlyReversalDoesNotSnapToFullPickerBeforeKeyboardStarts() {
        val frame = chatTrayGeometry(0, 0, 300, .35f, stickerOpen = false, ChatTrayHandoff.ToIme)
        assertEquals(105, frame.height)
        assertEquals(.35f, frame.stickerAlpha, .0001f)
        val started = chatTrayGeometry(100, 300, 300, .35f, stickerOpen = false, ChatTrayHandoff.ToIme)
        assertTrue(started.height in 105..300)
        assertTrue(started.stickerAlpha < .35f)
    }
}
