package com.ideasapp

import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.FeedbackTermEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.domain.classifier.LocalRuleClassifier
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.domain.model.TaxonomySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class LocalRuleClassifierTest {

    private val classifier = LocalRuleClassifier()
    private val now = LocalDateTime.of(2026, 12, 28, 10, 0)

    private fun sampleTaxonomy(feedback: List<FeedbackTermEntity> = emptyList()): TaxonomySnapshot {
        val personal = DepartmentEntity("d-personal", "Personal", "home,family,health,trip,grocery,personal")
        val work = DepartmentEntity("d-work", "Work", "office,manager,client,sprint,meeting,work")
        val business = DepartmentEntity("d-biz", "Business", "startup,app,marketing,sales,business,launch")

        val pLife = ProjectEntity("p-life", personal.id, "General Life", "home,grocery,errands,insurance")
        val pOffice = ProjectEntity("p-office", work.id, "Core Work", "office,manager,report,sprint")
        val pApp = ProjectEntity("p-app", business.id, "App & Product", "app,android,widget,feature,ui")
        val pMkt = ProjectEntity("p-mkt", business.id, "Growth & Marketing", "marketing,linkedin,ads,campaign,content")

        val allProjects = listOf(pLife, pOffice, pApp, pMkt)
        val folders = allProjects.flatMap { proj ->
            listOf(
                FolderEntity("${proj.id}-ideas", proj.id, "Ideas", "IDEAS", FolderKind.IDEAS.defaultKeywords, 0),
                FolderEntity("${proj.id}-actions", proj.id, "Actions", "ACTIONS", FolderKind.ACTIONS.defaultKeywords, 1),
                FolderEntity("${proj.id}-todos", proj.id, "To-Dos", "TODOS", FolderKind.TODOS.defaultKeywords, 2),
                FolderEntity("${proj.id}-later", proj.id, "Later", "LATER", FolderKind.LATER.defaultKeywords, 3)
            )
        } + FolderEntity("p-app-custom", pApp.id, "Architecture", "CUSTOM", "architecture,database,schema", 4)

        return TaxonomySnapshot(
            departments = listOf(personal, work, business),
            projects = allProjects,
            folders = folders,
            feedbackTerms = feedback
        )
    }

    @Test
    fun routesIdeaWithHorizonToBusinessAppIdeas() {
        val result = classifier.classify(
            "New idea for App & Product: add a voice widget this week",
            sampleTaxonomy(),
            now
        )
        assertEquals("d-biz", result.departmentId)
        assertEquals("p-app", result.projectId)
        assertEquals(FolderKind.IDEAS, result.preferredFolderKind)
        assertEquals(DateBucket.THIS_WEEK, result.dateBucket)
        assertTrue(result.confidence >= 0.7f)
    }

    @Test
    fun routesActionCallToMarketingActionsWithTomorrowDate() {
        val result = classifier.classify(
            "Action item: call designer about the marketing campaign tomorrow at 5 pm",
            sampleTaxonomy(),
            now
        )
        assertEquals("d-biz", result.departmentId)
        assertEquals("p-mkt", result.projectId)
        assertEquals(FolderKind.ACTIONS, result.preferredFolderKind)
        assertEquals(DateBucket.TOMORROW, result.dateBucket)
        assertNotNull(result.dueAtMillis)
    }

    @Test
    fun routesPersonalTodoWithNextMonthDate() {
        val result = classifier.classify(
            "To-do for Personal: renew car insurance next month",
            sampleTaxonomy(),
            now
        )
        assertEquals("d-personal", result.departmentId)
        assertEquals("p-life", result.projectId)
        assertEquals(FolderKind.TODOS, result.preferredFolderKind)
        assertEquals(DateBucket.NEXT_MONTH, result.dateBucket)
    }

    @Test
    fun routesLaterThoughtWithAfterNextQuarter() {
        val result = classifier.classify(
            "Save for later: revamp office sprint report process after next quarter",
            sampleTaxonomy(),
            now
        )
        assertEquals("d-work", result.departmentId)
        assertEquals("p-office", result.projectId)
        assertEquals(FolderKind.LATER, result.preferredFolderKind)
        assertEquals(DateBucket.AFTER_NEXT_QUARTER, result.dateBucket)
    }

    @Test
    fun usesLearnedFeedbackTermBoost() {
        val feedback = listOf(
            FeedbackTermEntity("f1", "dentist", "DEPT", "d-personal", weight = 5),
            FeedbackTermEntity("f2", "dentist", "PROJECT", "p-life", weight = 5)
        )
        val result = classifier.classify(
            "Book dentist appointment this week",
            sampleTaxonomy(feedback),
            now
        )
        assertEquals("d-personal", result.departmentId)
        assertEquals("p-life", result.projectId)
        assertEquals(FolderKind.TODOS, result.preferredFolderKind)
    }

    @Test
    fun matchesCustomFolderWhenMentionedExplicitly() {
        val result = classifier.classify(
            "App & Product note in architecture folder about database schema",
            sampleTaxonomy(),
            now
        )
        assertEquals("p-app-custom", result.folderId)
    }

    @Test
    fun appliesLaterDefaultBucketWhenNoDateSpoken() {
        val result = classifier.classify(
            "Save for later: explore podcast idea",
            sampleTaxonomy(),
            now,
            laterDefaultBucket = DateBucket.AFTER_NEXT_QUARTER
        )
        assertEquals(FolderKind.LATER, result.preferredFolderKind)
        assertEquals(DateBucket.AFTER_NEXT_QUARTER, result.dateBucket)
        assertNotNull(result.dueAtMillis)
    }

    @Test
    fun parsesCreateDepartmentProjectAndTwoActionsCommand() {
        val items = classifier.classifyCommand(
            "Create a new department production, project product update, and add two actions: open PDF and read PDF",
            sampleTaxonomy(),
            now
        )
        assertEquals(2, items.size)
        assertEquals("Production", items[0].suggestedDepartmentName)
        assertEquals("Product Update", items[0].suggestedProjectName)
        assertEquals(FolderKind.ACTIONS, items[0].preferredFolderKind)
        assertEquals("Open PDF", items[0].title)
        assertEquals("Read PDF", items[1].title)
    }

    @Test
    fun parsesCreateDepartmentAndAddToTasksCommand() {
        val items = classifier.classifyCommand(
            "create a department called production and add to tasks update the new exam 100 questions",
            sampleTaxonomy(),
            now
        )
        assertEquals(1, items.size)
        assertEquals("Production", items[0].suggestedDepartmentName)
        assertEquals("General", items[0].suggestedProjectName)
        assertEquals(FolderKind.TODOS, items[0].preferredFolderKind)
        assertEquals("Update the new exam 100 questions", items[0].title)
    }
}
