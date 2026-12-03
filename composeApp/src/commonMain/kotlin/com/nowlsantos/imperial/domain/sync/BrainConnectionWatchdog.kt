package com.nowlsantos.imperial.domain.sync

import com.nowlsantos.imperial.di.networkJson
import com.nowlsantos.imperial.domain.navigation.NodeNavigationEngine
import com.nowlsantos.imperial.platform.ioDispatcher
import com.nowlsantos.imperial.repository.ConciergeRepository
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.common.DocumentNode
import kotlinx.coroutines.withContext

sealed interface SyncResult {
    data class Success(
        val rootNode: DocumentNode,
        val startNode: DocumentNode,
        val devPath: List<DocumentNode>,
        val responseText: String,
        val isServerConnected: Boolean
    ) : SyncResult

    data class Failure(val errorMessage: String) : SyncResult
}

class BrainConnectionWatchdog(
    private val repository: ConciergeRepository,
    private val navigationEngine: NodeNavigationEngine,
    private val masterTreeLoader: suspend () -> String = {
        Res.readBytes("files/master_tree.json").decodeToString()
    }
) {

    suspend fun checkConnection(): Result<String> {
        return try {
            repository.checkConnection()
        } catch (e: Exception) {
            // Immediately fail-fast if backend is offline to remain in standalone mode
            Result.failure(e)
        }
    }

    suspend fun performInitialSync(
        devStartTarget: String = "Home"
    ): SyncResult = withContext(ioDispatcher) {
        val handshakeResult = repository.initialHandshake()

        if (handshakeResult.isSuccess) {
            val handshake = handshakeResult.getOrNull()
            val root = handshake?.node
            if (root != null) {
                val devPath = navigationEngine.findPathToNode(devStartTarget, root) ?: listOf(root)
                val startNode = devPath.lastOrNull() ?: root
                return@withContext SyncResult.Success(
                    rootNode = root,
                    startNode = startNode,
                    devPath = devPath,
                    responseText = handshake.text,
                    isServerConnected = true
                )
            }
        }

        // Offline fallback to packaged composeResources/files/master_tree.json
        Logger.w("Backend server offline. Falling back to local packaged master_tree.json")
        try {
            val jsonText = masterTreeLoader()
            val localRoot = networkJson.decodeFromString<DocumentNode>(jsonText)
            val devPath = navigationEngine.findPathToNode(devStartTarget, localRoot) ?: listOf(localRoot)
            val startNode = devPath.last()

            SyncResult.Success(
                rootNode = localRoot,
                startNode = startNode,
                devPath = devPath,
                responseText = localRoot.content,
                isServerConnected = false
            )
        } catch (e: Exception) {
            Logger.e("Local asset fallback failed: ${e.message}", e)
            SyncResult.Failure(e.message ?: "Unknown sync error")
        }
    }
}
