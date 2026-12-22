package com.marco.mlauncher

import android.app.ActivityOptions
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.ui.geometry.Rect
import android.Manifest
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.provider.AlarmClock

class MainActivity : ComponentActivity(), Host {

    private val vm: LauncherViewModel by viewModels()

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { updateDefault() }

    private val locationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { vm.checkLocationPermission(); vm.refreshWeather(true) }

    private val btLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val bindLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        restorePending()
        val info = pendingInfo
        val id = pendingWidgetId
        AppLog.i("Widget: permesso di collegamento -> " + if (r.resultCode == RESULT_OK) "concesso" else "negato")
        if (info != null && id != -1) {
            if (r.resultCode == RESULT_OK) configureOrFinish(id, info) else cancelPending()
        }
    }

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.openOutputStream(uri)?.use { it.write(vm.buildBackup().toByteArray()) }
                Toast.makeText(this, "Backup salvato", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Backup non riuscito", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = contentResolver.openInputStream(uri)?.use { String(it.readBytes()) } ?: ""
                val lost = vm.restoreBackup(text)
                val msg = when {
                    lost < 0 -> "File non valido"
                    lost > 0 -> "Ripristinato ($lost widget non disponibili)"
                    else -> "Ripristinato"
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Ripristino non riuscito", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val fontLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            // la copia e il controllo del file si fanno fuori dal thread principale
            Thread {
                val name = AppFonts.importFrom(applicationContext, uri)
                runOnUiThread {
                    if (name != null) {
                        vm.setSetting("fontCustomName", name)
                        vm.setSetting("fontRev", vm.settings.fontRev + 1)
                        vm.setSetting("fontKey", "custom")
                        Toast.makeText(this, "Carattere caricato", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Non è un carattere valido (.ttf o .otf, al massimo 15 MB)", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }
    }

    private val exportThemeLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val t = vm.myThemeJson()
                if (t == null) Toast.makeText(this, "Prima salva il tema", Toast.LENGTH_SHORT).show()
                else {
                    contentResolver.openOutputStream(uri)?.use { it.write(t.toByteArray()) }
                    Toast.makeText(this, "Tema salvato nel file", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Salvataggio non riuscito", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val importThemeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = contentResolver.openInputStream(uri)?.use { String(it.readBytes().take(300_000).toByteArray()) } ?: ""
                val ok = vm.importMyTheme(text)
                Toast.makeText(this, if (ok) "Tema importato e applicato" else "Non è un file di tema valido", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Importazione non riuscita", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val exportLayoutLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.openOutputStream(uri)?.use { it.write(vm.buildLayoutBackup().toByteArray()) }
                Toast.makeText(this, "Disposizione salvata", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Salvataggio non riuscito", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val importLayoutLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = contentResolver.openInputStream(uri)?.use { String(it.readBytes()) } ?: ""
                val lost = vm.restoreLayout(text)
                Toast.makeText(
                    this,
                    when {
                        lost < 0 -> "File non valido"
                        lost == 0 -> "Disposizione ripristinata"
                        lost == 1 -> "Disposizione ripristinata (1 widget non disponibile)"
                        else -> "Disposizione ripristinata ($lost widget non disponibili)"
                    },
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Ripristino non riuscito", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun exportLayout() {
        val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ITALY).format(java.util.Date())
        exportLayoutLauncher.launch("mlauncher-home-$d.json")
    }

    override fun importLayout() {
        importLayoutLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    /** Pulsante matita del widget: riapre la configurazione del widget (es. la città del meteo). */
    override fun reconfigureWidget(widgetId: Int) {
        try {
            AppLog.i("Widget: riconfiguro $widgetId")
            vm.widgetHost.startAppWidgetConfigureActivityForResult(this, widgetId, 0, REQ_RECONFIGURE, null)
        } catch (e: Exception) {
            AppLog.e("Widget: riconfigurazione non avviata", e)
            android.widget.Toast.makeText(this, "Questo widget non si può riconfigurare", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Cartella del backup automatico: il permesso resta anche dopo il riavvio. */
    private val folderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                vm.setSetting("backupDir", uri.toString())
                vm.runAutoBackup(force = true)
            } catch (e: Exception) {
                AppLog.e("Cartella del backup non utilizzabile", e)
                Toast.makeText(this, "Cartella non utilizzabile", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Foto per lo sfondo di MLauncher (selettore di Android, senza permessi). */
    private val wallLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) vm.pickedWallpaper(uri) }

    private var pendingWidgetId = -1
    private var pendingInfo: AppWidgetProviderInfo? = null
    /** quando è stata aperta la configurazione del widget (per riconoscere le ROM che la aprono a parte) */
    private var configOpenedAt = 0L
    private var waitConfigReturn = false

    /** Il widget in attesa resta salvato: se Android chiude MLauncher durante la configurazione, non si perde. */
    private val pendingSp by lazy { getSharedPreferences("pending_widget", MODE_PRIVATE) }

    private fun savePending() {
        pendingSp.edit()
            .putInt("id", pendingWidgetId)
            .putBoolean("minus", vm.minusPick)
            .putString("stack", vm.stackTarget)
            .apply()
    }

    private fun restorePending() {
        if (pendingWidgetId != -1 && pendingInfo != null) return
        val id = pendingSp.getInt("id", -1)
        if (id == -1) return
        val info = try { vm.widgetMgr.getAppWidgetInfo(id) } catch (e: Exception) { null }
        if (info == null) {
            pendingSp.edit().clear().apply()
            return
        }
        pendingWidgetId = id
        pendingInfo = info
        vm.minusPick = pendingSp.getBoolean("minus", false)
        vm.stackTarget = pendingSp.getString("stack", null)
        AppLog.i("Widget in attesa recuperato dopo il riavvio del Launcher (id $id)")
    }

    /** Cambia layout prima che la Home venga ridisegnata, così non c'è un frame con la griglia sbagliata. */
    private fun syncOrientation(c: android.content.res.Configuration) {
        val land = c.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        vm.settings.actualLand = land
        vm.syncOrientation(land)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        syncOrientation(newConfig)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        instanceNo = ++instances
        alive.add(java.lang.ref.WeakReference(this))
        // Primo avvio dopo un aggiornamento di MLauncher: lo segno nel registro e la Home riparte pulita
        // (nessuna animazione di ritorno rimasta a metà dalla versione precedente).
        val prefs = getSharedPreferences("mlauncher_start", MODE_PRIVATE)
        val code = AppUpdate.installedCode(this)
        val prevCode = prefs.getLong("lastCode", -1L)
        afterUpdate = prevCode != -1L && prevCode != code
        if (prevCode != code) prefs.edit().putLong("lastCode", code).apply()
        if (afterUpdate) {
            AppLog.i("Avvio: primo avvio dopo l'aggiornamento (${prevCode} → ${code}), Home ripartita da zero")
            vm.disarmReturn()
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.isNavigationBarContrastEnforced = false
        syncOrientation(resources.configuration)
        try {
            registerReceiver(unlockReceiver, android.content.IntentFilter(Intent.ACTION_USER_PRESENT))
        } catch (e: Exception) { AppLog.quiet("ascolto dello sblocco", e) }
        vm.checkUpdate(auto = true)
        UpdateJob.schedule(applicationContext, vm.settings.autoUpdateCheck)
        vm.loadCrash()
        AppLog.i("Launcher avviato (Home n. $instanceNo, task $taskId, intent ${intent?.action}/0x${Integer.toHexString(intent?.flags ?: 0)})" + if (savedInstanceState != null) " (ricreato)" else "")
        // ogni disegno della finestra: serve al controllo «la Home si vede davvero?»
        window.decorView.viewTreeObserver.addOnDrawListener { lastDrawAt = android.os.SystemClock.uptimeMillis() }
        Perf.attach(window)
        // il rilevatore dei rallentamenti scrive anche cosa c'era aperto in quel momento
        SlowSpot.context = {
            listOfNotNull(
                when (vm.overlay) {
                    Overlay.DRAWER -> "cassetto"
                    Overlay.SETTINGS -> "impostazioni"
                    Overlay.WIDGETS -> "widget"
                    else -> null
                },
                if (vm.openFolderId != null) "cartella" else null,
                if (vm.minusP > 0f) "pagina dei feed" else null,
                if (vm.showOverview) "anteprima pagine" else null,
                if (vm.editMode) "modifica" else null
            ).ifEmpty { listOf("Home, pagina ${vm.currentPage + 1}") }.joinToString(", ")
        }
        // "content capture" (lettura dello schermo per le funzioni intelligenti del sistema): alla Home non serve
        // e all'avvio costava oltre 100 ms sul thread principale
        try {
            getSystemService(android.view.contentcapture.ContentCaptureManager::class.java)?.setContentCaptureEnabled(false)
        } catch (e: Exception) { AppLog.quiet("spegnimento del content capture", e) }
        handlePinRequest(intent)
        setContent {
            MLauncherTheme(vm.settings.theme, vm.settings.accent, if (vm.customWallActive) vm.wallSeed else null, fluent = vm.settings.launcherTheme == "fluent", sense = vm.settings.launcherTheme == "sensation", font = vm.settings.fontKey + "#" + vm.settings.fontRev) {
                // la durata della pressione lunga si regola dalle impostazioni (Gesti)
                val baseVc = androidx.compose.ui.platform.LocalViewConfiguration.current
                val lpScale = vm.settings.longPressScale
                val scaledVc = androidx.compose.runtime.remember(baseVc, lpScale) {
                    object : androidx.compose.ui.platform.ViewConfiguration by baseVc {
                        override val longPressTimeoutMillis: Long get() = (baseVc.longPressTimeoutMillis * lpScale).toLong()
                    }
                }
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalViewConfiguration provides scaledVc) {
                    Root(vm, this@MainActivity)
                }
                AppUpdateHost()
                val hideSb = vm.settings.hideStatusBar
                androidx.compose.runtime.LaunchedEffect(hideSb) { applyStatusBar(hideSb) }
            }
        }
    }

    override fun onDestroy() {
        alive.removeAll { it.get() == null || it.get() === this }
        lateH.removeCallbacks(visibleCheck)
        try { unregisterReceiver(unlockReceiver) } catch (e: Exception) { }
        super.onDestroy()
    }

    /** il Launcher è andato in secondo piano perché lo schermo si è spento */
    private var stoppedByScreenOff = false
    private var wasStopped = false
    private var stoppedAt = 0L
    /** un'app è stata aperta dal Launcher dopo l'ultimo ritorno in primo piano */
    private var launchedSinceStart = false

    /** Sblocco del telefono: animazione di ritorno se la Home è quella che si vede. */
    private val unlockReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context?, i: Intent?) {
            vm.markWake()
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) playUnlock()
        }
    }

    /** la Home aspetta lo sblocco già al punto di partenza dell'animazione (vedi [LauncherViewModel.armReturn]) */
    private var unlockArmed = false
    private var unlockPlayedAt = 0L

    private fun keyguardLocked(): Boolean = try {
        getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
    } catch (e: Exception) {
        false
    }

    /**
     * Fa partire l'animazione dello sblocco, una volta sola: l'avviso del sistema arriva spesso in ritardo,
     * quando la Home si vede già (da lì il «flash»), quindi parte al primo segnale utile tra finestra
     * tornata attiva e avviso di sblocco.
     */
    private fun playUnlock() {
        val now = android.os.SystemClock.uptimeMillis()
        if (!unlockArmed && now - unlockPlayedAt < 2000L) return
        unlockArmed = false
        unlockPlayedAt = now
        lateH.removeCallbacks(unlockFallback)
        val before = vm.returnSignal
        vm.playReturn(fromApp = false)
        // non partita (es. qualcosa di aperto): la Home non resta al punto di partenza
        if (vm.returnSignal == before) vm.disarmReturn()
    }

    /** sicurezza: la Home non deve mai restare ferma al punto di partenza dell'animazione */
    private val unlockFallback = object : Runnable {
        override fun run() {
            if (!unlockArmed) return
            if (keyguardLocked() && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
                lateH.postDelayed(this, 1000L)
            } else {
                playUnlock()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        AppLog.i(if (hasFocus) "Home: finestra con il focus" else "Home: finestra senza focus")
        if (hasFocus) vm.markWake()
        if (hasFocus && focusLost) vm.onHomeFocusBack()
        focusLost = !hasFocus
        if (hasFocus && afterUpdate) AppLog.i("Avvio dopo l'aggiornamento: Home n. $instanceNo in primo piano con il focus")
        if (hasFocus && unlockArmed && !keyguardLocked()) playUnlock()
    }

    override fun onStart() {
        super.onStart()
        vm.markWake()
        // tornato da un'app (non dallo schermo spento): animazione di ritorno
        // (un gesto Recenti fatto e annullato sulla Home ferma il Launcher per un attimo:
        //  lì niente animazione, altrimenti si sovrappone a quella del sistema)
        val away = android.os.SystemClock.uptimeMillis() - stoppedAt
        // (dopo il dialogo di disinstallazione non c'è animazione di ritorno: parte quella dell'icona che scoppia)
        if (wasStopped && !stoppedByScreenOff && !vm.uninstallInProgress && (launchedSinceStart || away > 1500)) vm.playReturn(fromApp = true)
        // tornato dallo schermo spento con il blocco ancora attivo: la Home si mette già al punto di partenza
        // dell'animazione, che parte allo sblocco
        if (wasStopped && stoppedByScreenOff) {
            if (!keyguardLocked()) {
                // già sbloccato quando la Home ricompare: l'animazione parte subito, dal primo fotogramma
                playUnlock()
            } else if (vm.armReturn()) {
                unlockArmed = true
                lateH.removeCallbacks(unlockFallback)
                lateH.postDelayed(unlockFallback, 1000L)
            }
        }
        wasStopped = false
        launchedSinceStart = false
        vm.widgetHost.listen(true)
        AppLog.i("Home in primo piano (n. $instanceNo)")
        MainWatchdog.active = true
    }

    override fun onStop() {
        wasStopped = true
        stoppedAt = android.os.SystemClock.uptimeMillis()
        stoppedByScreenOff = try {
            !getSystemService(android.os.PowerManager::class.java).isInteractive
        } catch (e: Exception) {
            false
        }
        if (unlockArmed) {
            // schermo rispento senza sbloccare
            unlockArmed = false
            lateH.removeCallbacks(unlockFallback)
            vm.disarmReturn()
        }
        vm.widgetHost.listen(false)
        vm.onHomeStopped()
        AppLog.i("Home in background")
        MainWatchdog.active = false
        super.onStop()
    }

    private val lateH = android.os.Handler(android.os.Looper.getMainLooper())

    /**
     * Lavori del ritorno alla Home che possono aspettare (posizione, sfondo, backup, meteo): partono un
     * attimo dopo, così il primo scorrimento e l'animazione di ritorno restano fluidi.
     */
    private var lateSince = 0L
    @Volatile private var lastTouch = 0L
    @Volatile private var touching = false

    @Volatile private var downCount = 0

    /**
     * Dopo una disinstallazione scrive nel registro, a 0,5 / 1,5 / 3 / 6 / 12 s, lo stato della Home: serve a
     * capire perché a volte non risponde più (tocchi arrivati, finestra ridisegnata, ritardo del thread UI,
     * stati rimasti a metà).
     */
    private fun watchAfterUninstall(esito: String) {
        val t0 = android.os.SystemClock.uptimeMillis()
        val downs0 = downCount
        for (delayMs in longArrayOf(500, 1500, 3000, 6000, 12000)) {
            val due = t0 + delayMs
            lateH.postAtTime({
                val now = android.os.SystemClock.uptimeMillis()
                val tocchi = downCount - downs0
                val ultimoTocco = if (lastTouch == 0L) "mai" else "${now - lastTouch} ms fa"
                val disegno = if (lastDrawAt == 0L) "mai" else "${now - lastDrawAt} ms fa"
                AppLog.i(
                    "Dopo disinstallazione ($esito) +${delayMs} ms: ritardo thread UI ${now - due} ms · " +
                        "tocchi ricevuti $tocchi (ultimo $ultimoTocco) · ultimo disegno $disegno · " +
                        "finestra ${if (hasWindowFocus()) "con" else "senza"} focus · ${lifecycle.currentState} · " +
                        "visibile=${window.decorView.isShown} flag=0x${Integer.toHexString(window.attributes.flags)} · " +
                        vm.uninstallStateDump()
                )
            }, due)
        }
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) downCount++
        lastTouch = android.os.SystemClock.uptimeMillis()
        touching = ev.actionMasked != android.view.MotionEvent.ACTION_UP && ev.actionMasked != android.view.MotionEvent.ACTION_CANCEL
        return super.dispatchTouchEvent(ev)
    }

    private val lateResume = object : Runnable {
        override fun run() {
            val now = android.os.SystemClock.uptimeMillis()
            // aspetto che tu sia fermo (niente dita sullo schermo da 0,8 s), al massimo 8 secondi
            if ((touching || now - lastTouch < 800) && now - lateSince < 8000) {
                lateH.postDelayed(this, 300)
                return
            }
            vm.checkLocationPermission()
            vm.readWallpaperHint()
            vm.runAutoBackup()
            vm.refreshWeather()
        }
    }

    private var focusLost = false

    override fun onPause() {
        super.onPause()
        AppLog.i("Home in pausa")
        lateH.removeCallbacks(lateResume)
        lateH.removeCallbacks(visibleCheck)
        Perf.onPause()
    }

    override fun onResume() {
        super.onResume()
        vm.markWake()
        if (vm.uninstallInProgress) {
            watchAfterUninstall("ritorno alla Home")
            // se dopo il ritorno l'app c'è ancora, la disinstallazione è stata annullata
            lateH.postDelayed({
                if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) vm.checkUninstallPending()
            }, 1500)
        }
        Perf.onResume(this)
        vm.refreshUpdateFromCache()
        applyStatusBar(vm.settings.hideStatusBar)
        // configurazione aperta a parte: al ritorno il widget si aggiunge
        if (waitConfigReturn && android.os.SystemClock.uptimeMillis() - configOpenedAt > 1500L) {
            val info = pendingInfo
            val id = pendingWidgetId
            if (info != null && id != -1) finishPending(id, info) else waitConfigReturn = false
        }
        updateDefault()
        closeOtherHomes()
        // controllo «la Home si vede davvero?» poco dopo il ritorno in primo piano
        resumedAt = android.os.SystemClock.uptimeMillis()
        checkRound = 0
        lateH.removeCallbacks(visibleCheck)
        lateH.postDelayed(visibleCheck, CHECK_DELAY)
        lateH.removeCallbacks(lateResume)
        lateSince = android.os.SystemClock.uptimeMillis()
        lateH.postDelayed(lateResume, 1200)
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: ""
        vm.listenerEnabled = enabled.contains(packageName)
        val acc = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        vm.accessibilityEnabled = acc.contains(packageName)
    }

    // serve così: l'API dei widget di Android risponde solo qui
    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CONFIGURE) {
            restorePending()
            val info = pendingInfo
            val id = pendingWidgetId
            val elapsed = android.os.SystemClock.uptimeMillis() - configOpenedAt
            AppLog.i("Widget: configurazione chiusa -> " + (if (resultCode == RESULT_OK) "fatto" else "annullato") + " dopo ${elapsed} ms")
            if (info != null && id != -1) {
                when {
                    resultCode == RESULT_OK -> finishPending(id, info)
                    // risposta "annullato" immediata: alcune ROM aprono la configurazione in un'altra finestra
                    // e rispondono subito; il widget si aggiunge quando torni in MLauncher
                    configOpenedAt > 0L && elapsed < 1500L -> {
                        waitConfigReturn = true
                        AppLog.i("Widget: configurazione aperta a parte, lo aggiungo al ritorno")
                    }
                    else -> cancelPending()
                }
            }
        }
    }

    private fun cancelPending() {
        if (pendingWidgetId != -1) vm.discardWidgetId(pendingWidgetId)
        pendingWidgetId = -1
        pendingInfo = null
        waitConfigReturn = false
        configOpenedAt = 0L
        pendingSp.edit().clear().apply()
    }

    private fun finishPending(id: Int, info: AppWidgetProviderInfo) {
        vm.addExternalWidget(id, info)
        AppLog.i("Widget aggiunto: ${info.provider.flattenToShortString()}")
        pendingWidgetId = -1
        pendingInfo = null
        waitConfigReturn = false
        configOpenedAt = 0L
        pendingSp.edit().clear().apply()
    }

    private fun configureOrFinish(id: Int, info: AppWidgetProviderInfo) {
        if (info.configure != null) {
            try {
                configOpenedAt = android.os.SystemClock.uptimeMillis()
                AppLog.i("Widget: apro la configurazione di ${info.provider.flattenToShortString()}")
                vm.widgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIGURE, null)
            } catch (e: Exception) {
                AppLog.e("Widget: configurazione non avviata", e)
                cancelPending()
            }
        } else {
            finishPending(id, info)
        }
    }

    /**
     * «Aggiungi a schermata Home» chiesto da un'app (un sito da Chrome, una chat…): quando la Home è caricata
     * l'icona viene aggiunta nella pagina aperta. Una richiesta già usata o scaduta non fa nulla.
     */
    private fun handlePinRequest(intent: Intent?, tries: Int = 0) {
        if (intent == null || intent.action != android.content.pm.LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT) return
        if (!vm.loaded && tries < 40) {
            window.decorView.postDelayed({ handlePinRequest(intent, tries + 1) }, 250)
            return
        }
        val label = vm.acceptPin(intent) ?: return
        vm.openFolderId = null
        vm.overlay = Overlay.NONE
        Toast.makeText(this, "«$label» aggiunto alla Home", Toast.LENGTH_SHORT).show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handlePinRequest(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            // come Launcher3: conta come "già in Home" solo se la finestra aveva il focus
            vm.onHomePressed(alreadyHome = hasWindowFocus())
        }
    }

    private fun updateDefault() {
        val rm = getSystemService(RoleManager::class.java)
        vm.isDefaultHome = rm != null && rm.isRoleHeld(RoleManager.ROLE_HOME)
    }

    // ---------- Home sempre visibile ----------

    /** numero di questa Home nel processo (dopo un aggiornamento il sistema a volte ne apre due) */
    private var instanceNo = 0
    /** primo avvio dopo un aggiornamento di MLauncher */
    private var afterUpdate = false
    @Volatile private var lastDrawAt = 0L
    private var resumedAt = 0L
    private var checkRound = 0

    /**
     * Se il sistema ha aperto più di una Home, resta quella che si vede (quella tornata in primo piano) e le
     * altre si chiudono. Prima si chiudeva la Home vecchia appena ne nasceva una nuova, anche se la vecchia era
     * proprio quella sullo schermo: dopo un aggiornamento restava solo lo sfondo.
     */
    private fun closeOtherHomes() {
        alive.removeAll { it.get() == null }
        for (ref in alive.toList()) {
            val other = ref.get() ?: continue
            if (other === this || other.isFinishing || other.isDestroyed) continue
            AppLog.i("Più Home aperte: resta la n. $instanceNo (in primo piano), chiudo la n. ${other.instanceNo}")
            other.finish()
        }
    }

    /**
     * Rete di sicurezza: un attimo dopo il ritorno in primo piano controllo che la Home si veda davvero.
     * Se no la sistemo da sola, come facevi tu passando dal multitasking.
     */
    private val visibleCheck = object : Runnable {
        override fun run() {
            if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return
            // dietro la schermata di blocco l'animazione aspetta lo sblocco: è voluto
            if (keyguardLocked()) return
            checkRound++
            val now = android.os.SystemClock.uptimeMillis()
            val problems = ArrayList<String>()
            if (!vm.loaded) problems.add("app non ancora caricate")
            val stuck = vm.returnP < 1f && !unlockArmed && now - vm.returnStartedAt > 2000L
            if (stuck) problems.add("animazione di ritorno ferma a ${(vm.returnP * 100).toInt()}%")
            val drawn = lastDrawAt >= resumedAt
            if (!drawn) problems.add("finestra non ridisegnata")
            if (problems.isEmpty()) {
                if (afterUpdate && checkRound <= 2) AppLog.i("Avvio dopo l'aggiornamento: Home visibile (n. $instanceNo)")
                return
            }
            // solo «non ridisegnata» al primo controllo: può essere normale (es. tornando da una finestra
            // trasparente non serve ridisegnare). Chiedo un disegno e ricontrollo, senza scrivere nel registro.
            val onlyDraw = drawn.not() && problems.size == 1
            if (!(onlyDraw && checkRound == 1)) {
                AppLog.w("Home non visibile (controllo $checkRound, Home n. $instanceNo): " + problems.joinToString(", "))
            }
            if (stuck) vm.disarmReturn()
            when {
                // ridisegno la finestra e ricontrollo
                checkRound == 1 -> {
                    window.decorView.invalidate()
                    window.decorView.requestLayout()
                    lateH.postDelayed(this, CHECK_DELAY)
                }
                // la finestra non si disegna ancora: riapro la Home (come uscire e rientrare dal multitasking)
                // (al massimo una volta ogni 30 secondi, per non riaprirla all'infinito)
                !drawn && checkRound == 2 && now - lastRecreateAt > 30_000L -> {
                    lastRecreateAt = now
                    AppLog.w("Home ancora non visibile: la riapro")
                    recreate()
                }
                // app non caricate dopo parecchi secondi: le ricarico
                !vm.loaded && checkRound < 6 -> {
                    if (checkRound == 4) vm.refresh(null)
                    lateH.postDelayed(this, CHECK_DELAY)
                }
            }
        }
    }

    // ---------- Host ----------

    override fun gestureAction(key: String) = runAction(key)

    /** Esegue un'azione di MLauncher (icona "azione" in Home). */
    private fun runAction(spec: String) {
        AppLog.i("Azione $spec")
        val key = spec.substringBefore(":")
        when (key) {
            "drawer" -> { vm.openFolderId = null; vm.overlay = Overlay.DRAWER }
            "search" -> { vm.openFolderId = null; vm.searchFocus = true; vm.overlay = Overlay.DRAWER }
            "notif" -> expandNotifications()
            "qs" -> try {
                Class.forName("android.app.StatusBarManager").getMethod("expandSettingsPanel").invoke(getSystemService("statusbar"))
            } catch (e: Exception) {
                Toast.makeText(this, "Non posso aprire le impostazioni rapide da qui", Toast.LENGTH_SHORT).show()
            }
            "recents" -> {
                val svc = MLAccessibilityService.instance
                if (svc == null) Toast.makeText(this, "Attiva il servizio di accessibilità di MLauncher", Toast.LENGTH_SHORT).show()
                else svc.recents()
            }
            "lock" -> lockScreen()
            "statusbar" -> vm.setSetting("hideStatusBar", !vm.settings.hideStatusBar)
            "dock" -> vm.setSetting("hideDock", !vm.settings.hideDock)
            "home" -> vm.goToPage(vm.homePageIdx)
            "page" -> vm.goToPage((spec.substringAfter(":").toIntOrNull() ?: 1) - 1)
            "overview" -> vm.showOverview = true
            "feed" -> if (!vm.settings.minusOn) {
                Toast.makeText(this, "Attiva la pagina dei feed nelle impostazioni", Toast.LENGTH_SHORT).show()
            } else {
                vm.openFolderId = null
                vm.overlay = Overlay.NONE
                vm.minusP = 1f
            }
            "torch" -> toggleTorch()
            "settings" -> { vm.openFolderId = null; vm.overlay = Overlay.SETTINGS }
        }
    }

    private var torchOn = false
    private var torchCb: android.hardware.camera2.CameraManager.TorchCallback? = null

    /** Accende o spegne la torcia (non serve nessun permesso). */
    private fun toggleTorch() {
        try {
            val cm = getSystemService(CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (id == null) {
                Toast.makeText(this, "Questo telefono non ha la torcia", Toast.LENGTH_SHORT).show()
                return
            }
            if (torchCb == null) {
                // tiene allineato lo stato anche se la torcia viene accesa da fuori
                val cb = object : android.hardware.camera2.CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == id) torchOn = enabled }
                }
                torchCb = cb
                cm.registerTorchCallback(cb, null)
            }
            torchOn = !torchOn
            cm.setTorchMode(id, torchOn)
        } catch (e: Exception) {
            torchOn = false
            AppLog.e("Torcia non disponibile", e)
            Toast.makeText(this, "Torcia non disponibile", Toast.LENGTH_SHORT).show()
        }
    }

    /** Barra di stato nascosta con l'azione "Barra di stato" (si rivede scorrendo dall'alto). */
    private fun applyStatusBar(hide: Boolean) {
        val c = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        if (hide) {
            c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        } else c.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
    }

    override fun launch(app: AppEntry, bounds: Rect?) {
        if (app.pkg == packageName && app.isAction) {
            runAction(app.cls.removePrefix(ACTION_PREFIX))
            return
        }
        if (app.pkg == packageName && app.cls == SETTINGS_CLS) {
            vm.openFolderId = null
            vm.overlay = Overlay.SETTINGS
            return
        }
        if (app.isPin) {
            AppLog.i("Apro il collegamento ${app.label} (${app.pkg})")
            launchedSinceStart = true
            if (!vm.launchPin(app)) Toast.makeText(this, "Impossibile aprire ${app.label}", Toast.LENGTH_SHORT).show()
            return
        }
        if (app.id in vm.locked) {
            askUnlock("Apri ${app.label}") { launchChecked(app, bounds) }
            return
        }
        launchChecked(app, bounds)
    }

    /** Chiede impronta o PIN del telefono, poi esegue [then]. Se il telefono non ha nessun blocco, apre e basta. */
    private fun askUnlock(title: String, then: () -> Unit) {
        // telefono senza blocco schermo: non c'è niente da chiedere
        if (getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure == false) {
            then()
            return
        }
        try {
            val bp = android.hardware.biometrics.BiometricPrompt.Builder(this)
                .setTitle(title)
                .setAllowedAuthenticators(
                    android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            bp.authenticate(
                android.os.CancellationSignal(),
                mainExecutor,
                object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) {
                        then()
                    }
                }
            )
        } catch (e: Exception) {
            AppLog.quiet("richiesta di sblocco app", e)
            Toast.makeText(this, "Imposta un blocco schermo sul telefono per usare il blocco app", Toast.LENGTH_LONG).show()
        }
    }

    private fun launchChecked(app: AppEntry, bounds: Rect?) {
        vm.recordLaunch(app.id)
        vm.noteLaunched(app.id)
        launchedSinceStart = true
        AppLog.i("Apro ${app.label} (${app.pkg})")
        val i = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.pkg, app.cls))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            if (vm.settings.launchAnim == "zoom" && bounds != null && bounds.width > 0f) {
                vm.launchZoom = app.icon to androidx.compose.ui.geometry.Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
                lateH.postDelayed({ vm.launchZoom = null }, 500)
            }
            val opts = if (bounds != null && bounds.width > 0f) {
                ActivityOptions.makeScaleUpAnimation(
                    window.decorView,
                    bounds.left.toInt(), bounds.top.toInt(),
                    bounds.width.toInt(), bounds.height.toInt()
                ).toBundle()
            } else null
            startActivity(i, opts)
        } catch (e: Exception) {
            AppLog.e("Impossibile aprire ${app.pkg}", e)
            Toast.makeText(this, "Impossibile aprire ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun unlockThen(title: String, then: () -> Unit) = askUnlock(title, then)

    override fun uninstall(app: AppEntry) {
        // Il dialogo di sistema parte in un'attività a parte (nuovo task), come l'apertura di una qualsiasi app:
        // lanciato come figlio della Home con il risultato, al ritorno la Home restava senza tocchi finché non si
        // passava da Recenti. L'esito si legge dalla scomparsa del pacchetto (vedi LauncherViewModel).
        val i = Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:${app.pkg}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        vm.beginUninstall(app)
        try {
            startActivity(i)
        } catch (e: Exception) {
            vm.uninstallCancelled()
        }
    }

    override fun appInfo(app: AppEntry) {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            AppLog.quiet("apertura delle informazioni dell'app", e)
            // niente
        }
    }

    override fun expandNotifications() {
        try {
            val sb = getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager")
                .getMethod("expandNotificationsPanel")
                .invoke(sb)
        } catch (e: Exception) {
            Toast.makeText(this, "Non posso aprire le notifiche da qui", Toast.LENGTH_SHORT).show()
        }
    }

    override fun requestHomeRole() {
        val rm = getSystemService(RoleManager::class.java)
        try {
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
            } else {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            }
        } catch (e: Exception) {
            AppLog.quiet("scelta della Home predefinita", e)
            // niente
        }
    }

    override fun requestLocation() {
        locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    override fun addWidget(info: AppWidgetProviderInfo) {
        cancelPending()
        val id = vm.widgetHost.allocateAppWidgetId()
        pendingWidgetId = id
        pendingInfo = info
        savePending()
        AppLog.i("Widget: aggiungo ${info.provider.flattenToShortString()} (id $id)")
        if (vm.widgetMgr.bindAppWidgetIdIfAllowed(id, info.provider)) {
            configureOrFinish(id, info)
        } else {
            val i = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            try {
                bindLauncher.launch(i)
            } catch (e: Exception) {
                cancelPending()
            }
        }
    }

    override fun exportBackup() {
        exportLauncher.launch("mlauncher-backup.json")
    }

    override fun pickWallpaperImage() {
        try {
            wallLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: Exception) {
            Toast.makeText(this, "Nessuna galleria disponibile", Toast.LENGTH_SHORT).show()
        }
    }

    override fun pickBackupFolder() {
        try {
            folderLauncher.launch(null)
        } catch (e: Exception) {
            Toast.makeText(this, "Nessuna app per scegliere le cartelle", Toast.LENGTH_SHORT).show()
        }
    }

    override fun exportTheme() {
        try {
            exportThemeLauncher.launch("mio-tema-mlauncher.json")
        } catch (e: Exception) {
            Toast.makeText(this, "Nessuna app per scegliere i file", Toast.LENGTH_SHORT).show()
        }
    }

    override fun importTheme() {
        try {
            importThemeLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        } catch (e: Exception) {
            Toast.makeText(this, "Nessuna app per scegliere i file", Toast.LENGTH_SHORT).show()
        }
    }

    override fun pickFont() {
        try {
            fontLauncher.launch(arrayOf("font/ttf", "font/otf", "font/sfnt", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"))
        } catch (e: Exception) {
            Toast.makeText(this, "Nessuna app per scegliere i file", Toast.LENGTH_SHORT).show()
        }
    }

    override fun importBackup() {
        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    override fun openListenerSettings() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (e: Exception) { AppLog.quiet("apertura dell'accesso alle notifiche", e) }
    }

    override fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (e: Exception) { AppLog.quiet("apertura dell'accessibilità", e) }
    }

    override fun restartLauncher() {
        val i = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(i)
        finishAffinity()
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    override fun lockScreen(): Boolean {
        val svc = MLAccessibilityService.instance
        if (svc == null) {
            Toast.makeText(this, "Attiva il servizio di accessibilità di MLauncher", Toast.LENGTH_SHORT).show()
            return false
        }
        return svc.lock()
    }

    override fun webSearch(query: String) {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) { AppLog.quiet("ricerca sul web", e) }
    }

    override fun requestBluetooth() {
        btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }

    override fun openClockApp() {
        try {
            startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { AppLog.quiet("apertura dell'orologio", e) }
    }

    companion object {
        private const val REQ_CONFIGURE = 7001
        private const val REQ_RECONFIGURE = 7002
        /** dopo quanto (ms) si controlla che la Home si veda */
        private const val CHECK_DELAY = 1200L
        /** le Home aperte in questo processo (ne deve restare una sola) */
        private val alive = ArrayList<java.lang.ref.WeakReference<MainActivity>>()
        private var instances = 0
        /** ultima volta che la Home è stata riaperta dalla rete di sicurezza */
        private var lastRecreateAt = 0L
    }
}
