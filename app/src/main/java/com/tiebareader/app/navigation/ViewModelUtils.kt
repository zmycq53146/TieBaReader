package com.tiebareader.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tiebareader.app.TiebaApplication

@Composable
inline fun <reified T : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (TiebaApplication) -> T,
): T {
    val app = LocalContext.current.applicationContext as TiebaApplication
    return viewModel(
        key = key,
        factory = viewModelFactory { initializer { create(app) } },
    )
}
