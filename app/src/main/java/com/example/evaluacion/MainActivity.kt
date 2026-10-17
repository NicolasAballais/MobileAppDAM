package com.example.evaluacion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.evaluacion.ui.navigation.AppNavigation
import com.example.evaluacion.ui.theme.EvaluacionTheme


// Activity principal de la aplicación.
//
// Su responsabilidad es iniciar Compose,
// aplicar el tema visual y cargar AppNavigation.
//
// La navegación y las pantallas se administran
// fuera de MainActivity para mantener responsabilidades separadas.
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {

            // Aplica el tema Material 3 de la aplicación.
            EvaluacionTheme {

                // Inicia el sistema de navegación.
                // Desde aquí se mostrará primero LoginScreen.
                AppNavigation()
            }
        }
    }
}