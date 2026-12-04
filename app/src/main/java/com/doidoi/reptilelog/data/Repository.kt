package com.doidoi.reptilelog.data

import com.doidoi.reptilelog.data.db.FeederType
import com.doidoi.reptilelog.data.db.Pet
import com.doidoi.reptilelog.data.db.ReptileDatabase

class ReptileRepository(
    val db: ReptileDatabase,
    private val defaultFeederNames: List<String>,
    private val defaultPet: Pet,
) {
    val entries = db.logEntryDao()
    val feeders = db.feederTypeDao()
    val supplies = db.supplyDao()
    val pet = db.petDao()

    suspend fun ensureSeeded() {
        if (feeders.count() == 0) feeders.insertAll(defaultFeederNames.map { FeederType(name = it) })
        if (pet.get() == null) pet.upsert(defaultPet)
    }

    /** Archive if any entry still references it, otherwise delete. */
    suspend fun removeFeederType(f: FeederType) {
        if (entries.countForFeeder(f.id) > 0) feeders.upsert(f.copy(archived = true)) else feeders.delete(f)
    }
}
