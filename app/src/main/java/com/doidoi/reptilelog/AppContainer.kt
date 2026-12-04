package com.doidoi.reptilelog

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.doidoi.reptilelog.backup.BackupRepository
import com.doidoi.reptilelog.data.ReptileRepository
import com.doidoi.reptilelog.data.SettingsRepository
import com.doidoi.reptilelog.data.db.Pet
import com.doidoi.reptilelog.data.db.ReptileDatabase
import com.doidoi.reptilelog.reminder.ReminderScheduler

private val Context.dataStore by preferencesDataStore(name = "settings")

class AppContainer(context: Context, prebuiltDb: ReptileDatabase? = null) {
    private val appContext = context.applicationContext
    val db: ReptileDatabase = prebuiltDb ?: ReptileDatabase.build(appContext)
    val repository = ReptileRepository(
        db = db,
        defaultFeederNames = appContext.resources.getStringArray(R.array.default_feeders).toList(),
        defaultPet = Pet(
            name = appContext.getString(R.string.default_pet_name),
            species = appContext.getString(R.string.default_pet_species),
        ),
    )
    val settings = SettingsRepository(appContext.dataStore)
    val backup = BackupRepository(db, appContext.filesDir)
    val reminders = ReminderScheduler(appContext)
    val filesDir = appContext.filesDir
}
