package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.NoteEntity
import com.example.data.ShoppingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesViewModel(
    private val repository: ShoppingRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val notes: StateFlow<List<NoteEntity>> = combine(
        repository.allNotes,
        _searchQuery
    ) { allNotes, query ->
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) {
            allNotes
        } else {
            allNotes.filter {
                it.header.lowercase().contains(clean) ||
                    it.body.lowercase().contains(clean)
            }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val totalNoteCount: StateFlow<Int> = repository.allNotes
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val trashedNotes: StateFlow<List<NoteEntity>> = repository.trashedNotes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    fun restoreNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.restoreNoteFromTrash(note.id)
        }
    }

    fun restoreNoteFromTrash(note: NoteEntity) {
        viewModelScope.launch {
            repository.restoreNoteFromTrash(note.id)
        }
    }

    fun permanentlyDeleteNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.permanentlyDeleteNote(note.id)
        }
    }

    fun emptyNotesTrash() {
        viewModelScope.launch {
            repository.emptyNotesTrash()
        }
    }

    class Factory(
        private val repository: ShoppingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotesViewModel(repository) as T
        }
    }
}
