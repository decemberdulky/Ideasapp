package com.ideasapp.domain.classifier

import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.domain.model.ClassifierTier
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.domain.model.ParsedDraftItem
import com.ideasapp.domain.model.SuggestedDestination
import com.ideasapp.domain.model.TaxonomySnapshot
import com.ideasapp.domain.model.WeekEndDay
import java.time.LocalDateTime

/**
 * Tier 1 offline deterministic classifier.
 * Matches spoken/typed English statements to:
 *  - Department
 *  - Project (scoped inside Department)
 *  - Folder (Ideas / Actions / To-Dos / Later / custom folder)
 *  - Due Date / Horizon Bucket (using NaturalDateParser)
 * Also incorporates learned FeedbackTerm weights from past user corrections.
 */
class LocalRuleClassifier {

    /**
     * Parses full spoken/typed commands including explicit creation requests such as:
     *  - "Create a new department production, project product update, and add two actions: open PDF and read PDF"
     *  - "Create a department called production and add to tasks update the new exam 100 questions"
     * Falls back cleanly to single-item classify() for normal thoughts.
     */
    fun classifyCommand(
        rawInput: String,
        taxonomy: TaxonomySnapshot,
        now: LocalDateTime = LocalDateTime.now(),
        defaultReminderHour: Int = 9,
        weekEndDay: WeekEndDay = WeekEndDay.SUNDAY,
        laterDefaultBucket: DateBucket = DateBucket.NONE
    ): List<ParsedDraftItem> {
        val text = rawInput.trim()
        if (text.isEmpty()) return emptyList()

        val deptMatch = Regex(
            "(?:create|add|make|new)\\s+(?:a\\s+)?(?:new\\s+)?department\\s+(?:called\\s+|named\\s+)?([a-zA-Z0-9][a-zA-Z0-9 &_-]{0,40}?)(?=\\s*(?:,|\\.|\\band\\b|\\bproject\\b|\\badd\\b|\\bwith\\b|$))",
            RegexOption.IGNORE_CASE
        ).find(text)

        val projMatch = Regex(
            "(?:create\\s+(?:a\\s+)?(?:new\\s+)?)?project\\s+(?:called\\s+|named\\s+)?([a-zA-Z0-9][a-zA-Z0-9 &_-]{0,40}?)(?=\\s*(?:,|\\.|\\band\\b|\\badd\\b|\\bwith\\b|:|$))",
            RegexOption.IGNORE_CASE
        ).find(text)

        val addMatch = Regex(
            "(?:and\\s+)?add\\s+(?:to\\s+)?(?:(?:one|two|three|four|five|\\d+)\\s+)?(ideas?|actions?|to[-\\s]?dos?|tasks?|later)(?:\\s*[:\\-,]\\s*|\\s+)(.+)$",
            RegexOption.IGNORE_CASE
        ).find(text)

        if (deptMatch != null || projMatch != null) {
            val rawDeptName = deptMatch?.groupValues?.get(1)?.trim()
                ?.replace(Regex("\\s+"), " ")
            val rawProjName = projMatch?.groupValues?.get(1)?.trim()
                ?.replace(Regex("\\s+"), " ")

            val matchedDept = rawDeptName?.let { name ->
                taxonomy.departments.firstOrNull { it.name.equals(name, ignoreCase = true) }
            }
            val deptTitle = rawDeptName?.toTitleCase()

            val matchedProj = rawProjName?.let { pName ->
                taxonomy.projects.firstOrNull {
                    !it.archived && it.name.equals(pName, ignoreCase = true) &&
                        (matchedDept == null || it.departmentId == matchedDept.id)
                }
            }
            val projTitle = rawProjName?.toTitleCase() ?: "General"

            val kindToken = addMatch?.groupValues?.get(1)?.lowercase()
            val folderKind = when {
                kindToken == null -> FolderKind.IDEAS
                kindToken.startsWith("action") -> FolderKind.ACTIONS
                kindToken.startsWith("task") || kindToken.startsWith("to") -> FolderKind.TODOS
                kindToken.startsWith("later") -> FolderKind.LATER
                else -> FolderKind.IDEAS
            }

            val itemsTail = addMatch?.groupValues?.get(2)?.trim().orEmpty()
            if (itemsTail.isNotEmpty()) {
                val hasCountOrColon = (addMatch?.value?.contains(":") == true) ||
                    Regex("\\b(two|three|four|five|\\d+)\\s+(ideas?|actions?|to[-\\s]?dos?|tasks?)", RegexOption.IGNORE_CASE).containsMatchIn(text)

                val splitItems = if (hasCountOrColon) {
                    itemsTail
                        .split(Regex("\\s*(?:,|;|\\band\\b|&)\\s*", RegexOption.IGNORE_CASE))
                        .map { it.trim().trimEnd('.') }
                        .filter { it.isNotEmpty() }
                } else {
                    listOf(itemsTail.trimEnd('.'))
                }

                if (splitItems.isNotEmpty()) {
                    val matchedFolder = matchedProj?.let { proj ->
                        taxonomy.folders.firstOrNull {
                            it.projectId == proj.id && FolderKind.fromString(it.kind) == folderKind
                        }
                    }
                    return splitItems.map { itemText ->
                        val parsedDate = NaturalDateParser.parse(itemText, now, defaultReminderHour, weekEndDay)
                        val title = itemText.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                        val finalBucket = if (parsedDate.bucket == DateBucket.NONE && folderKind == FolderKind.LATER && laterDefaultBucket != DateBucket.NONE) {
                            laterDefaultBucket
                        } else parsedDate.bucket
                        val finalDue = if (finalBucket != parsedDate.bucket) {
                            DateHorizonResolver.resolveDueAtMillis(finalBucket, null, now, defaultReminderHour, weekEndDay)
                        } else parsedDate.dueAtMillis

                        ParsedDraftItem(
                            title = title,
                            body = title,
                            transcript = itemText,
                            departmentId = matchedDept?.id,
                            projectId = matchedProj?.id,
                            folderId = matchedFolder?.id,
                            preferredFolderKind = folderKind,
                            suggestedDepartmentName = if (matchedDept == null) deptTitle else null,
                            suggestedProjectName = if (matchedProj == null) projTitle else null,
                            dateBucket = finalBucket,
                            dueAtMillis = finalDue,
                            confidence = 0.94f,
                            classifierTier = ClassifierTier.LOCAL,
                            reason = "Organized into ${matchedDept?.name ?: deptTitle ?: "Dept"} › ${matchedProj?.name ?: projTitle} › ${folderKind.displayName}"
                        )
                    }
                }
            }
        }

        return listOf(classify(rawInput, taxonomy, now, defaultReminderHour, weekEndDay, laterDefaultBucket))
    }

    private fun String.toTitleCase(): String =
        split(" ").filter { it.isNotBlank() }.joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { it.titlecase() }
        }

    fun classify(
        rawInput: String,
        taxonomy: TaxonomySnapshot,
        now: LocalDateTime = LocalDateTime.now(),
        defaultReminderHour: Int = 9,
        weekEndDay: WeekEndDay = WeekEndDay.SUNDAY,
        laterDefaultBucket: DateBucket = DateBucket.NONE
    ): ParsedDraftItem {
        val text = rawInput.trim()
        if (text.isEmpty()) {
            return ParsedDraftItem(title = "", body = "", confidence = 0f, reason = "Empty input")
        }

        val lower = text.lowercase()
        val tokens = tokenize(lower)
        val tokenSet = tokens.toSet()

        // 1. Parse date / horizon
        val parsedDate = NaturalDateParser.parse(text, now, defaultReminderHour, weekEndDay)

        // 2. Determine folder kind (Ideas / Actions / To-Dos / Later)
        val (detectedKind, kindScore, kindReason) = detectFolderKind(lower, tokenSet)

        // 3. Score Departments
        val deptScores = taxonomy.departments.associateWith { dept ->
            scoreEntity(
                entityId = dept.id,
                entityName = dept.name,
                keywordsCsv = dept.keywordsCsv,
                lowerText = lower,
                tokenSet = tokenSet,
                feedbackType = "DEPT",
                taxonomy = taxonomy,
                explicitCueRegex = Regex("\\b(?:in|for|under)\\s+(?:the\\s+)?${Regex.escape(dept.name.lowercase())}(?:\\s+department)?\\b")
            )
        }

        // 4. Score Projects (plus small boost from parent department score)
        val projectScores = taxonomy.projects.filter { !it.archived }.associateWith { project ->
            val selfScore = scoreEntity(
                entityId = project.id,
                entityName = project.name,
                keywordsCsv = project.keywordsCsv,
                lowerText = lower,
                tokenSet = tokenSet,
                feedbackType = "PROJECT",
                taxonomy = taxonomy,
                explicitCueRegex = Regex("\\b(?:in|for|under|project)\\s+(?:the\\s+)?${Regex.escape(project.name.lowercase())}(?:\\s+project)?\\b")
            )
            val parentDept = taxonomy.departments.firstOrNull { it.id == project.departmentId }
            val parentScore = parentDept?.let { deptScores[it] ?: 0f } ?: 0f
            selfScore + (parentScore * 0.35f)
        }

        val bestProjectEntry = projectScores.entries.maxByOrNull { it.value }
        val bestDeptEntry = deptScores.entries.maxByOrNull { it.value }

        val chosenProject: ProjectEntity?
        val chosenDept: DepartmentEntity?
        var locationConfidence: Float

        if (bestProjectEntry != null && bestProjectEntry.value >= 1.2f) {
            chosenProject = bestProjectEntry.key
            chosenDept = taxonomy.departments.firstOrNull { it.id == chosenProject.departmentId }
            locationConfidence = (bestProjectEntry.value / 5.0f).coerceIn(0.35f, 0.96f)
        } else if (bestDeptEntry != null && bestDeptEntry.value >= 1.2f) {
            chosenDept = bestDeptEntry.key
            // Pick first active project under this department if there is only one or best scored
            val deptProjects = taxonomy.projects.filter { it.departmentId == chosenDept.id && !it.archived }
            chosenProject = deptProjects.maxByOrNull { projectScores[it] ?: 0f }
            locationConfidence = (bestDeptEntry.value / 5.5f).coerceIn(0.30f, 0.78f)
        } else {
            chosenDept = null
            chosenProject = null
            locationConfidence = 0.22f
        }

        // 5. Pick Folder inside the chosen Project (check custom folder match first, else FolderKind)
        val projectFolders = chosenProject?.let { proj ->
            taxonomy.folders.filter { it.projectId == proj.id }
        }.orEmpty()

        val chosenFolder: FolderEntity? = pickBestFolder(
            lowerText = lower,
            tokenSet = tokenSet,
            projectFolders = projectFolders,
            detectedKind = detectedKind,
            taxonomy = taxonomy
        )

        val resolvedKind = chosenFolder?.let { FolderKind.fromString(it.kind) } ?: detectedKind

        // 6. Apply optional default bucket for "Later" when no date spoken
        val finalBucket: DateBucket
        val finalDueMillis: Long?
        if (parsedDate.bucket == DateBucket.NONE && resolvedKind == FolderKind.LATER && laterDefaultBucket != DateBucket.NONE) {
            finalBucket = laterDefaultBucket
            finalDueMillis = DateHorizonResolver.resolveDueAtMillis(
                bucket = laterDefaultBucket,
                exactDateTime = null,
                now = now,
                defaultReminderHour = defaultReminderHour,
                weekEndDay = weekEndDay
            )
        } else {
            finalBucket = parsedDate.bucket
            finalDueMillis = parsedDate.dueAtMillis
        }

        // 7. Build top 3 suggestions for Inbox / quick reassignment
        val suggestions = buildSuggestions(taxonomy, projectScores, resolvedKind)

        // 8. Combined confidence score
        val folderBoost = if (kindScore >= 1.5f) 0.14f else if (kindScore >= 0.8f) 0.06f else 0f
        val finalConfidence = if (chosenDept != null && chosenProject != null) {
            (locationConfidence + folderBoost).coerceIn(0f, 0.98f)
        } else {
            (0.25f + folderBoost).coerceIn(0f, 0.55f)
        }

        val reasonParts = buildList {
            if (chosenDept != null) add("Dept: ${chosenDept.name}")
            if (chosenProject != null) add("Project: ${chosenProject.name}")
            add("Folder: ${chosenFolder?.name ?: resolvedKind.displayName} ($kindReason)")
            if (parsedDate.matchedPhrase != null) add("Date: \"${parsedDate.matchedPhrase}\"")
        }

        return ParsedDraftItem(
            title = buildTitle(text),
            body = text,
            departmentId = chosenDept?.id,
            projectId = chosenProject?.id,
            folderId = chosenFolder?.id,
            preferredFolderKind = resolvedKind,
            dateBucket = finalBucket,
            dueAtMillis = finalDueMillis,
            confidence = finalConfidence,
            classifierTier = ClassifierTier.LOCAL,
            reason = reasonParts.joinToString(" · "),
            suggestions = suggestions
        )
    }

    private fun detectFolderKind(lower: String, tokenSet: Set<String>): Triple<FolderKind, Float, String> {
        // Explicit phrase matching first
        val checks = listOf(
            Triple(FolderKind.TODOS, listOf("to-do", "to do", "todo", "task", "remind me to", "i need to", "have to", "must "), "task intent"),
            Triple(FolderKind.ACTIONS, listOf("action item", "action:", "next action", "follow up", "reach out", "call ", "email ", "message ", "schedule ", "meet ", "ping ", "send "), "action verb"),
            Triple(FolderKind.LATER, listOf("for later", "save for later", "later", "someday", "park this", "backlog", "maybe ", "eventually", "long term", "thought:", "just a thought", "random thought", "after next quarter"), "later/thought cue"),
            Triple(FolderKind.IDEAS, listOf("new idea", "idea:", "idea for", "i have an idea", "brainstorm", "what if", "concept", "feature idea", "proposal", "pitch"), "idea cue")
        )

        var bestKind = FolderKind.IDEAS
        var bestScore = 0.0f
        var bestReason = "default"

        for ((kind, phrases, reason) in checks) {
            var score = 0f
            for (phrase in phrases) {
                if (lower.contains(phrase)) {
                    score += if (phrase.trim().contains(" ")) 2.2f else 1.6f
                }
            }
            // Extra keyword token overlap
            for (kw in kind.defaultKeywords.split(",")) {
                val trimmed = kw.trim()
                if (trimmed.isNotEmpty() && !trimmed.contains(" ") && trimmed in tokenSet) {
                    score += 0.9f
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestKind = kind
                bestReason = reason
            }
        }

        // Gentle tie-breaker: "buy/pay/book/order/fix/submit" leans To-Dos
        if (bestScore == 0f) {
            val todoVerbs = setOf("buy", "pay", "book", "order", "renew", "fix", "submit", "clean", "prepare", "check", "update", "finish", "complete")
            if (tokenSet.any { it in todoVerbs }) {
                return Triple(FolderKind.TODOS, 1.3f, "task verb")
            }
        }

        return Triple(bestKind, bestScore, bestReason)
    }

    private fun scoreEntity(
        entityId: String,
        entityName: String,
        keywordsCsv: String,
        lowerText: String,
        tokenSet: Set<String>,
        feedbackType: String,
        taxonomy: TaxonomySnapshot,
        explicitCueRegex: Regex
    ): Float {
        var score = 0f
        val nameLower = entityName.trim().lowercase()

        if (explicitCueRegex.containsMatchIn(lowerText)) {
            score += 4.5f
        } else if (nameLower.length >= 3 && Regex("\\b${Regex.escape(nameLower)}\\b").containsMatchIn(lowerText)) {
            score += 3.0f
        } else {
            // Partial word match for multi-word names (e.g., "Growth & Marketing" -> "marketing")
            for (part in tokenize(nameLower)) {
                if (part.length >= 3 && part in tokenSet) {
                    score += 1.6f
                }
            }
        }

        val keywords = keywordsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        for (kw in keywords) {
            if (kw.contains(" ")) {
                if (lowerText.contains(kw)) score += 1.8f
            } else if (kw in tokenSet) {
                score += 1.4f
            }
        }

        // Learned feedback boost from past manual moves/confirmations
        val feedback = taxonomy.feedbackTerms.filter {
            it.targetType == feedbackType && it.targetId == entityId && it.token in tokenSet
        }
        for (term in feedback) {
            score += (0.7f * term.weight).coerceAtMost(3.0f)
        }

        return score
    }

    private fun pickBestFolder(
        lowerText: String,
        tokenSet: Set<String>,
        projectFolders: List<FolderEntity>,
        detectedKind: FolderKind,
        taxonomy: TaxonomySnapshot
    ): FolderEntity? {
        if (projectFolders.isEmpty()) return null

        // Check if user explicitly matched a CUSTOM folder by name/keywords
        val customScores = projectFolders
            .filter { FolderKind.fromString(it.kind) == FolderKind.CUSTOM }
            .associateWith { folder ->
                scoreEntity(
                    entityId = folder.id,
                    entityName = folder.name,
                    keywordsCsv = folder.keywordsCsv,
                    lowerText = lowerText,
                    tokenSet = tokenSet,
                    feedbackType = "FOLDER",
                    taxonomy = taxonomy,
                    explicitCueRegex = Regex("\\b${Regex.escape(folder.name.lowercase())}\\s+folder\\b")
                )
            }
        val bestCustom = customScores.entries.maxByOrNull { it.value }
        if (bestCustom != null && bestCustom.value >= 2.2f) {
            return bestCustom.key
        }

        return projectFolders.firstOrNull { FolderKind.fromString(it.kind) == detectedKind }
            ?: projectFolders.firstOrNull { it.name.equals(detectedKind.displayName, ignoreCase = true) }
            ?: projectFolders.firstOrNull()
    }

    private fun buildSuggestions(
        taxonomy: TaxonomySnapshot,
        projectScores: Map<ProjectEntity, Float>,
        kind: FolderKind
    ): List<SuggestedDestination> {
        val ranked = projectScores.entries.sortedByDescending { it.value }.take(3)
        return ranked.mapNotNull { (project, score) ->
            val dept = taxonomy.departments.firstOrNull { it.id == project.departmentId } ?: return@mapNotNull null
            val folder = taxonomy.folders.firstOrNull {
                it.projectId == project.id && FolderKind.fromString(it.kind) == kind
            } ?: taxonomy.folders.firstOrNull { it.projectId == project.id }
            SuggestedDestination(
                departmentId = dept.id,
                projectId = project.id,
                folderId = folder?.id,
                label = "${dept.name} › ${project.name} › ${folder?.name ?: kind.displayName}",
                score = (score / 5.0f).coerceIn(0.1f, 0.99f)
            )
        }
    }

    private fun buildTitle(raw: String): String {
        val cleaned = raw
            .replace(Regex("^(?:hey\\s+|okay\\s+)?(?:new\\s+idea|idea|action\\s+item|action|to-?do|task|thought|note|remind\\s+me\\s+to)[:\\-,\\s]+", RegexOption.IGNORE_CASE), "")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        val base = cleaned.ifBlank { raw }
        return if (base.length <= 68) base else base.take(65).substringBeforeLast(" ", base.take(65)) + "…"
    }

    private fun tokenize(text: String): List<String> =
        text.replace(Regex("[^a-z0-9\\s-]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim('-') }
            .filter { it.isNotEmpty() }
}
