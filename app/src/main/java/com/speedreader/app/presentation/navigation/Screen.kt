package com.speedreader.app.presentation.navigation

sealed class Screen(val route: String) {
    object Main : Screen("main_screen")
    object Library : Screen("library_screen")
    object RecentBooks : Screen("recent_books_screen")
    
    object Reader : Screen("reader_screen/{bookUri}") {
        fun createRoute(bookUri: String) = "reader_screen/$bookUri"
    }
    object Rsvp : Screen("rsvp/{bookUri}?startIndex={startIndex}") {
        fun createRoute(bookUri: String, startIndex: Int = 0) = "rsvp/$bookUri?startIndex=$startIndex"
    }
    object LineReader : Screen("linereader/{mode}/{bookUri}") {
        fun createRoute(mode: String, bookUri: String) = "linereader/$mode/$bookUri"
    }
    object Settings : Screen("settings_screen")
    object Statistics : Screen("statistics_screen")
    object EyeTrainingHome : Screen("eye_training_home")
    object BookPicker : Screen("book_picker")
    object ExerciseSetup : Screen("exercise_setup/{type}") {
        fun createRoute(type: String): String = "exercise_setup/$type"
    }
    object ActiveExercise : Screen("active_exercise/{type}/{difficulty}/{wpm}/{durationMs}/{sourceUri}?locationType={locationType}&locationIndex={locationIndex}") {
        fun createRoute(
            type: String, 
            difficulty: String, 
            wpm: Int, 
            durationMs: Long, 
            sourceUri: String,
            locationType: String = "NONE",
            locationIndex: Int = -1
        ): String {
            return "active_exercise/$type/$difficulty/$wpm/$durationMs/$sourceUri?locationType=$locationType&locationIndex=$locationIndex"
        }
    }
}
