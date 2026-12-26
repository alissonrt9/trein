package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    // ==================== EXERCÍCIOS ====================
    @Query("SELECT * FROM exercises WHERE dayCode = :dayCode ORDER BY sortOrder ASC, id ASC")
    fun observeByDay(dayCode: Int): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE dayCode = :dayCode ORDER BY sortOrder ASC, id ASC")
    suspend fun getByDay(dayCode: Int): List<ExerciseEntity>

    @Query("SELECT * FROM exercises ORDER BY dayCode ASC, sortOrder ASC, id ASC")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises ORDER BY dayCode ASC, sortOrder ASC, id ASC")
    fun observeAllExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ExerciseEntity?

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun countAll(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM exercises WHERE dayCode = :dayCode AND category = :category")
    suspend fun getMaxSortOrder(dayCode: Int, category: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ExerciseEntity): Long

    @Update
    suspend fun update(item: ExerciseEntity)

    @Query("UPDATE exercises SET completedSets = :completedSets WHERE id = :id")
    suspend fun updateCompletedSets(id: Long, completedSets: Int)

    @Query("UPDATE exercises SET loadKg = :loadKg WHERE id = :id")
    suspend fun updateLoadKg(id: Long, loadKg: String)

    @Query("UPDATE exercises SET completedSets = 0 WHERE dayCode = :dayCode")
    suspend fun resetDayProgress(dayCode: Int)

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun deleteById(id: Long)

    // ==================== TREINOS (SESSÕES) ====================
    @Query("SELECT * FROM workouts WHERE weekStartDate = :weekStartDate AND dayCode = :dayCode ORDER BY id DESC LIMIT 1")
    suspend fun getWorkoutForWeekAndDay(weekStartDate: String, dayCode: Int): WorkoutSessionEntity?

    @Query("SELECT * FROM workouts WHERE weekStartDate = :weekStartDate AND dayCode = :dayCode ORDER BY id DESC LIMIT 1")
    fun observeWorkoutForWeekAndDay(weekStartDate: String, dayCode: Int): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workouts ORDER BY date DESC")
    fun observeAllWorkouts(): Flow<List<WorkoutSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkout(workout: WorkoutSessionEntity): Long

    @Query("UPDATE workouts SET completed = :completed WHERE id = :workoutId")
    suspend fun updateWorkoutCompleted(workoutId: Long, completed: Boolean)

    // ==================== SÉRIES FEITAS ====================
    @Query("SELECT * FROM completed_sets WHERE workoutId = :workoutId ORDER BY exerciseId ASC, setNumber ASC")
    fun observeSetsForWorkout(workoutId: Long): Flow<List<CompletedSetEntity>>

    @Query("SELECT * FROM completed_sets WHERE workoutId = :workoutId ORDER BY exerciseId ASC, setNumber ASC")
    suspend fun getSetsForWorkout(workoutId: Long): List<CompletedSetEntity>

    @Query("SELECT * FROM completed_sets WHERE workoutId = :workoutId AND exerciseId = :exerciseId ORDER BY setNumber ASC")
    fun observeSetsForWorkoutExercise(workoutId: Long, exerciseId: Long): Flow<List<CompletedSetEntity>>

    @Query("SELECT * FROM completed_sets WHERE workoutId = :workoutId AND exerciseId = :exerciseId AND setNumber = :setNumber LIMIT 1")
    suspend fun getCompletedSet(workoutId: Long, exerciseId: Long, setNumber: Int): CompletedSetEntity?

    @Query("SELECT * FROM completed_sets ORDER BY completedAtMillis ASC")
    fun observeAllCompletedSets(): Flow<List<CompletedSetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletedSet(set: CompletedSetEntity): Long

    @Query("DELETE FROM completed_sets WHERE workoutId = :workoutId AND exerciseId = :exerciseId AND setNumber = :setNumber")
    suspend fun deleteCompletedSet(workoutId: Long, exerciseId: Long, setNumber: Int)

    @Query("DELETE FROM completed_sets WHERE workoutId = :workoutId")
    suspend fun deleteAllSetsForWorkout(workoutId: Long)

    @Query(
        """
        SELECT cs.* FROM completed_sets cs
        INNER JOIN workouts w ON w.id = cs.workoutId
        WHERE cs.exerciseId = :exerciseId AND cs.workoutId != :excludeWorkoutId
        ORDER BY w.date DESC, cs.completedAtMillis DESC, cs.setNumber ASC
        """
    )
    fun observePreviousSetsForExercise(exerciseId: Long, excludeWorkoutId: Long): Flow<List<CompletedSetEntity>>

    @Query("SELECT * FROM workouts WHERE id = :workoutId LIMIT 1")
    suspend fun getWorkoutById(workoutId: Long): WorkoutSessionEntity?
}
