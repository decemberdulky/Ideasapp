package com.ideasapp.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DepartmentDao {
    @Query("SELECT * FROM departments ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<DepartmentEntity>>

    @Query("SELECT * FROM departments ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<DepartmentEntity>

    @Query("SELECT * FROM departments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DepartmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(department: DepartmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(departments: List<DepartmentEntity>)

    @Update
    suspend fun update(department: DepartmentEntity)

    @Delete
    suspend fun delete(department: DepartmentEntity)

    @Query("DELETE FROM departments")
    suspend fun clearAll()
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY archived ASC, name ASC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE departmentId = :departmentId ORDER BY archived ASC, name ASC")
    fun observeByDepartment(departmentId: String): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY archived ASC, name ASC")
    suspend fun getAll(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(projects: List<ProjectEntity>)

    @Update
    suspend fun update(project: ProjectEntity)

    @Delete
    suspend fun delete(project: ProjectEntity)

    @Query("DELETE FROM projects")
    suspend fun clearAll()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE projectId = :projectId ORDER BY sortOrder ASC, name ASC")
    fun observeByProject(projectId: String): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE projectId = :projectId ORDER BY sortOrder ASC, name ASC")
    suspend fun getByProject(projectId: String): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(folders: List<FolderEntity>)

    @Update
    suspend fun update(folder: FolderEntity)

    @Delete
    suspend fun delete(folder: FolderEntity)

    @Query("DELETE FROM folders")
    suspend fun clearAll()
}

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE needsReview = 1 AND status = 'OPEN' ORDER BY createdAt DESC")
    fun observeInbox(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries ORDER BY createdAt DESC")
    suspend fun getAll(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EntryEntity?

    @Query("SELECT * FROM entries WHERE status = 'OPEN' AND reminderEnabled = 1 AND dueAtMillis IS NOT NULL")
    suspend fun getEntriesWithActiveReminders(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE status = 'OPEN' AND dueAtMillis IS NOT NULL")
    suspend fun getOpenEntriesWithDueDate(): List<EntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: EntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<EntryEntity>)

    @Update
    suspend fun update(entry: EntryEntity)

    @Query("UPDATE entries SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE entries SET dueAtMillis = :dueAtMillis, dateBucket = :bucket, reminderEnabled = :reminderEnabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateDueDate(
        id: String,
        dueAtMillis: Long?,
        bucket: String,
        reminderEnabled: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM entries")
    suspend fun clearAll()
}

@Dao
interface FeedbackTermDao {
    @Query("SELECT * FROM feedback_terms")
    suspend fun getAll(): List<FeedbackTermEntity>

    @Query("SELECT * FROM feedback_terms WHERE token = :token AND targetType = :targetType AND targetId = :targetId LIMIT 1")
    suspend fun find(token: String, targetType: String, targetId: String): FeedbackTermEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(term: FeedbackTermEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(terms: List<FeedbackTermEntity>)

    @Query("DELETE FROM feedback_terms")
    suspend fun clearAll()
}

@Dao
interface ProjectMemoryDao {
    @Query("SELECT * FROM project_memory ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectMemoryEntity>>

    @Query("SELECT * FROM project_memory ORDER BY updatedAt DESC")
    suspend fun getAll(): List<ProjectMemoryEntity>

    @Query("SELECT * FROM project_memory WHERE scopeType = :scopeType AND scopeId = :scopeId LIMIT 1")
    suspend fun find(scopeType: String, scopeId: String): ProjectMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(memory: ProjectMemoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(memories: List<ProjectMemoryEntity>)

    @Query("DELETE FROM project_memory")
    suspend fun clearAll()
}

@Dao
interface MemoryFactDao {
    @Query("SELECT * FROM memory_facts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MemoryFactEntity>>

    @Query("SELECT * FROM memory_facts ORDER BY createdAt DESC")
    suspend fun getAll(): List<MemoryFactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(fact: MemoryFactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(facts: List<MemoryFactEntity>)

    @Query("DELETE FROM memory_facts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM memory_facts")
    suspend fun clearAll()
}

@Dao
interface InsightReportDao {
    @Query("SELECT * FROM insight_reports ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<InsightReportEntity>>

    @Query("SELECT * FROM insight_reports ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatest(): InsightReportEntity?

    @Query("SELECT * FROM insight_reports ORDER BY createdAt DESC")
    suspend fun getAll(): List<InsightReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(report: InsightReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reports: List<InsightReportEntity>)

    @Query("DELETE FROM insight_reports")
    suspend fun clearAll()
}
