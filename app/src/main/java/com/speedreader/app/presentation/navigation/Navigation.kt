package com.speedreader.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.speedreader.app.presentation.library.LibraryScreen
import com.speedreader.app.presentation.main.MainScreen
import com.speedreader.app.presentation.reader.NormalReaderScreen
import com.speedreader.app.presentation.reader.PdfOriginalPageScreen
import com.speedreader.app.presentation.reader.EpubOriginalPageScreen
import com.speedreader.app.presentation.reader.LineReaderScreen
import com.speedreader.app.presentation.rsvp.RsvpScreen
import com.speedreader.app.presentation.settings.SettingsScreen
import com.speedreader.app.presentation.statistics.StatisticsScreen
import com.speedreader.app.presentation.training.ActiveExerciseScreen
import com.speedreader.app.presentation.training.BookPickerScreen
import com.speedreader.app.presentation.training.ExerciseSetupScreen

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    
    NavHost(navController = navController, startDestination = Screen.Main.route) {
        composable(Screen.Main.route) {
            MainScreen(rootNavController = navController)
        }
        
        composable(Screen.Settings.route) {
            SettingsScreen(navController = navController)
        }
        
        composable(Screen.Statistics.route) {
            StatisticsScreen(navController = navController)
        }
        
        composable(
            route = Screen.Reader.route,
            arguments = listOf(navArgument("bookUri") { type = NavType.StringType })
        ) { backStackEntry ->
            val bookUri = backStackEntry.arguments?.getString("bookUri") ?: ""
            NormalReaderScreen(navController = navController)
        }

        composable("pdf_original/{bookUri}", arguments = listOf(navArgument("bookUri") { type = NavType.StringType })) { entry ->
            PdfOriginalPageScreen(navController, entry.arguments?.getString("bookUri").orEmpty())
        }

        composable("epub_original/{bookUri}", arguments = listOf(navArgument("bookUri") { type = NavType.StringType })) { entry ->
            EpubOriginalPageScreen(navController, entry.arguments?.getString("bookUri").orEmpty())
        }
        
        composable(
            route = Screen.Rsvp.route,
            arguments = listOf(
                navArgument("bookUri") { type = NavType.StringType },
                navArgument("startIndex") { 
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            // The viewmodel extracts arguments using SavedStateHandle, so we just pass navController
            RsvpScreen(navController = navController)
        }
        
        composable(
            route = Screen.LineReader.route,
            arguments = listOf(
                navArgument("mode") { type = NavType.StringType },
                navArgument("bookUri") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val mode = backStackEntry.arguments?.getString("mode") ?: "Line"
            LineReaderScreen(navController = navController, mode = mode)
        }
        
        composable(
            route = Screen.ExerciseSetup.route,
            arguments = listOf(
                navArgument("type") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val type = backStackEntry.arguments?.getString("type") ?: ""
            ExerciseSetupScreen(
                navController = navController,
                exerciseType = type
            )
        }
        
        composable(Screen.BookPicker.route) {
            BookPickerScreen(navController = navController)
        }
        
        composable(
            route = Screen.ActiveExercise.route,
            arguments = listOf(
                navArgument("type") { type = NavType.StringType },
                navArgument("difficulty") { type = NavType.StringType },
                navArgument("wpm") { type = NavType.IntType },
                navArgument("durationMs") { type = NavType.LongType },
                navArgument("sourceUri") { type = NavType.StringType },
                navArgument("locationType") { 
                    type = NavType.StringType 
                    defaultValue = "NONE"
                },
                navArgument("locationIndex") { 
                    type = NavType.IntType 
                    defaultValue = -1
                }
            )
        ) { backStackEntry ->
            val type = backStackEntry.arguments?.getString("type") ?: ""
            val difficulty = backStackEntry.arguments?.getString("difficulty") ?: ""
            val wpm = backStackEntry.arguments?.getInt("wpm") ?: 250
            val durationMs = backStackEntry.arguments?.getLong("durationMs") ?: 120_000L
            val encodedUri = backStackEntry.arguments?.getString("sourceUri") ?: ""
            val locationType = backStackEntry.arguments?.getString("locationType") ?: "NONE"
            val locationIndex = backStackEntry.arguments?.getInt("locationIndex") ?: -1
            
            // Navigation has already decoded the route argument once. Decoding again corrupts
            // percent-escaped document IDs carried inside SAF content URIs.
            val uri = encodedUri

            ActiveExerciseScreen(
                navController = navController,
                exerciseType = type,
                difficulty = difficulty,
                wpm = wpm,
                durationMs = durationMs,
                sourceUri = uri,
                locationType = locationType,
                locationIndex = locationIndex
            )
        }
    }
}
