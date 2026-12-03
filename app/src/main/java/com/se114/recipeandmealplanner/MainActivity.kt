package com.se114.recipeandmealplanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.se114.recipeandmealplanner.core.ui.theme.RecipePlannerTheme
import com.se114.recipeandmealplanner.navigation.AppNavGraph

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as RecipePlannerApplication).container
        setContent {
            RecipePlannerTheme {
                AppNavGraph(appContainer = appContainer)
            }
        }
    }
}
