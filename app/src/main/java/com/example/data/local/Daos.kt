package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM php_projects ORDER BY lastRunAt DESC, createdAt DESC")
    fun observeAllProjects(): Flow<List<PhpProjectEntity>>

    @Query("SELECT * FROM php_projects WHERE id = :id")
    fun observeProject(id: String): Flow<PhpProjectEntity?>

    @Query("SELECT * FROM php_projects WHERE id = :id")
    suspend fun getProjectById(id: String): PhpProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: PhpProjectEntity)

    @Update
    suspend fun updateProject(project: PhpProjectEntity)

    @Query("DELETE FROM php_projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Dao
interface RemoteServerDao {
    @Query("SELECT * FROM remote_server_profiles ORDER BY lastCheckedAt DESC, name ASC")
    fun observeAllProfiles(): Flow<List<RemoteServerProfileEntity>>

    @Query("SELECT * FROM remote_server_profiles WHERE id = :id")
    suspend fun getProfileById(id: String): RemoteServerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: RemoteServerProfileEntity)

    @Query("DELETE FROM remote_server_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: String)
}

@Dao
interface ExecutionLogDao {
    @Query("SELECT * FROM execution_logs WHERE projectId = :projectId ORDER BY timestamp DESC, id DESC LIMIT 250")
    fun observeLogsForProject(projectId: String): Flow<List<ExecutionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(entry: ExecutionLogEntity)

    @Query("DELETE FROM execution_logs WHERE projectId = :projectId")
    suspend fun clearLogsForProject(projectId: String)
}
