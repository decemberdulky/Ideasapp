package com.ideasapp

import com.ideasapp.domain.brain.BrainLevelInfo
import com.ideasapp.domain.brain.BrainResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrainResponseParserTest {

    @Test
    fun parsesFencedStudyJsonWithMemoryQuestionsAndSuggestions() {
        val raw = """
            ```json
            {
              "globalSummary": "Focused on exam content production and Android app launch.",
              "globalTone": "Direct, fast-paced voice notes with concrete deliverables.",
              "globalFocus": "Production & App",
              "headline": "Strong momentum on Production tasks",
              "progressSummary": "3 of 5 Production tasks done; Marketing needs attention.",
              "patternsDetected": "Often says 'exam PDF' when referring to Product Update.",
              "projectUpdates": [
                {
                  "scopeType": "PROJECT",
                  "scopeId": "proj-product-update",
                  "summary": "Handles PDF reviews and 100-question exam updates.",
                  "vocabulary": "pdf,exam,questions,syllabus",
                  "toneNotes": "Urgent and action-oriented",
                  "progressNotes": "60% done"
                }
              ],
              "newFacts": [
                "References to 'exam PDF' map to Production > Product Update"
              ],
              "questions": [
                {
                  "id": "",
                  "question": "Should all PDF reviews go under Product Update?",
                  "context": "Helps auto-route short notes"
                }
              ],
              "suggestions": [
                {
                  "title": "Create QA Review project",
                  "description": "Separate final exam proofreading tasks",
                  "actionType": "CREATE_PROJECT",
                  "departmentName": "Production",
                  "projectName": "QA Review"
                }
              ]
            }
            ```
        """.trimIndent()

        val parsed = BrainResponseParser.parseStudyJson(raw)
        assertEquals("Strong momentum on Production tasks", parsed.headline)
        assertEquals(1, parsed.projectUpdates.size)
        assertEquals("proj-product-update", parsed.projectUpdates[0].scopeId)
        assertEquals(1, parsed.newFacts.size)
        assertEquals(1, parsed.questions.size)
        assertTrue(parsed.questions[0].id.isNotBlank())
        assertEquals("CREATE_PROJECT", parsed.suggestions[0].actionType)

        val encodedQ = BrainResponseParser.encodeQuestions(parsed.questions)
        assertEquals(1, BrainResponseParser.decodeQuestions(encodedQ).size)
    }

    @Test
    fun brainLevelGrowsWithEntriesFactsAndReports() {
        val lvl1 = BrainLevelInfo.compute(totalEntries = 2, totalFacts = 0, totalReports = 0)
        val lvl3 = BrainLevelInfo.compute(totalEntries = 15, totalFacts = 5, totalReports = 1)
        val lvl5 = BrainLevelInfo.compute(totalEntries = 100, totalFacts = 25, totalReports = 10)
        assertEquals(1, lvl1.level)
        assertEquals(3, lvl3.level)
        assertEquals(5, lvl5.level)
    }
}
