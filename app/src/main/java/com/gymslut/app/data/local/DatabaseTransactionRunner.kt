package com.gymslut.app.data.local

import androidx.room.RoomDatabase
import androidx.room.withTransaction

/**
 * Executor transacional injetável para operações multi-DAO no Room sem expor [GymSlutDatabase] aos repositórios.
 */
interface DatabaseTransactionRunner {
    suspend fun <T> runInTransaction(block: suspend () -> T): T
}

class RoomDatabaseTransactionRunner(
    private val database: RoomDatabase
) : DatabaseTransactionRunner {
    override suspend fun <T> runInTransaction(block: suspend () -> T): T =
        database.withTransaction { block() }
}
