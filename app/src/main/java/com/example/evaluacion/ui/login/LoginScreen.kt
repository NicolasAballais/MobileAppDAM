package com.example.evaluacion.ui.login

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.evaluacion.data.remote.backend.AccesoRedDesarrollo


@Composable
fun LoginScreen(
    estado: EstadoLogin,
    onIngresar: (String, String) -> Unit,
    onReintentar: () -> Unit,
    onRegistrarse: () -> Unit
) {

    var usuarioId by remember {
        mutableStateOf("")
    }

    var clave by remember {
        mutableStateOf("")
    }
    val context = LocalContext.current
    var accionPendiente by remember { mutableStateOf<(() -> Unit)?>(null) }
    var permisoDenegado by remember { mutableStateOf(false) }
    val pedirRedLocal = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        val accion = accionPendiente
        accionPendiente = null
        permisoDenegado = !concedido
        if (concedido) accion?.invoke()
    }

    fun conAccesoLocal(accion: () -> Unit) {
        permisoDenegado = false
        if (AccesoRedDesarrollo.concedido(context)) {
            accion()
        } else {
            accionPendiente = accion
            pedirRedLocal.launch(AccesoRedDesarrollo.PERMISO)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = "Gestión de Solicitudes",
            style = MaterialTheme.typography.headlineMedium
        )

        OutlinedTextField(
            value = usuarioId,
            onValueChange = {
                usuarioId = it
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            label = {
                Text(text = "Nombre de usuario")
            },
            enabled = !estado.cargando,
            isError = estado.usuarioError != null,
            supportingText = { estado.usuarioError?.let { Text(it) } },
            singleLine = true
        )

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
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            enabled = !estado.cargando,
            isError = estado.claveError != null,
            supportingText = { estado.claveError?.let { Text(it) } },
            singleLine = true
        )

        val mensaje = if (permisoDenegado) {
            "Permite el acceso a la red local para usar el backend de desarrollo."
        } else estado.mensaje
        mensaje?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = { conAccesoLocal { onIngresar(usuarioId, clave) } },
            enabled = !estado.cargando,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        ) {

            Text(text = if (estado.cargando) "Comprobando sesión…" else "Ingresar")
        }

        TextButton(onClick = { conAccesoLocal(onRegistrarse) }, enabled = !estado.cargando) {
            Text("Registrarse")
        }

        if (estado.permiteReintentar) {
            TextButton(onClick = { conAccesoLocal(onReintentar) }) {
                Text("Reintentar sesión")
            }
        }
    }
}

