package com.doidoi.reptilelog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.doidoi.reptilelog.ui.ReptileLogRoot
import com.doidoi.reptilelog.ui.theme.DoidoiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as ReptileLogApp).container
        setContent { DoidoiTheme { ReptileLogRoot(container) } }
    }
}
