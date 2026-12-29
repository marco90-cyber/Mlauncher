package com.marco.mlauncher

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** Feedback tattile centralizzato, disattivabile dalle impostazioni. */
object Haptics {
    @Volatile
    var enabled: Boolean = true
    @Volatile var onPress: Boolean = true
    @Volatile var onDrop: Boolean = true
    @Volatile var onTick: Boolean = true
    @Volatile var onPage: Boolean = true

    /** Pressione lunga: inizio di un trascinamento, apertura di un menu. */
    fun press(h: HapticFeedback) {
        if (enabled && onPress) h.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    /** Leggero: passaggio di pagina, passo di ridimensionamento, selezione. */
    fun tick(v: View) {
        if (enabled && onTick) v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Cambio di pagina nella Home. */
    fun page(v: View) {
        if (enabled && onPage) v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Pressione lunga, inizio trascinamento. */
    fun press(v: View) {
        if (enabled && onPress) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /** Azione riuscita: rilascio di un elemento, cartella creata, widget aggiunto. */
    fun confirm(v: View) {
        if (enabled && onDrop) v.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    /** Azione non possibile. */
    fun reject(v: View) {
        if (enabled && onDrop) v.performHapticFeedback(HapticFeedbackConstants.REJECT)
    }
}
