package com.marco.mlauncher

import androidx.compose.runtime.compositionLocalOf

/**
 * Voci delle impostazioni nate o cambiate in un aggiornamento: titolo della voce -> pagina che la contiene.
 * Finché non le tocchi hanno un puntino (e anche la categoria che le contiene). Ad ogni aggiornamento si aggiungono
 * qui le voci nuove; chi installa MLauncher per la prima volta non vede nessun puntino.
 */
val NEW_SETTINGS: Map<String, String> = mapOf(
    "Effetto cambio pagina" to "anim",
    "Animazione di apertura app" to "anim",
    "Doppio tocco sulla Home" to "gestures",
    "Scorri giù nella Home" to "gestures",
    "Scorri su nella Home" to "gestures",
    "App bloccate" to "apps",
    "Profondità (inclinazione)" to "wallpaper",
    "Distanza dal bordo" to "dock",
    "Durata pressione lunga" to "gestures",
    "Trasparenza dello sfondo" to "folders",
    "Allinea i widget alle icone" to "widgets",
    "Dimensione del badge" to "icons",
    "Colore del badge" to "icons",
    "Nomi su due righe" to "iconstyle",
    "Carattere dell'interfaccia" to "theme",
    "Stile delle impostazioni" to "mytheme",
    "Apertura del cassetto" to "gestures",
    "Nascondi la dock" to "dock",
    "Nascondi la barra di stato" to "home"
)

/** Il ViewModel per i puntini "nuovo" delle impostazioni (le righe non lo ricevono come parametro). */
internal val LocalNewVm = compositionLocalOf<LauncherViewModel?> { null }
