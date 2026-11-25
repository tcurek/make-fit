package com.makefit

import android.app.Application
import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

class MainActivity : ComponentActivity() {
    private val reminderDestination = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        reminderDestination.value = intent.getStringExtra("reminderDestination")
    }

    override fun onResume() {
        super.onResume()
        Reminders.reconcile(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        reminderDestination.value = intent.getStringExtra("reminderDestination")
        setContent {
            MakeFitApp(reminderDestination = reminderDestination.value, onReminderOpened = { reminderDestination.value = null })
        }
    }
}
class FitViewModel(application: Application) : AndroidViewModel(application) {
    val repository = Repository(Room.databaseBuilder(application, FitDatabase::class.java, "make-fit.db").addMigrations(FitDatabase.MIGRATION_1_2, FitDatabase.MIGRATION_2_3, FitDatabase.MIGRATION_3_4, FitDatabase.MIGRATION_4_5).build())
    val state = repository.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val text = backupJson.encodeToString(repository.snapshot())
        val resolver = getApplication<Application>().contentResolver
        requireNotNull(resolver.openOutputStream(uri, "wt")) { "Cannot open the backup destination." }.bufferedWriter().use { it.write(text) }
    }
    suspend fun exportCsv(uri: Uri, request: CsvExportRequest) = withContext(Dispatchers.IO) {
        val snapshot = repository.snapshot()
        val resolver = getApplication<Application>().contentResolver
        requireNotNull(resolver.openOutputStream(uri, "wt")) { "Cannot open the CSV destination." }
            .bufferedWriter(Charsets.UTF_8).use { snapshot.writeCsv(request, it) }
    }
    suspend fun readBackup(uri: Uri): Backup = withContext(Dispatchers.IO) {
        val resolver = getApplication<Application>().contentResolver
        val bytes = requireNotNull(resolver.openInputStream(uri)) { "Cannot open this file." }.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= 10 * 1024 * 1024) { "Backup exceeds the 10 MB safety limit." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        decodeBackup(bytes.toString(Charsets.UTF_8))
    }
    override fun onCleared() { repository.db.close() }
}
