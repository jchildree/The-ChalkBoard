package org.greensidegaming.chalkboard.ui.documents

import org.greensidegaming.chalkboard.ui.launchWrite
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.inbox.Attachment
import org.greensidegaming.chalkboard.data.inbox.DocumentFiles
import org.greensidegaming.chalkboard.data.inbox.PaperDao
import org.greensidegaming.chalkboard.data.inbox.PaperEntity
import org.greensidegaming.chalkboard.data.inbox.PaperKind
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.util.UUID

class DocumentsViewModel(
    paperDao: PaperDao,
    private val syncRepository: SyncRepository,
    val files: DocumentFiles,
) : ViewModel() {

    /** Null until the first read, so a screen can tell "loading" from "none". */
    val documents: StateFlow<List<PaperEntity>?> =
        paperDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun addFile(resolver: ContentResolver, uri: Uri): Attachment? = files.add(resolver, uri)

    /** Creates the document when id is null. */
    fun save(id: String?, title: String, description: String, kind: PaperKind, filesJson: String, confirm: Boolean) {
        viewModelScope.launchWrite {
            val target = id ?: syncRepository.createDocument(title.trim(), kind, UUID.randomUUID().toString())
            syncRepository.saveDocument(target, title.trim(), description.trim(), kind, filesJson)
            if (confirm) syncRepository.confirmDocument(target)
        }
    }

    fun delete(id: String) {
        viewModelScope.launchWrite { syncRepository.deleteDocument(id) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                DocumentsViewModel(app.database.paperDao(), app.syncRepository, app.documentFiles)
            }
        }
    }
}
