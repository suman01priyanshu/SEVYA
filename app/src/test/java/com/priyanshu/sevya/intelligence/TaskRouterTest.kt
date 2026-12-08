package com.priyanshu.sevya.intelligence

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskRouterTest {
    private val router = TaskRouter()

    @Test fun openAppInEnglishAndHinglish() {
        assertEquals(RoutedTask(TaskKind.OPEN_APP, appQuery = "whatsapp"), router.route("open whatsapp"))
        assertEquals(RoutedTask(TaskKind.OPEN_APP, appQuery = "Chrome"), router.route("Kholo Chrome"))
    }

    @Test fun screenCommands() {
        assertEquals(TaskKind.SCREEN_READ, router.route("read screen").kind)
        assertEquals(TaskKind.SCREEN_READ, router.route("ye screen padho").kind)
        assertEquals(RoutedTask(TaskKind.SCREEN_TAP, target = "Search"), router.route("tap Search"))
        assertEquals(RoutedTask(TaskKind.SCREEN_TYPE, target = "hello world"), router.route("type hello world"))
    }

    @Test fun scrollAndBack() {
        assertEquals(TaskKind.SCROLL, router.route("scroll down").kind)
        assertEquals(TaskKind.NAVIGATE_BACK, router.route("go back").kind)
    }

    @Test fun everythingElseIsConversation() {
        assertEquals(TaskKind.CONVERSATION, router.route("aaj ka mausam kaisa hai").kind)
    }
}
