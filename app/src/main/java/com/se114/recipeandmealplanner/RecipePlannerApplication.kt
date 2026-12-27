package com.se114.recipeandmealplanner

import android.app.Application
import com.se114.recipeandmealplanner.di.AppContainer
import com.se114.recipeandmealplanner.di.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RecipePlannerApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        // Bộ dịch đi cùng app: tải sẵn ngay lần mở đầu tiên để xem món không phải chờ.
        applicationScope.launch { container.recipeTranslationRepository.prepare() }
    }
}
