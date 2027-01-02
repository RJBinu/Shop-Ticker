package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ShoppingRepository
import com.example.domain.DayNameFormatter
import com.example.domain.ShoppingTextParser
import kotlinx.coroutines.launch
import com.example.ui.theme.AppIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    noteId: Long,
    repository: ShoppingRepository,
    onBack: () -> Unit,
    onListCreated: (Long) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val headerFocusRequester = remember { FocusRequester() }

    var loaded by remember(noteId) { mutableStateOf(noteId == 0L) }
    var header by remember(noteId) { mutableStateOf("") }
    var body by remember(noteId) { mutableStateOf("") }
    var createdAt by remember(noteId) { mutableLongStateOf(System.currentTimeMillis()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(noteId) {
        if (noteId > 0L) {
            val existing = repository.getNoteById(noteId)
            if (existing != null) {
                header = existing.header
                body = existing.body
                createdAt = existing.createdAt
            }
            loaded = true
        } else {
            headerFocusRequester.requestFocus()
        }
    }

    fun saveAndExit() {
        scope.launch {
            repository.saveNote(
                noteId = noteId,
                header = header,
                body = body,
                createdAt = createdAt
            )
            onBack()
        }
    }

    fun createListFromCurrentNote() {
        scope.launch {
            val newListId = repository.createListFromNote(title = header, body = body)
            if (newListId != null) {
                repository.saveNote(
                    noteId = noteId,
                    header = header,
                    body = body,
                    createdAt = createdAt
                )
                onListCreated(newListId)
            } else {
                snackbarHostState.showSnackbar("Add at least one item line to create a list")
            }
        }
    }

    BackHandler(enabled = loaded) {
        saveAndExit()
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = { saveAndExit() },
                        modifier = Modifier.testTag("note_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
                        )
                    }
                },
                title = {
                    Text(
                        text = if (noteId > 0L) "Edit Note" else "New Note",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                actions = {
                    if (body.isNotBlank()) {
                        IconButton(
                            onClick = { createListFromCurrentNote() },
                            modifier = Modifier.testTag("note_editor_to_list_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.AddShoppingCart,
                                contentDescription = "Create shopping list from note",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (noteId > 0L) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("note_delete_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.DeleteOutline,
                                contentDescription = "Delete note",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                            )
                        }
                    }
                    IconButton(
                        onClick = { saveAndExit() },
                        modifier = Modifier.testTag("note_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Save note",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = if (isDark) {
                        Color.Transparent
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    unfocusedContainerColor = if (isDark) {
                        Color.Transparent
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    }
                )
                // Creation Date & Time badge (always stamped from time of creation)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(
                        alpha = if (isDark) 0.55f else 0.85f
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.40f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Created ${DayNameFormatter.formatDateTimeSubtitle(createdAt)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("note_created_timestamp")
                        )
                    }
                }

                // Header section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Header",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = header,
                        onValueChange = { header = it },
                        placeholder = { Text("Note header / title") },
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(headerFocusRequester)
                            .testTag("note_header_input")
                    )
                }

                // Body section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Body",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        placeholder = { Text("Write your notes here...") },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        minLines = 10,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .testTag("note_body_input")
                    )
                }

                if (body.isNotBlank()) {
                    val detectedItemCount = remember(body) {
                        ShoppingTextParser.parseList(body).size
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (detectedItemCount > 0) {
                            Text(
                                text = "$detectedItemCount line${if (detectedItemCount == 1) "" else "s"} ready to turn into a shopping list",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .testTag("note_detected_item_count")
                            )
                        }
                        FilledTonalButton(
                            onClick = { createListFromCurrentNote() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("note_create_list_cta")
                        ) {
                            Icon(
                                imageVector = AppIcons.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (detectedItemCount > 0) {
                                    "Create Shopping List ($detectedItemCount item${if (detectedItemCount == 1) "" else "s"})"
                                } else {
                                    "Create Shopping List from Note"
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            title = { Text("Delete note?") },
            text = { Text("This note will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            repository.deleteNote(noteId)
                            onBack()
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
