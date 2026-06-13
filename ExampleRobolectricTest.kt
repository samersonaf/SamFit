package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val dayOfWeek: Int, // 1 = Segunda-feira, 2 = Terça-feira, ..., 7 = Domingo
    val name: String,
    val category: String, // e.g., Peito, Costas, Pernas, Ombros, Braços, Geral
    val sets: Int = 4,
    val reps: String = "10", // e.g., "12" or "8-12"
    val restTimeSeconds: Int = 60,
    val currentWeight: Float = 0.0f,
    val completedSetsCount: Int = 0, // Reset ou progresso ativo do treino de hoje
    val lastUpdated: Long = System.currentTimeMillis()
)
