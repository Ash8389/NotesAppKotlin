package com.example.notes.data.model.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.notes.data.model.NotesDataModel
import com.example.notes.data.model.SyncState
import com.example.notes.repository.NoteRepository
import com.example.notes.repository.SupabaseNotesRepository
import com.example.notes.util.ConnectivityObserver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import com.example.notes.repository.SupabaseAuthRepository
import io.github.jan.supabase.gotrue.SessionStatus
import javax.inject.Inject

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: NoteRepository,
    private val supabaseRepo: SupabaseNotesRepository,
    private val connectivityObserver: ConnectivityObserver,
    private val authRepository: SupabaseAuthRepository
) : ViewModel() {

    private val _notes = MutableStateFlow<List<NotesDataModel>>(emptyList())
    val notes: StateFlow<List<NotesDataModel>> = _notes.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    init {
        // Observe local database changes and filter out deleted notes for the UI
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                repository.getAllNotes().distinctUntilChanged(),
                authRepository.sessionStatus,
                _searchQuery
            ) { notes, status, query ->
                val userId = authRepository.getCurrentUserId() ?: ""
                if (status is SessionStatus.Authenticated) {
                    notes.filter { note ->
                        val matchesUser = note.userId == userId
                        val isNotDeleted = note.syncState != SyncState.DELETED
                        val matchesQuery = note.title.contains(query, ignoreCase = true)
                        matchesUser && isNotDeleted && matchesQuery
                    }
                } else {
                    emptyList()
                }
            }.collect { list ->
                _notes.value = list
                sort()
            }
        }

        // Initial sync from remote
        syncNotes()

        // Observe network status to sync pending notes when online
        connectivityObserver.observe()
            .onEach { status ->
                if (status == ConnectivityObserver.Status.Available) {
                    syncPendingNotes()
                }
            }
            .launchIn(viewModelScope)

        // Trigger sync when user logs in
        viewModelScope.launch {
            authRepository.sessionStatus.collect { status ->
                if (status is SessionStatus.Authenticated) {
                    syncNotes()
                }
            }
        }
    }

    // Sync pending inserts, updates, and deletes
    private fun syncPendingNotes() = viewModelScope.launch(Dispatchers.IO) {
        val allNotes = repository.getAllNotes().first()

        // Sync pending inserts/updates
        val pendingNotes = allNotes.filter { it.syncState == SyncState.PENDING }
        pendingNotes.forEach { note ->
            try {
                supabaseRepo.uploadNoteToSupabase(note)
                repository.updateNote(note.copy(syncState = SyncState.SYNCED))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Sync pending deletes
        val deletedNotes = allNotes.filter { it.syncState == SyncState.DELETED }
        deletedNotes.forEach { note ->
            try {
                supabaseRepo.deleteNoteFromSupabase(note.id)
                repository.deleteNote(note) // Permanent local delete after remote delete
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Sync all notes (remote -> local)
    // Sync all notes (remote -> local)
    private suspend fun syncNotesSuspend() {
        try {
            val remoteNotes = supabaseRepo.fetchNotesFromSupabase()
            val localNotes = repository.getAllNotes().first()
            val localNotesMap = localNotes.associateBy { it.id }
            
            remoteNotes.forEach { remoteNote ->
                val localNote = localNotesMap[remoteNote.id]
                if (localNote == null) {
                    repository.addNote(remoteNote.copy(syncState = SyncState.SYNCED))
                } else if (localNote.syncState == SyncState.SYNCED) {
                    repository.addNote(remoteNote.copy(syncState = SyncState.SYNCED))
                }
            }

            // identify and delete local notes that are not in remote
            val remoteNoteIds = remoteNotes.map { it.id }.toSet()
            localNotes.forEach { localNote ->
                 if (localNote.id !in remoteNoteIds && localNote.syncState == SyncState.SYNCED) {
                     repository.deleteNote(localNote)
                 }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun syncNotes() = viewModelScope.launch(Dispatchers.IO) {
        syncNotesSuspend()
    }

    fun refreshNotes() = viewModelScope.launch(Dispatchers.IO) {
        _isRefreshing.value = true
        syncNotesSuspend()
        _isRefreshing.value = false
    }


    fun sort() = _notes.update { 
        it.sortedWith(compareByDescending<NotesDataModel> { note -> note.isPinned }
            .thenByDescending { note -> note.date }) 
    }

    // ------------------------------------------------------------------
    // Add note locally, mark as pending for sync
    // ------------------------------------------------------------------
    fun addNotes(newNote: NotesDataModel) = viewModelScope.launch {
        val userId = authRepository.getCurrentUserId() ?: ""
        if (userId.isNotEmpty()) {
            repository.addNote(newNote.copy(syncState = SyncState.PENDING, userId = userId))
            syncPendingNotes() // Attempt to sync immediately if online
        }
    }

    // ------------------------------------------------------------------
    // Update both local + Supabase
    // ------------------------------------------------------------------
    private fun updateNotes(note: NotesDataModel) = viewModelScope.launch {
        repository.updateNote(note.copy(syncState = SyncState.PENDING))
        syncPendingNotes() // Attempt to sync immediately if online
    }

    // ------------------------------------------------------------------
    // Soft delete locally, then sync deletion
    // ------------------------------------------------------------------
    private fun deleteNotes(note: NotesDataModel) = viewModelScope.launch {
        repository.updateNote(note.copy(syncState = SyncState.DELETED))
        syncPendingNotes() // Attempt to sync deletion immediately if online
    }

    fun deleteAllNotes(noteList: List<NotesDataModel>) {
        noteList.forEach { deleteNotes(it) }
    }

    fun pinNotes(noteList: List<NotesDataModel>, pinned: Boolean) = viewModelScope.launch {
        noteList.forEach { note ->
            val updated = note.copy(isPinned = !pinned)
            updateNotes(updated)
        }
    }

    fun updateNotesColor(noteList: List<NotesDataModel>, colorIndex: Int) = viewModelScope.launch {
        noteList.forEach { note ->
            val updated = note.copy(colorIndex = colorIndex)
            updateNotes(updated)
        }
    }

    suspend fun getNoteById(noteId: String): NotesDataModel? {
        return try {
            repository.getNoteById(noteId)
        } catch (e: Exception) {
            null
        }
    }
}
