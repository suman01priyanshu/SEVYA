package com.priyanshu.starshipkeyboard

import android.inputmethodservice.InputMethodService
import android.view.View

class StarshipInputMethodService : InputMethodService() {
    override fun onCreateInputView(): View = StarshipKeyboardView(this, this)
}
