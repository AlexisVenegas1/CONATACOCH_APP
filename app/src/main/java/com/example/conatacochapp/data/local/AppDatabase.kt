package com.example.conatacochapp.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.conatacochapp.data.local.dao.SessionDao
import com.example.conatacochapp.data.local.entities.UserSessionEntity

@Database(entities = [UserSessionEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
}
