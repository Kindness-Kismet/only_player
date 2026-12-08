package one.only.player.core.database

import androidx.room.withTransaction

interface DatabaseTransactionRunner {
    suspend fun <R> runInTransaction(block: suspend () -> R): R
}

internal class RoomDatabaseTransactionRunner(
    private val database: MediaDatabase,
) : DatabaseTransactionRunner {
    override suspend fun <R> runInTransaction(block: suspend () -> R): R = database.withTransaction(block)
}
