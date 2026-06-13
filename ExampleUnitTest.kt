package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Exercise
import com.example.data.WeightLog
import com.example.data.WorkoutRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

class WorkoutViewModel(val repository: WorkoutRepository) : ViewModel() {

    // Initialize with current day of the week (1 = Monday, 7 = Sunday)
    private val _selectedDay = MutableStateFlow(getCurrentDayOfWeek())
    val selectedDay: StateFlow<Int> = _selectedDay.asStateFlow()

    // Exercise details for showing logs/progression
    private val _selectedExerciseForLogs = MutableStateFlow<Exercise?>(null)
    val selectedExerciseForLogs: StateFlow<Exercise?> = _selectedExerciseForLogs.asStateFlow()

    // Rest Timer states
    private var timerJob: Job? = null
    private val _timerSecondsRemaining = MutableStateFlow(0)
    val timerSecondsRemaining: StateFlow<Int> = _timerSecondsRemaining.asStateFlow()

    private val _isTimerActive = MutableStateFlow(false)
    val isTimerActive: StateFlow<Boolean> = _isTimerActive.asStateFlow()

    private val _timerTotalSeconds = MutableStateFlow(0)
    val timerTotalSeconds: StateFlow<Int> = _timerTotalSeconds.asStateFlow()

    private val _timerExerciseName = MutableStateFlow<String?>(null)
    val timerExerciseName: StateFlow<String?> = _timerExerciseName.asStateFlow()

    init {
        // Pre-populate Database if empty
        viewModelScope.launch {
            repository.prepopulateIfNeeded()
        }
    }

    // Exercises of the selected day
    val exercisesForSelectedDay: StateFlow<List<Exercise>> = _selectedDay
        .flatMapLatest { day -> repository.getExercisesForDay(day) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Weight logs for the currently selected exercise
    val weightLogsForSelectedExercise: StateFlow<List<WeightLog>> = _selectedExerciseForLogs
        .flatMapLatest { exercise ->
            if (exercise != null) {
                repository.getWeightLogsForExercise(exercise.id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectDay(day: Int) {
        if (day in 1..7) {
            _selectedDay.value = day
        }
    }

    fun selectExerciseForLogs(exercise: Exercise?) {
        _selectedExerciseForLogs.value = exercise
    }

    // Timer functions
    fun startTimer(seconds: Int, exerciseName: String) {
        timerJob?.cancel()
        _timerTotalSeconds.value = seconds
        _timerSecondsRemaining.value = seconds
        _timerExerciseName.value = exerciseName
        _isTimerActive.value = true

        timerJob = viewModelScope.launch {
            while (_timerSecondsRemaining.value > 0) {
                delay(1000)
                _timerSecondsRemaining.update { it - 1 }
            }
            _isTimerActive.value = false
            _timerExerciseName.value = null
        }
    }

    fun stopTimer() {
        timerJob?.cancel()
        _isTimerActive.value = false
        _timerSecondsRemaining.value = 0
        _timerExerciseName.value = null
    }

    fun addExercise(name: String, category: String, sets: Int, reps: String, restTime: Int, weight: Float) {
        viewModelScope.launch {
            val exercise = Exercise(
                dayOfWeek = _selectedDay.value,
                name = name,
                category = category,
                sets = sets,
                reps = reps,
                restTimeSeconds = restTime,
                currentWeight = weight
            )
            val exerciseId = repository.insertExercise(exercise).toInt()
            if (weight > 0) {
                repository.insertWeightLog(
                    WeightLog(
                        exerciseId = exerciseId,
                        weight = weight,
                        repsCompleted = reps.toIntOrNull() ?: 10
                    )
                )
            }
        }
    }

    fun updateExercise(exercise: Exercise) {
        viewModelScope.launch {
            repository.updateExercise(exercise)
        }
    }

    fun deleteExercise(exercise: Exercise) {
        viewModelScope.launch {
            repository.deleteExercise(exercise)
            if (_selectedExerciseForLogs.value?.id == exercise.id) {
                _selectedExerciseForLogs.value = null
            }
        }
    }

    fun logNewWeight(exerciseId: Int, weight: Float, reps: Int) {
        viewModelScope.launch {
            // Insert weight log
            repository.insertWeightLog(
                WeightLog(
                    exerciseId = exerciseId,
                    weight = weight,
                    repsCompleted = reps
                )
            )
            
            // Also update the currentWeight of the exercise
            val currentExercises = exercisesForSelectedDay.value
            val match = currentExercises.find { it.id == exerciseId }
            if (match != null) {
                val updated = match.copy(currentWeight = weight, lastUpdated = System.currentTimeMillis())
                repository.updateExercise(updated)
                // Refresh active details if open
                if (_selectedExerciseForLogs.value?.id == exerciseId) {
                    _selectedExerciseForLogs.value = updated
                }
            }
        }
    }

    fun deleteWeightLog(id: Int) {
        viewModelScope.launch {
            repository.deleteWeightLog(id)
        }
    }

    fun incrementWeight(exercise: Exercise, increment: Float) {
        viewModelScope.launch {
            val newWeight = (exercise.currentWeight + increment).coerceAtLeast(0f)
            val updated = exercise.copy(currentWeight = newWeight, lastUpdated = System.currentTimeMillis())
            repository.updateExercise(updated)
            
            // Auto log the new weight to progression history
            repository.insertWeightLog(
                WeightLog(
                    exerciseId = exercise.id,
                    weight = newWeight,
                    repsCompleted = exercise.reps.toIntOrNull() ?: 10
                )
            )
            
            // Refresh detailed view weight logs representation
            if (_selectedExerciseForLogs.value?.id == exercise.id) {
                _selectedExerciseForLogs.value = updated
            }
        }
    }

    fun toggleSetCompleted(exercise: Exercise) {
        viewModelScope.launch {
            val currentCompleted = exercise.completedSetsCount
            val totalSets = exercise.sets
            val nextCompleted = if (currentCompleted >= totalSets) 0 else currentCompleted + 1
            
            val updated = exercise.copy(completedSetsCount = nextCompleted)
            repository.updateExercise(updated)

            // If user completes a set, trigger the timer automatically inside the requested 60-90s range
            if (nextCompleted in 1..totalSets) {
                val restTime = if (exercise.restTimeSeconds in 60..90) {
                    exercise.restTimeSeconds
                } else if (exercise.restTimeSeconds > 90) {
                    90
                } else if (exercise.restTimeSeconds in 1..59) {
                    60
                } else {
                    60 // Default fallback to 60s
                }
                startTimer(restTime, exercise.name)
            }
        }
    }

    fun resetDailyProgress() {
        viewModelScope.launch {
            val list = exercisesForSelectedDay.value
            for (ex in list) {
                if (ex.completedSetsCount > 0) {
                    repository.updateExercise(ex.copy(completedSetsCount = 0))
                }
            }
        }
    }

    // Firebase synchronization flows & operations
    val firebaseAvailable = com.example.data.FirebaseManager.isFirebaseAvailable.asStateFlow()
    val syncState = com.example.data.FirebaseManager.syncStatus.asStateFlow()
    val firebaseUser = com.example.data.FirebaseManager.currentUser.asStateFlow()

    fun firebaseLoginAnonymous() {
        viewModelScope.launch {
            com.example.data.FirebaseManager.signInAnonymously()
        }
    }

    fun firebaseLoginEmail(email: String, psw: String) {
        viewModelScope.launch {
            com.example.data.FirebaseManager.signInWithEmail(email, psw)
        }
    }

    fun firebaseLogout() {
        com.example.data.FirebaseManager.signOut()
    }

    fun triggerBackup() {
        viewModelScope.launch {
            val exercises = repository.allExercises.take(1).first()
            val logs = repository.allWeightLogs.take(1).first()
            com.example.data.FirebaseManager.syncUp(exercises, logs)
        }
    }

    fun triggerRestore() {
        viewModelScope.launch {
            com.example.data.FirebaseManager.syncDown { remoteExercises, remoteLogs ->
                repository.clearAndRestore(remoteExercises, remoteLogs)
            }
        }
    }

    private fun getCurrentDayOfWeek(): Int {
        val calendar = Calendar.getInstance()
        val day = calendar.get(Calendar.DAY_OF_WEEK)
        // Calendar.MONDAY = 2, Calendar.SUNDAY = 1
        return when (day) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }
}

class WorkoutViewModelFactory(private val repository: WorkoutRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WorkoutViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return WorkoutViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
