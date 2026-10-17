package com.example.evaluacion.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp


// Pantalla inicial de acceso a la aplicación.
// Para esta primera entrega el login es simulado,
// ya que el foco principal corresponde al módulo de solicitudes.
// Su propósito es permitir demostrar la secuencia de navegación:
// Login → Menú → Lista de solicitudes → Formulario.
@Composable
fun LoginScreen(
    onIngresar: () -> Unit
) {
    // Estos estados son exclusivamente visuales para este login simulado.
    // La autenticación real no forma parte del alcance actual.
    var correo by remember {
        mutableStateOf("")
    }

    var clave by remember {
        mutableStateOf("")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Título principal.
        Text(
            text = "Gestión de Solicitudes",
            style = MaterialTheme.typography.headlineMedium
        )

        // Correo ficticio utilizado solamente para representar
        // visualmente un formulario de acceso.
        OutlinedTextField(
            value = correo,
            onValueChange = {
                correo = it
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            label = {
                Text(text = "Correo")
            },
            singleLine = true
        )

        // Contraseña ficticia.
        // PasswordVisualTransformation oculta visualmente los caracteres.
        OutlinedTextField(
            value = clave,
            onValueChange = {
                clave = it
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            label = {
                Text(text = "Contraseña")
            },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true
        )

        // Al presionar ingresar se solicita navegar hacia el menú.
        // Por ahora no validamos credenciales reales,
        // porque ese módulo corresponde al alcance posterior del proyecto.
        Button(
            onClick = onIngresar,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        ) {

            Text(text = "Ingresar")
        }
    }
}

