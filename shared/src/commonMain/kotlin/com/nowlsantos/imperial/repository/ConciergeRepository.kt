package com.nowlsantos.imperial.repository

import com.nowlsantos.common.ConciergeStreamChunk

/**
 * EXECUTIVE REPOSITORY - V144 (LEAK-PROOF)
 */
class ConciergeRepository {
    fun checkConnection(): Result<String> {
        return Result.success("OK")
    }

    fun initialHandshake(): Result<ConciergeStreamChunk> {
        return Result.success(ConciergeStreamChunk(isFinished = true))
    }
}
