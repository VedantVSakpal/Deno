package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.TaskPriority
import com.example.ui.components.DenoEmptyState
import com.example.ui.components.DenoGlassCard
import com.example.ui.components.DenoSectionHeader
import com.example.ui.theme.DenoAmber
import com.example.ui.theme.DenoCyan
import com.example.ui.theme.DenoEmerald
import com.example.ui.theme.DenoObsidian
import com.example.ui.theme.DenoSurface
import com.example.ui.theme.DenoSurfaceBorder
import com.example.ui.viewmodel.DenoViewModel
import com.example.ui.viewmodel.LoadableList

@Composable
fun ProductivityScreen(viewModel: DenoViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Tasks", "Notes", "Email", "Calendar")

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text("PRODUCTIVITY", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("Tasks, notes, AI email assistant & calendar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> TasksTab(viewModel)
                1 -> NotesTab(viewModel)
                2 -> EmailTab(viewModel)
                else -> CalendarTab(viewModel)
            }
        }
    }
}

@Composable
private fun TasksTab(viewModel: DenoViewModel) {
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val tasks = (tasksState as? LoadableList.Ready)?.items.orEmpty()

    var title by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(TaskPriority.NORMAL) }

    DenoGlassCard {
        DenoSectionHeader("NEW TASK OR REMINDER")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Task title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("task_title_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = due,
            onValueChange = { due = it },
            label = { Text("Due label (optional)") },
            placeholder = { Text("Tomorrow 9:00 AM") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TaskPriority.entries.forEach { p ->
                FilterChip(
                    selected = priority == p,
                    onClick = { priority = p },
                    label = { Text(p.label) }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                viewModel.addTask(title, "", due, priority)
                title = ""
                due = ""
            },
            enabled = title.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_task_button")
        ) {
            Text("Add Task")
        }
    }

    if (tasks.isEmpty()) {
        DenoEmptyState(
            icon = Icons.Rounded.CheckCircle,
            title = "All clear, Sir",
            message = "Add tasks here or tell DENO by voice to create reminders."
        )
    } else {
        tasks.forEach { task ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DenoSurface,
                border = BorderStroke(1.dp, if (task.priority == "HIGH") DenoAmber.copy(alpha = 0.55f) else DenoSurfaceBorder)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.toggleTask(task) }) {
                        Icon(
                            imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Toggle task completion",
                            tint = if (task.completed) DenoEmerald else DenoCyan
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                        val meta = buildList {
                            if (task.dueLabel.isNotBlank()) add(task.dueLabel)
                            add(task.priority)
                        }.joinToString(" · ")
                        Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesTab(viewModel: DenoViewModel) {
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val notes = (notesState as? LoadableList.Ready)?.items.orEmpty()

    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }

    DenoGlassCard {
        DenoSectionHeader("NEW PERSONAL NOTE")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("note_title_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            label = { Text("Content") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("note_content_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                viewModel.addNote(title, content, category)
                title = ""
                content = ""
            },
            enabled = title.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_note_button")
        ) {
            Text("Save Note")
        }
    }

    if (notes.isEmpty()) {
        DenoEmptyState(
            icon = Icons.Rounded.Notes,
            title = "No notes saved",
            message = "Store ideas, summaries, and project details synced securely to your account."
        )
    } else {
        notes.forEach { note ->
            DenoGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(note.title, style = MaterialTheme.typography.titleMedium)
                        Text(note.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = DenoCyan)
                    }
                    IconButton(onClick = { viewModel.deleteNote(note.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (note.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(note.content, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun EmailTab(viewModel: DenoViewModel) {
    val draft by viewModel.emailDraft.collectAsStateWithLifecycle()
    val drafting by viewModel.isDraftingEmail.collectAsStateWithLifecycle()
    var instruction by remember { mutableStateOf("") }

    DenoGlassCard {
        DenoSectionHeader("AI EMAIL ASSISTANT", "Drafts require your review and confirmation before handoff")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = instruction,
            onValueChange = { instruction = it },
            label = { Text("Describe the email to write") },
            placeholder = { Text("Request leave tomorrow to my professor") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("email_instruction_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { viewModel.generateEmailDraft(instruction) },
            enabled = instruction.isNotBlank() && !drafting,
            colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("draft_email_button")
        ) {
            if (drafting) CircularProgressIndicator(color = DenoObsidian, strokeWidth = 2.dp)
            else Text("Generate Email Draft")
        }
    }

    if (draft == null) {
        DenoEmptyState(
            icon = Icons.Rounded.Email,
            title = "No active draft",
            message = "Describe your email and DENO will compose it with your preferred language and tone."
        )
    } else {
        val current = draft!!
        DenoGlassCard(borderColor = DenoCyan.copy(alpha = 0.55f)) {
            Text("DRAFT READY", style = MaterialTheme.typography.labelMedium, color = DenoCyan)
            Spacer(modifier = Modifier.height(6.dp))
            Text("To: ${current.to.ifBlank { "(select recipient in mail app)" }}", style = MaterialTheme.typography.bodyMedium)
            Text("Subject: ${current.subject}", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(current.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { viewModel.confirmAndSendEmail(current) },
                colors = ButtonDefaults.buttonColors(containerColor = DenoEmerald, contentColor = DenoObsidian),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("send_email_confirm_button")
            ) {
                Text("Review & Open Mail App")
            }
        }
    }
}

@Composable
private fun CalendarTab(viewModel: DenoViewModel) {
    var eventTitle by remember { mutableStateOf("") }
    var eventDesc by remember { mutableStateOf("") }

    DenoGlassCard {
        DenoSectionHeader("CALENDAR & BRIEFING", "Opens your native Google/Outlook calendar app directly")
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = eventTitle,
            onValueChange = { eventTitle = it },
            label = { Text("Event title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("calendar_title_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = eventDesc,
            onValueChange = { eventDesc = it },
            label = { Text("Notes / Agenda") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = {
                viewModel.controls.createCalendarEvent(eventTitle, eventDesc)
                eventTitle = ""
                eventDesc = ""
            },
            enabled = eventTitle.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = DenoCyan, contentColor = DenoObsidian),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_event_button")
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
            Text("  Add to Calendar")
        }
    }

    DenoGlassCard {
        DenoSectionHeader("DAILY BRIEFING")
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                viewModel.handleUserInput("Give me a concise daily productivity briefing with practical priorities for today.")
            },
            colors = ButtonDefaults.buttonColors(containerColor = DenoSurfaceBorder, contentColor = DenoCyan),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("daily_briefing_button")
        ) {
            Text("Generate Today's Briefing")
        }
    }
}
