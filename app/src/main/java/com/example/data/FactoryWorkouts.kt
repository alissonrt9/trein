package com.example.data

object FactoryWorkouts {
    private const val TREADMILL_INTERVAL_NOTE =
        "5,5–6 km/h, com 1 min a 6,5 km/h a cada 5 min. Sem corrida e sem inclinação."
    private const val DROP_SET_NOTE =
        "Drop set na última: reduzir 20–25% da carga (máx. 2 reduções)."

    /**
     * Treino de fábrica SEM seção de aquecimento separada:
     * - As 2 séries leves (12 reps 50% e 6 reps 70%) ficam dentro do 1º exercício de força.
     * - A esteira é um único cartão de cardio com os km totais do dia.
     */
    fun buildAll(): List<ExerciseEntity> = buildList {
        // ==================== SEG (Peito / Tríceps) ====================
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.MONDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 10,
                name = "Supino reto",
                sets = 4,
                reps = "6-8",
                notes = "Inclui 2 séries leves antes (12 reps 50% e 6 reps 70%).",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.MONDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 20,
                name = "Inclinado com halteres",
                sets = 3,
                reps = "8-10",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.MONDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 30,
                name = "Crossover",
                sets = 3,
                reps = "12-15",
                isDropSetLast = true,
                notes = DROP_SET_NOTE,
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.MONDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 40,
                name = "Tríceps corda",
                sets = 3,
                reps = "12",
                biSetGroup = "seg_triceps",
                biSetPosition = 0,
                notes = "Bi-set com Tríceps testa. Pausa só após o par.",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.MONDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 41,
                name = "Tríceps testa",
                sets = 3,
                reps = "10-12",
                biSetGroup = "seg_triceps",
                biSetPosition = 1,
                notes = "Completa o bi-set e inicia pausa de 2:30.",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.MONDAY.dayCode,
                category = StepCategory.CARDIO.dbValue,
                sortOrder = 100,
                name = "Esteira",
                sets = 1,
                reps = "3 km",
                notes = "Inclui os 5 min leves iniciais. $TREADMILL_INTERVAL_NOTE",
            )
        )

        // ==================== TER (Costas / Bíceps) ====================
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.TUESDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 10,
                name = "Puxada frente",
                sets = 4,
                reps = "8-10",
                notes = "Inclui 2 séries leves antes (12 reps 50% e 6 reps 70%).",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.TUESDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 20,
                name = "Remada curvada",
                sets = 4,
                reps = "8",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.TUESDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 30,
                name = "Remada baixa",
                sets = 3,
                reps = "10-12",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.TUESDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 40,
                name = "Rosca direta",
                sets = 3,
                reps = "10",
                biSetGroup = "ter_biceps",
                biSetPosition = 0,
                notes = "Bi-set com Rosca martelo. Pausa só após o par.",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.TUESDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 41,
                name = "Rosca martelo",
                sets = 3,
                reps = "12",
                biSetGroup = "ter_biceps",
                biSetPosition = 1,
                notes = "Completa o bi-set e inicia pausa de 2:30.",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.TUESDAY.dayCode,
                category = StepCategory.CARDIO.dbValue,
                sortOrder = 100,
                name = "Esteira",
                sets = 1,
                reps = "3 km",
                notes = "Inclui os 5 min leves iniciais. $TREADMILL_INTERVAL_NOTE",
            )
        )

        // ==================== QUA (Só Cardio) ====================
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.WEDNESDAY.dayCode,
                category = StepCategory.CARDIO.dbValue,
                sortOrder = 100,
                name = "Esteira",
                sets = 1,
                reps = "7-9 km",
                notes = "Máx. 6 km/h. Sem corrida e sem inclinação. Semanas 1–2: 7 km • 3–4: 8 km • 5–7: 9 km.",
            )
        )

        // ==================== QUI (Pernas - sem esteira) ====================
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.THURSDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 10,
                name = "Leg press",
                sets = 4,
                reps = "8-10",
                notes = "Inclui 2 séries leves antes (12 reps 50% e 6 reps 70%). Sem esteira hoje.",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.THURSDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 20,
                name = "Extensora",
                sets = 3,
                reps = "12",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.THURSDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 30,
                name = "Mesa flexora",
                sets = 4,
                reps = "10-12",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.THURSDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 40,
                name = "Adutora",
                sets = 3,
                reps = "15",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.THURSDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 50,
                name = "Panturrilha",
                sets = 4,
                reps = "15",
            )
        )

        // ==================== SEX (Ombros / Abdômen) ====================
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.FRIDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 10,
                name = "Desenvolvimento",
                sets = 4,
                reps = "8-10",
                notes = "Inclui 2 séries leves antes (12 reps 50% e 6 reps 70%).",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.FRIDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 20,
                name = "Elevação lateral",
                sets = 4,
                reps = "12-15",
                isDropSetLast = true,
                notes = DROP_SET_NOTE,
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.FRIDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 30,
                name = "Crucifixo inverso",
                sets = 3,
                reps = "12-15",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.FRIDAY.dayCode,
                category = StepCategory.EXERCISE.dbValue,
                sortOrder = 40,
                name = "Abdominal na máquina",
                sets = 4,
                reps = "12-15",
            )
        )
        add(
            ExerciseEntity(
                dayCode = WorkoutDay.FRIDAY.dayCode,
                category = StepCategory.CARDIO.dbValue,
                sortOrder = 100,
                name = "Esteira",
                sets = 1,
                reps = "3 km",
                notes = "Inclui os 5 min leves iniciais. $TREADMILL_INTERVAL_NOTE",
            )
        )
    }
}
