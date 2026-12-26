package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayCode: Int,
    val category: String,
    val sortOrder: Int,
    val name: String,
    val sets: Int,
    val reps: String,
    val completedSets: Int = 0,
    val loadKg: String = "",
    val biSetGroup: String? = null,
    val biSetPosition: Int = 0,
    val isDropSetLast: Boolean = false,
    val warmupPercent: Int? = null,
    val isCustom: Boolean = false,
    val notes: String = "",
)

/**
 * Representa um treino realizado em uma semana/dia específico ("treinos").
 * Cada semana gera um novo registro (weekStartDate ISO: yyyy-MM-dd),
 * mantendo todo o histórico anterior intacto.
 */
@Entity(tableName = "workouts")
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,           // yyyy-MM-dd da semana (segunda-feira) ou dia de criação
    val weekStartDate: String,  // yyyy-MM-dd da segunda-feira da semana (chave de reset semanal)
    val dayCode: Int,           // 1=SEG .. 5=SEX
    val completed: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

/**
 * Representa cada série concluída ("séries feitas").
 * Para cardio, distanceKm salva os km realizados.
 */
@Entity(tableName = "completed_sets")
data class CompletedSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: Long,
    val setNumber: Int,         // 1..N
    val loadKg: String = "",
    val reps: String = "",
    val distanceKm: String = "",
    val completedAtMillis: Long = System.currentTimeMillis(),
)
