package com.example.evaluacion.ui.usuarios

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun RecuperarContrasenaScreen(viewModel: RecuperacionViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val confirmacion = "Contraseña restablecida. Ya puedes iniciar sesión con la nueva contraseña."
    PantallaCuentas("Recuperar contraseña", estado.ocupado, estado.error,
        confirmacion.takeIf { estado.restablecida }, onVolver) {
        if (estado.restablecida) {
            Button(onClick = onVolver) { Text("Ir a iniciar sesión") }
        } else {
            var usuario by remember { mutableStateOf("") }
            var codigo by remember { mutableStateOf("") }
            var contrasena by remember { mutableStateOf("") }
            var repetir by remember { mutableStateOf("") }
            val habilitado = !estado.ocupado
            val errores = estado.errores

            Text("Pide un código al administrador. Antes de entregártelo, verificará tu identidad ficticia.")
            CampoCuenta("Nombre de usuario", usuario, {
                usuario = it
                viewModel.editar(CampoRecuperacion.USUARIO)
            }, habilitado, error = errores[CampoRecuperacion.USUARIO])
            CampoCuenta("Código de recuperación", codigo, {
                codigo = it
                viewModel.editar(CampoRecuperacion.CODIGO)
            }, habilitado, KeyboardType.Password, error = errores[CampoRecuperacion.CODIGO])
            CampoCuenta("Nueva contraseña", contrasena, {
                contrasena = it
                viewModel.editar(CampoRecuperacion.CONTRASENA)
            }, habilitado, KeyboardType.Password, error = errores[CampoRecuperacion.CONTRASENA], ayuda = "Mínimo 12 caracteres y máximo 72 bytes.")
            CampoCuenta("Confirmar nueva contraseña", repetir, {
                repetir = it
                viewModel.editar(CampoRecuperacion.CONFIRMACION)
            }, habilitado, KeyboardType.Password, error = errores[CampoRecuperacion.CONFIRMACION])
            Button(enabled = habilitado, onClick = { viewModel.restablecer(usuario, codigo, contrasena, repetir) }) {
                Text("Restablecer contraseña")
            }
        }
    }
}

@Composable
internal fun GenerarRecuperacionScreen(viewModel: RecuperacionViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    PantallaCuentas("Generar código de recuperación", estado.ocupado, estado.error, null, onVolver) {
        val emitido = estado.emitido
        if (emitido != null) {
            Text("Comparte este código solo con la persona verificada. Caduca en 10 minutos o al usarlo.")
            SelectionContainer {
                Text(emitido.codigo, style = MaterialTheme.typography.titleMedium)
            }
            Button(onClick = onVolver) { Text("Finalizar") }
        } else {
            var usuario by remember { mutableStateOf("") }
            var identidadVerificada by remember { mutableStateOf(false) }
            CampoCuenta("Nombre de usuario", usuario, {
                usuario = it
                viewModel.editar(CampoRecuperacion.USUARIO)
            }, !estado.ocupado, error = estado.errores[CampoRecuperacion.USUARIO])
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = identidadVerificada, enabled = !estado.ocupado, onCheckedChange = {
                    identidadVerificada = it
                    viewModel.editar(CampoRecuperacion.IDENTIDAD)
                })
                Text("Verifiqué la identidad ficticia del solicitante.")
            }
            estado.errores[CampoRecuperacion.IDENTIDAD]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(enabled = !estado.ocupado, onClick = { viewModel.generar(usuario, identidadVerificada) }) {
                Text("Emitir código")
            }
        }
    }
}
