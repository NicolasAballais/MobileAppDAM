package com.example.evaluacion.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.TextButton

// Pantalla principal de menú.
// Para esta primera entrega funciona como punto intermedio entre el Login y el módulo de Solicitudes.
// El caso completo tendrá más funcionalidades posteriormente, pero actualmente el foco corresponde
// al módulo de solicitudes.
@Composable
fun MenuScreen(
    onSolicitudes: () -> Unit,
    onQrs:()-> Unit,
    onCerrarSesion: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Título de bienvenida al menú principal.
        Text(
            text = "Menú principal",
            style = MaterialTheme.typography.headlineMedium
        )

        // Acceso al módulo funcional desarrollado
        // para esta primera entrega.
        Button(
            onClick = onSolicitudes,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        ) {

            Text(
                text = "Gestionar solicitudes"
            )
        }
        //Qrs
        Button(
            onClick = onQrs,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        ) {

            Text(
                text = "Gestionar Qrs"
            )
        }

        // Permite cerrar la sesión simulada
        // y regresar a la pantalla de Login.
        TextButton(
            onClick = onCerrarSesion,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {

            Text(
                text = "Cerrar sesión"
            )
        }
    }
}

