package com.priyanshu.sevya.intelligence

enum class VolumeAction { UP, DOWN, MUTE, MAX, SET }

/** Everyday phone actions that SÉVYA can run without asking the cloud AI. */
sealed class QuickCommand {
    data class Timer(val seconds: Int, val label: String) : QuickCommand()
    data class Alarm(val hour: Int, val minute: Int, val label: String) : QuickCommand()
    /** Opens a WhatsApp chat with the text filled in; the user presses send. */
    data class WhatsApp(val contact: String, val message: String) : QuickCommand()
    /** [on] is null to toggle. */
    data class Torch(val on: Boolean?) : QuickCommand()
    data class Volume(val action: VolumeAction, val percent: Int = 0) : QuickCommand()
    data class OpenApp(val name: String) : QuickCommand()
    /** The request was understood but something is missing; ask the user this. */
    data class Clarify(val question: String) : QuickCommand()
}
