package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.ChatDatabase
import com.example.data.ChatRepository

class DostApplication : Application() {
    val database: ChatDatabase by lazy {
        Room.databaseBuilder(
            applicationContext,
            ChatDatabase::class.java,
            "dost_ai_chat_database"
        ).fallbackToDestructiveMigration()
            .build()
    }

    val repository: ChatRepository by lazy {
        ChatRepository(database.chatDao())
    }
}
