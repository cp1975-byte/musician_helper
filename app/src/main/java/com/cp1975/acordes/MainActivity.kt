package com.cp1975.acordes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.cp1975.acordes.ui.AppNav
import com.cp1975.acordes.ui.theme.AcordesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AcordesTheme {
                AppNav()
            }
        }
    }
}
