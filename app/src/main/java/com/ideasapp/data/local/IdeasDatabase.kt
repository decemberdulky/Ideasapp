package com.ideasapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ideasapp.domain.model.FolderKind
import java.util.UUID

@Database(
    entities = [
        DepartmentEntity::class,
        ProjectEntity::class,
        FolderEntity::class,
        EntryEntity::class,
        FeedbackTermEntity::class,
        ProjectMemoryEntity::class,
        MemoryFactEntity::class,
        InsightReportEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class IdeasDatabase : RoomDatabase() {
    abstract fun departmentDao(): DepartmentDao
    abstract fun projectDao(): ProjectDao
    abstract fun folderDao(): FolderDao
    abstract fun entryDao(): EntryDao
    abstract fun feedbackTermDao(): FeedbackTermDao
    abstract fun projectMemoryDao(): ProjectMemoryDao
    abstract fun memoryFactDao(): MemoryFactDao
    abstract fun insightReportDao(): InsightReportDao

    companion object {
        private const val DB_NAME = "ideasapp.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_memory` (
                        `id` TEXT NOT NULL,
                        `scopeType` TEXT NOT NULL,
                        `scopeId` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `vocabularyCsv` TEXT NOT NULL,
                        `toneNotes` TEXT NOT NULL,
                        `progressNotes` TEXT NOT NULL,
                        `entryCountAtUpdate` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_project_memory_scopeType_scopeId` ON `project_memory` (`scopeType`, `scopeId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `memory_facts` (
                        `id` TEXT NOT NULL,
                        `factText` TEXT NOT NULL,
                        `linkedDepartmentId` TEXT,
                        `linkedProjectId` TEXT,
                        `linkedFolderId` TEXT,
                        `source` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_memory_facts_createdAt` ON `memory_facts` (`createdAt`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `insight_reports` (
                        `id` TEXT NOT NULL,
                        `periodLabel` TEXT NOT NULL,
                        `headline` TEXT NOT NULL,
                        `progressSummary` TEXT NOT NULL,
                        `patternsDetected` TEXT NOT NULL,
                        `suggestionsJson` TEXT NOT NULL,
                        `questionsJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_insight_reports_createdAt` ON `insight_reports` (`createdAt`)"
                )
            }
        }

        fun create(context: Context): IdeasDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                IdeasDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }

        fun defaultFoldersForProject(projectId: String): List<FolderEntity> {
            return FolderKind.defaultFolders.map { kind ->
                FolderEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    name = kind.displayName,
                    kind = kind.name,
                    keywordsCsv = kind.defaultKeywords,
                    sortOrder = kind.defaultSortOrder
                )
            }
        }

        suspend fun seedIfEmpty(db: IdeasDatabase) {
            if (db.departmentDao().getAll().isNotEmpty()) return

            val personalDept = DepartmentEntity(
                id = "dept-personal",
                name = "Personal",
                keywordsCsv = "personal,home,family,life,health,gym,doctor,grocery,travel,trip,shopping,hobby",
                colorHex = "#10B981",
                sortOrder = 0
            )
            val workDept = DepartmentEntity(
                id = "dept-work",
                name = "Work",
                keywordsCsv = "work,office,job,team,manager,client,meeting,presentation,report,deadline,sprint,release",
                colorHex = "#4F46E5",
                sortOrder = 1
            )
            val businessDept = DepartmentEntity(
                id = "dept-business",
                name = "Business",
                keywordsCsv = "business,startup,product,app,marketing,sales,revenue,customer,website,launch,growth,finance,budget,invoice",
                colorHex = "#F59E0B",
                sortOrder = 2
            )

            db.departmentDao().upsertAll(listOf(personalDept, workDept, businessDept))

            val seedProjects = listOf(
                ProjectEntity(
                    id = "proj-general-personal",
                    departmentId = personalDept.id,
                    name = "General Life",
                    keywordsCsv = "home,family,errands,personal,health,buy,bill,shopping"
                ),
                ProjectEntity(
                    id = "proj-trips",
                    departmentId = personalDept.id,
                    name = "Trips & Plans",
                    keywordsCsv = "trip,travel,vacation,flight,hotel,holiday,weekend"
                ),
                ProjectEntity(
                    id = "proj-daily-work",
                    departmentId = workDept.id,
                    name = "Core Work",
                    keywordsCsv = "office,team,meeting,manager,email,report,task"
                ),
                ProjectEntity(
                    id = "proj-ideasapp",
                    departmentId = businessDept.id,
                    name = "App & Product",
                    keywordsCsv = "app,android,product,feature,design,ui,build,code,launch"
                ),
                ProjectEntity(
                    id = "proj-marketing",
                    departmentId = businessDept.id,
                    name = "Growth & Marketing",
                    keywordsCsv = "marketing,social,instagram,linkedin,youtube,ads,campaign,content,blog"
                )
            )

            db.projectDao().upsertAll(seedProjects)

            val folders = seedProjects.flatMap { defaultFoldersForProject(it.id) }
            db.folderDao().upsertAll(folders)
        }
    }
}
