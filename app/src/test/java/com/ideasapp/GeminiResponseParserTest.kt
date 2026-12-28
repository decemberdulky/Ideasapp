package com.ideasapp

import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.domain.classifier.GeminiResponseParser
import com.ideasapp.domain.model.ClassifierTier
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.domain.model.TaxonomySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class GeminiResponseParserTest {

    private val now = LocalDateTime.of(2026, 12, 28, 9, 0)
    private val taxonomy = TaxonomySnapshot(
        departments = listOf(DepartmentEntity("d-biz", "Business")),
        projects = listOf(ProjectEntity("p-app", "d-biz", "App & Product")),
        folders = listOf(
            FolderEntity("f-ideas", "p-app", "Ideas", "IDEAS"),
            FolderEntity("f-actions", "p-app", "Actions", "ACTIONS"),
            FolderEntity("f-todos", "p-app", "To-Dos", "TODOS"),
            FolderEntity("f-later", "p-app", "Later", "LATER")
        )
    )

    @Test
    fun parsesFencedMultiItemJsonAndResolvesHorizons() {
        val modelOutput = """
            ```json
            {
              "items": [
                {
                  "title": "Add quick widget",
                  "cleanedText": "Build a home screen voice widget for Android.",
                  "folderKind": "IDEAS",
                  "departmentId": "d-biz",
                  "projectId": "p-app",
                  "folderId": "f-ideas",
                  "dateBucket": "NEXT_QUARTER",
                  "dueDateIso": null,
                  "confidence": 0.94,
                  "reason": "Product feature idea"
                },
                {
                  "title": "Call QA tester",
                  "cleanedText": "Call the QA tester tomorrow morning.",
                  "folderKind": "ACTIONS",
                  "departmentId": "nonexistent-id",
                  "suggestedDepartment": "External QA",
                  "projectId": "p-app",
                  "folderId": null,
                  "dateBucket": "TOMORROW",
                  "dueDateIso": "2026-12-29T10:30",
                  "confidence": 0.88,
                  "reason": "Phone call action"
                }
              ]
            }
            ```
        """.trimIndent()

        val items = GeminiResponseParser.parseItemsJson(modelOutput, "raw text", taxonomy, now)
        assertEquals(2, items.size)

        val first = items[0]
        assertEquals("d-biz", first.departmentId)
        assertEquals("p-app", first.projectId)
        assertEquals("f-ideas", first.folderId)
        assertEquals(DateBucket.NEXT_QUARTER, first.dateBucket)
        assertEquals(ClassifierTier.GEMINI, first.classifierTier)
        assertNotNull(first.dueAtMillis)

        // Second item had invalid deptId but valid projectId -> recovers parent dept & matching ACTIONS folder
        val second = items[1]
        assertEquals("d-biz", second.departmentId)
        assertEquals("f-actions", second.folderId)
        assertEquals(FolderKind.ACTIONS, second.preferredFolderKind)
        assertEquals(DateBucket.TOMORROW, second.dateBucket)
        assertNull(second.suggestedDepartmentName)
    }

    @Test
    fun extractModelTextSkipsThoughtPartAndPreservesFinalJson() {
        val responseBody = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "thought": true, "text": "Let me analyze the spoken commands..." },
                      { "text": "{\"fullTranscript\":\"Create production department\",\"items\":[{\"title\":\"Open PDF\",\"folderKind\":\"ACTIONS\",\"suggestedDepartment\":\"Production\",\"suggestedProject\":\"Product Update\"}]}" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val extracted = GeminiResponseParser.extractModelText(responseBody)
        assertNotNull(extracted)
        val parsed = GeminiResponseParser.parseItemsJson(extracted!!, "fallback", taxonomy, now)
        assertEquals(1, parsed.size)
        assertEquals("Open PDF", parsed[0].title)
        assertEquals("Production", parsed[0].suggestedDepartmentName)
        assertEquals("Product Update", parsed[0].suggestedProjectName)
        assertEquals(FolderKind.ACTIONS, parsed[0].preferredFolderKind)
        assertEquals("Create production department", parsed[0].transcript)
    }
}
