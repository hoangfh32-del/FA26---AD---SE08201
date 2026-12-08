package com.example.aistudymentor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aistudymentor.ui.navigation.AppNavigation
import com.example.aistudymentor.ui.theme.AiStudyMentorTheme
import com.example.aistudymentor.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AiStudyMentorTheme {
                val mainViewModel: MainViewModel = viewModel()
                AppNavigation(viewModel = mainViewModel)
            }
        }
    }
}