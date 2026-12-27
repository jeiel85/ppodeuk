package com.jeiel85.ppodeuk

import com.jeiel85.ppodeuk.view.Game
import com.jeiel85.ppodeuk.view.Host
import com.jeiel85.ppodeuk.view.SOUNDS
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

/** All that is heard and drawn is there, and got ready before the title: Android reads a sound in the background, so that one first asked for when it is wanted stays silent, and a picture read in the middle of play makes it stutter. */
class AssetsTest {
    private val source = File("src/main/kotlin").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
    private fun quoted(s: String) = Regex("\"([^\"]*)\"").findAll(s).map { it.groupValues[1] }.toSet() - ""
    private fun files(dir: String, vararg kinds: String) = File("../assets/$dir").listFiles()!!.filter { it.extension in kinds }.map { it.nameWithoutExtension }.toSet()

    @Test fun soundsAreThereAndReady() {
        val music = quoted(Regex("ears\\.play\\(.*").find(source)!!.value); val all = files("sound", "ogg")
        assertEquals("music without a file", emptySet<String>(), music - all); assertEquals(all - music, SOUNDS.toSet())
        // (What is asked for: sound("a"), sound(if (x) "a" else "b"), sound("a$i").)
        val asked = Regex("""\b(?:sound|hold)\((?:(?:else )?(?:if \((?:[^()]|\([^()]*\))*\) )?"[^"]*" ?)+""").findAll(source).flatMap { quoted(it.value) }.toSet()
        assertEquals("sounds without a file", emptySet<String>(), asked.filter { a -> if ('$' in a) SOUNDS.none { it.startsWith(a.substringBefore('$')) } else a !in SOUNDS }.toSet())
    }

    @Test fun picturesAreThereAndReady() {
        val host = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Host::class.java)) { _, _, _ -> null } as Host
        val ready = Game(host).waiting.toSet(); val all = files("gfx", "png", "webp")
        assertEquals("pictures without a file", emptySet<String>(), ready - all)
        val own = Regex("gfx/(\\w+)\\.").findAll(source).map { it.groupValues[1] }.toSet()
        assertEquals("pictures drawn but not ready", emptySet<String>(), (all - ready - own).filter { "\"$it\"" in source }.toSet())
    }
}
