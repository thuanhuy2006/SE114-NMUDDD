package com.se114.recipeandmealplanner

import android.app.Application
import com.se114.recipeandmealplanner.di.AppContainer
import com.se114.recipeandmealplanner.di.DefaultAppContainer

class RecipePlannerApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
