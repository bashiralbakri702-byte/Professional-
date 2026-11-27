package com.example.data.repository

import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.ExecutionLogEntity
import com.example.data.local.PhpProjectEntity
import com.example.data.local.ProjectFileNode
import com.example.data.local.ProjectStorageManager
import com.example.data.local.RemoteServerProfileEntity
import com.example.data.local.RemoteServerType
import com.example.data.local.StarterTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

data class RemoteProbeResult(
    val success: Boolean,
    val statusLine: String,
    val latencyMs: Long,
    val serverHeader: String?,
    val poweredBy: String?,
)

class PhpStudioRepository(
    private val db: AppDatabase,
    val storage: ProjectStorageManager,
) {
    private val projectDao = db.projectDao()
    private val remoteDao = db.remoteServerDao()
    private val logDao = db.executionLogDao()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val allProjects: Flow<List<PhpProjectEntity>> = projectDao.observeAllProjects()
    val allRemoteProfiles: Flow<List<RemoteServerProfileEntity>> = remoteDao.observeAllProfiles()

    fun observeProject(projectId: String): Flow<PhpProjectEntity?> = projectDao.observeProject(projectId)

    fun observeLogs(projectId: String): Flow<List<ExecutionLogEntity>> = logDao.observeLogsForProject(projectId)

    suspend fun getProject(projectId: String): PhpProjectEntity? = projectDao.getProjectById(projectId)

    suspend fun createBlankProject(
        name: String,
        starter: com.example.data.local.BlankProjectStarter,
        port: Int,
    ): PhpProjectEntity {
        val project = storage.createBlankProject(name, starter, port)
        projectDao.insertProject(project)
        return project
    }

    suspend fun createStarterProject(name: String, template: StarterTemplate, port: Int): PhpProjectEntity {
        val project = storage.createFromTemplate(name, template, port)
        projectDao.insertProject(project)
        return project
    }

    suspend fun importFolderProject(treeUri: Uri, port: Int): Result<PhpProjectEntity> {
        val res = storage.importFromFolderUri(treeUri, port)
        res.onSuccess { projectDao.insertProject(it) }
        return res
    }

    suspend fun importZipProject(zipUri: Uri, displayName: String?, port: Int): Result<PhpProjectEntity> {
        val res = storage.importFromZipUri(zipUri, displayName, port)
        res.onSuccess { projectDao.insertProject(it) }
        return res
    }

    suspend fun updateProject(project: PhpProjectEntity) {
        val refreshedCount = storage.countFiles(File(project.rootPath))
        projectDao.updateProject(project.copy(fileCount = refreshedCount))
    }

    suspend fun touchLastRun(project: PhpProjectEntity) {
        projectDao.updateProject(project.copy(lastRunAt = System.currentTimeMillis()))
    }

    suspend fun deleteProject(project: PhpProjectEntity) {
        storage.deleteProjectDirectory(project.rootPath)
        logDao.clearLogsForProject(project.id)
        projectDao.deleteProjectById(project.id)
    }

    suspend fun appendLog(entry: ExecutionLogEntity) {
        logDao.insertLog(entry)
    }

    suspend fun clearLogs(projectId: String) {
        logDao.clearLogsForProject(projectId)
    }

    suspend fun saveRemoteProfile(
        id: String? = null,
        name: String,
        baseUrl: String,
        serverType: RemoteServerType,
        authHeader: String = "",
    ): RemoteServerProfileEntity {
        val normalizedUrl = baseUrl.trim().let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "http://$it"
        }.trimEnd('/')
        val profile = RemoteServerProfileEntity(
            id = id ?: UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "خادم خارجي" },
            baseUrl = normalizedUrl,
            serverType = serverType.name,
            authHeader = authHeader.trim(),
        )
        remoteDao.insertProfile(profile)
        return profile
    }

    suspend fun deleteRemoteProfile(id: String) {
        remoteDao.deleteProfileById(id)
    }

    suspend fun getRemoteProfile(id: String): RemoteServerProfileEntity? = remoteDao.getProfileById(id)

    suspend fun testRemoteServer(profile: RemoteServerProfileEntity): RemoteProbeResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                val reqBuilder = Request.Builder().url(profile.baseUrl)
                if (profile.authHeader.isNotBlank()) {
                    reqBuilder.addHeader("Authorization", profile.authHeader)
                }
                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    val latency = System.currentTimeMillis() - start
                    val serverHdr = response.header("Server")
                    val poweredBy = response.header("X-Powered-By")
                    val statusText = "HTTP ${response.code} (${latency}ms)"
                    remoteDao.insertProfile(
                        profile.copy(
                            lastStatus = statusText,
                            lastLatencyMs = latency,
                            lastCheckedAt = System.currentTimeMillis(),
                        ),
                    )
                    RemoteProbeResult(
                        success = response.isSuccessful || response.code in 300..499,
                        statusLine = statusText,
                        latencyMs = latency,
                        serverHeader = serverHdr,
                        poweredBy = poweredBy,
                    )
                }
            } catch (e: Exception) {
                val latency = System.currentTimeMillis() - start
                val errStatus = "فشل الاتصال: ${e.message ?: "خطأ غير معروف"}"
                remoteDao.insertProfile(
                    profile.copy(
                        lastStatus = errStatus,
                        lastLatencyMs = -1L,
                        lastCheckedAt = System.currentTimeMillis(),
                    ),
                )
                RemoteProbeResult(
                    success = false,
                    statusLine = errStatus,
                    latencyMs = latency,
                    serverHeader = null,
                    poweredBy = null,
                )
            }
        }

    fun listTree(rootPath: String): List<ProjectFileNode> = storage.listProjectTree(rootPath)
}
