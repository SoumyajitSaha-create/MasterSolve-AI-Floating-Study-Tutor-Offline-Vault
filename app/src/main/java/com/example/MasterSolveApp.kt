package com.example

import android.app.Application
import com.example.data.ai.AiTutorRepository
import com.example.data.local.ImageFileStore
import com.example.data.local.MasterSolveDatabase
import com.example.data.prefs.SecurePreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.repository.QuestionVaultRepository
import com.example.overlay.ActiveSolveSession
import com.example.overlay.ScreenCaptureManager
import com.example.util.AudioTutorController
import com.example.util.NetworkMonitor
import com.example.util.PdfRevisionExporter
import com.example.util.PomodoroTimerEngine

class MasterSolveApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // NOTE: Firebase App Check is intentionally initialized in MainActivity.onCreate(this, intent),
        // never in Application.onCreate(), so launch Intent extras (FIREBASE_APPCHECK_DEBUG_TOKEN) are preserved.
        container = AppContainer(this)
    }
}

class AppContainer(app: Application) {
    val prefs: SecurePreferences = SecurePreferences(app)
    val database: MasterSolveDatabase = MasterSolveDatabase.getInstance(app)
    val imageStore: ImageFileStore = ImageFileStore(app)
    val firestoreSync: FirestoreSyncRepository by lazy { FirestoreSyncRepository(app) }
    val vaultRepository: QuestionVaultRepository by lazy {
        QuestionVaultRepository(
            dao = database.savedQuestionDao(),
            imageStore = imageStore,
            firestoreSync = firestoreSync,
            prefs = prefs
        )
    }
    val aiTutorRepository: AiTutorRepository by lazy { AiTutorRepository(prefs) }
    val audioTutor: AudioTutorController = AudioTutorController(app)
    val pdfExporter: PdfRevisionExporter = PdfRevisionExporter(app)
    val pomodoro: PomodoroTimerEngine = PomodoroTimerEngine()
    val networkMonitor: NetworkMonitor = NetworkMonitor(app)
    val screenCaptureManager: ScreenCaptureManager = ScreenCaptureManager(app)
    val activeSession: ActiveSolveSession by lazy {
        ActiveSolveSession(
            aiRepo = aiTutorRepository,
            vaultRepo = vaultRepository,
            imageStore = imageStore,
            prefs = prefs
        )
    }
}
