package com.ideasapp.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ideasapp.data.local.InsightReportEntity
import com.ideasapp.data.local.MemoryFactEntity
import com.ideasapp.domain.brain.BrainLevelInfo
import com.ideasapp.domain.brain.BrainQuestion
import com.ideasapp.domain.brain.BrainResponseParser
import com.ideasapp.domain.brain.BrainSuggestion
import com.ideasapp.domain.brain.DepartmentMomentum
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.ui.theme.IdeasColors
import com.ideasapp.ui.viewmodel.MainUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AIBrainScreen(
    uiState: MainUiState,
    isStudying: Boolean,
    onRunStudyNow: () -> Unit,
    onAnswerQuestion: (InsightReportEntity, BrainQuestion, String) -> Unit,
    onApplySuggestion: (InsightReportEntity, BrainSuggestion) -> Unit,
    onAddManualRule: (String) -> Unit,
    onDeleteFact: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTeachDialog by remember { mutableStateOf(false) }

    val totalEntries = uiState.entries.size
    val doneEntries = uiState.entries.count { EntryStatus.fromString(it.status) == EntryStatus.DONE }
    val completionPct = if (totalEntries == 0) 0 else ((doneEntries * 100f) / totalEntries).roundToInt()
    val levelInfo = BrainLevelInfo.compute(
        totalEntries = totalEntries,
        totalFacts = uiState.memoryFacts.size,
        totalReports = uiState.insightReports.size
    )
    val latestReport = uiState.insightReports.firstOrNull()
    val globalMemory = uiState.projectMemories.firstOrNull { it.scopeType == "GLOBAL" }
    val projectMemories = uiState.projectMemories.filter { it.scopeType == "PROJECT" }

    val momentums = uiState.departments.map { dept ->
        val deptEntries = uiState.entries.filter { it.departmentId == dept.id }
        DepartmentMomentum(
            departmentId = dept.id,
            departmentName = dept.name,
            colorHex = dept.colorHex,
            openCount = deptEntries.count { EntryStatus.fromString(it.status) == EntryStatus.OPEN },
            doneCount = deptEntries.count { EntryStatus.fromString(it.status) == EntryStatus.DONE },
            overdueCount = deptEntries.count {
                DateHorizonResolver.isOverdue(EntryStatus.fromString(it.status), it.dueAtMillis)
            }
        )
    }.sortedByDescending { it.totalCount }

    val unansweredQuestions = latestReport?.let {
        BrainResponseParser.decodeQuestions(it.questionsJson).filter { q -> !q.answered }
    }.orEmpty()

    val suggestions = latestReport?.let {
        BrainResponseParser.decodeSuggestions(it.suggestionsJson)
    }.orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Brain", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Learns your projects, tone & progress day by day",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { showTeachDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Teach")
                }
            }
        }

        // Hero Gradient Mind Growth Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF4338CA), Color(0xFF6D28D9), Color(0xFF7C3AED))
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.2f),
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    "Level ${levelInfo.level} · ${levelInfo.title}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (uiState.settings.autoBrainStudyEnabled) "Auto-studying daily + on every edit"
                                    else "Manual study mode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { levelInfo.progressToNext },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = Color(0xFFFBBF24),
                        trackColor = Color.White.copy(alpha = 0.22f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HeroStat("Notes", "$totalEntries")
                        HeroStat("Rules", "${uiState.memoryFacts.size}")
                        HeroStat("Projects", "${projectMemories.size}")
                        HeroStat("Done", "$completionPct%")
                    }

                    Button(
                        onClick = onRunStudyNow,
                        enabled = !isStudying && totalEntries > 0,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF4338CA),
                            disabledContainerColor = Color.White.copy(alpha = 0.55f)
                        )
                    ) {
                        if (isStudying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF4338CA)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Investigating your notes & tone…", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Investigate & Learn Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Ask Me: Clarifying Questions from AI
        if (latestReport != null && unansweredQuestions.isNotEmpty()) {
            item {
                SectionTitle(Icons.Rounded.QuestionAnswer, "Questions to Help Me Learn (${unansweredQuestions.size})")
            }
            items(unansweredQuestions, key = { it.id }) { question ->
                QuestionAnswerCard(
                    question = question,
                    onSubmitAnswer = { answer -> onAnswerQuestion(latestReport, question, answer) }
                )
            }
        }

        // Department Progress Comparison Bars
        if (momentums.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SectionTitle(Icons.Rounded.Insights, "Department Progress Comparison")
                        momentums.forEach { m ->
                            val animProgress by animateFloatAsState(
                                targetValue = m.completionFraction,
                                label = "dept_prog_${m.departmentId}"
                            )
                            val tint = IdeasColors.parseHexOrDefault(m.colorHex)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(tint)
                                        )
                                        Text(m.departmentName, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(
                                        text = buildString {
                                            append("${m.doneCount}/${m.totalCount} done")
                                            if (m.overdueCount > 0) append(" · ${m.overdueCount} overdue")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (m.overdueCount > 0) IdeasColors.OverdueRose
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { animProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = tint,
                                    trackColor = tint.copy(alpha = 0.14f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Latest AI Investigation Report
        if (latestReport != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    latestReport.periodLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(latestReport.headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(latestReport.progressSummary, style = MaterialTheme.typography.bodyMedium)
                        if (latestReport.patternsDetected.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        "PATTERNS & TONE OBSERVED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(latestReport.patternsDetected, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Smart Suggestions
        if (latestReport != null && suggestions.isNotEmpty()) {
            item {
                SectionTitle(Icons.Rounded.TipsAndUpdates, "Smart Suggestions")
            }
            items(suggestions) { sug ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (sug.applied) Icons.Rounded.CheckCircle else Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = if (sug.applied) IdeasColors.ActionsEmerald else MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sug.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(sug.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!sug.applied && sug.actionType == "CREATE_PROJECT" && !sug.projectName.isNullOrBlank()) {
                            Button(
                                onClick = { onApplySuggestion(latestReport, sug) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Create")
                            }
                        }
                    }
                }
            }
        }

        // Global Tone Profile
        if (globalMemory != null && (globalMemory.summary.isNotBlank() || globalMemory.toneNotes.isNotBlank())) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Your Style & Tone Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (globalMemory.summary.isNotBlank()) {
                            Text(globalMemory.summary, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (globalMemory.toneNotes.isNotBlank()) {
                            Text(
                                "Tone: ${globalMemory.toneNotes}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (globalMemory.progressNotes.isNotBlank()) {
                            Text(
                                "Focus: ${globalMemory.progressNotes}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Project Knowledge Cards
        if (projectMemories.isNotEmpty()) {
            item {
                SectionTitle(Icons.Rounded.Folder, "What AI Knows About Your Projects")
            }
            items(projectMemories, key = { it.id }) { mem ->
                val projName = uiState.projectName(mem.scopeId) ?: "Project"
                val deptName = uiState.projects.firstOrNull { it.id == mem.scopeId }
                    ?.let { uiState.departmentName(it.departmentId) }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (deptName != null) "$deptName › $projName" else projName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (mem.summary.isNotBlank()) {
                            Text(mem.summary, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (mem.progressNotes.isNotBlank()) {
                            Text(
                                "Progress: ${mem.progressNotes}",
                                style = MaterialTheme.typography.labelMedium,
                                color = IdeasColors.ActionsEmerald
                            )
                        }
                        val tags = mem.vocabularyCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
                        if (tags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                tags.forEach { tag ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Learned Routing Rules (Memory Facts)
        item {
            SectionTitle(Icons.Rounded.AutoAwesome, "Learned Routing Rules (${uiState.memoryFacts.size})")
        }
        if (uiState.memoryFacts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No rules yet! As you save notes, move items, answer AI questions, or tap \"Investigate & Learn Now\", your AI Brain stores rules here so short voice notes get routed automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(uiState.memoryFacts, key = { it.id }) { fact ->
                MemoryFactRow(fact = fact, onDelete = { onDeleteFact(fact.id) })
            }
        }
    }

    if (showTeachDialog) {
        var ruleDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTeachDialog = false },
            title = { Text("Teach AI a Rule") },
            text = {
                OutlinedTextField(
                    value = ruleDraft,
                    onValueChange = { ruleDraft = it },
                    placeholder = { Text("e.g. \"When I say exam PDF, always file under Production › Product Update\"") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualRule(ruleDraft)
                        showTeachDialog = false
                    },
                    enabled = ruleDraft.isNotBlank()
                ) { Text("Save Rule") }
            },
            dismissButton = {
                TextButton(onClick = { showTeachDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HeroStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
    }
}

@Composable
private fun SectionTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun QuestionAnswerCard(
    question: BrainQuestion,
    onSubmitAnswer: (String) -> Unit
) {
    var answer by remember(question.id) { mutableStateOf("") }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(question.question, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (question.context.isNotBlank()) {
                Text(
                    question.context,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    placeholder = { Text("Type your answer…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                IconButton(
                    onClick = { if (answer.isNotBlank()) onSubmitAnswer(answer.trim()) },
                    enabled = answer.isNotBlank()
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Save answer",
                        tint = if (answer.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryFactRow(fact: MemoryFactEntity, onDelete: () -> Unit) {
    val badgeLabel = when (fact.source) {
        "USER_ANSWER" -> "You taught"
        "AUTO_LEARN" -> "Correction"
        else -> "AI studied"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    badgeLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(fact.factText, style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove rule", modifier = Modifier.size(18.dp))
            }
        }
    }
}
