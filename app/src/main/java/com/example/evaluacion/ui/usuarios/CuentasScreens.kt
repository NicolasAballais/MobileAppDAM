package com.example.evaluacion.ui.usuarios

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.remote.backend.AltaUsuarioRequest
import com.example.evaluacion.data.remote.backend.EditarPerfilRequest
import com.example.evaluacion.data.remote.backend.UsuarioResponse

@Composable
fun RegistroScreen(viewModel: CuentasViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    PantallaCuentas("Registrarse", estado, onVolver) {
        if (estado.confirmacion == null) {
            FormularioAlta(true, estado, "Crear cuenta", viewModel::actualizarErroresAlta, viewModel::alta)
        } else {
            Button(onClick = onVolver) { Text("Ir a iniciar sesión") }
        }
    }
}

@Composable
fun GestionUsuariosScreen(viewModel: CuentasViewModel, onGenerarRecuperacion: (() -> Unit)? = null, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var mostrarAlta by remember { mutableStateOf(false) }
    LaunchedEffect(estado.confirmacion) { if (estado.confirmacion != null) mostrarAlta = false }

    PantallaCuentas("Gestionar usuarios", estado, onVolver) {
        if (mostrarAlta) {
            FormularioAlta(false, estado, "Registrar técnico", viewModel::actualizarErroresAlta, viewModel::alta)
            TextButton(enabled = !estado.ocupado, onClick = {
                viewModel.reiniciarAlta()
                mostrarAlta = false
            }) { Text("Cancelar") }
        } else {
            Button(enabled = !estado.ocupado, onClick = {
                viewModel.reiniciarAlta()
                mostrarAlta = true
            }) { Text("Crear técnico") }
            if (onGenerarRecuperacion != null) {
                TextButton(enabled = !estado.ocupado, onClick = onGenerarRecuperacion) {
                    Text("Generar código de recuperación")
                }
            }
            Text("Técnicos registrados", style = MaterialTheme.typography.titleMedium)
            estado.tecnicos?.let { tecnicos ->
                if (tecnicos.isEmpty()) Text("No hay técnicos registrados.")
                tecnicos.forEach { Text("${it.nombre.orEmpty()} · ${it.id.orEmpty()}") }
            }
            if (!estado.ocupado && estado.error != null) {
                TextButton(onClick = viewModel::cargar) { Text("Actualizar listado") }
            }
        }
    }
}

@Composable
fun PerfilScreen(viewModel: CuentasViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var editando by remember { mutableStateOf(false) }
    LaunchedEffect(estado.confirmacion) { if (estado.confirmacion != null) editando = false }

    PantallaCuentas("Mi perfil", estado, onVolver) {
        val perfil = estado.perfil
        if (perfil != null) {
            val rol = RolUsuario.entries.firstOrNull { it.name == perfil.rol }
            Text("Nombre de usuario: ${perfil.id.orEmpty()}")
            Text("Perfil: ${rol?.etiqueta ?: perfil.rol.orEmpty()}")
            if (editando) {
                FormularioPerfil(perfil, !estado.ocupado, viewModel::editarPerfil)
                TextButton(enabled = !estado.ocupado, onClick = { editando = false }) { Text("Cancelar") }
            } else {
                Text("Nombre: ${perfil.nombre.orEmpty()}")
                Text("Correo: ${perfil.correo ?: "Sin registrar"}")
                Text("Empresa: ${perfil.empresa ?: "Sin registrar"}")
                if (perfil.editable == true) {
                    Button(enabled = !estado.ocupado, onClick = { editando = true }) { Text("Editar perfil") }
                }
            }
        } else if (!estado.ocupado && estado.error != null) {
            TextButton(onClick = viewModel::cargar) { Text("Reintentar") }
        }
    }
}

@Composable
private fun PantallaCuentas(titulo: String, estado: EstadoCuentas, onVolver: () -> Unit, contenido: @Composable () -> Unit) =
    PantallaCuentas(titulo, estado.ocupado, estado.error, estado.confirmacion, onVolver, contenido)

@Composable
internal fun PantallaCuentas(titulo: String, ocupado: Boolean, error: String?, confirmacion: String?,
    onVolver: () -> Unit, contenido: @Composable () -> Unit) {
    BackHandler(enabled = ocupado) {}
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TextButton(enabled = !ocupado, onClick = onVolver) { Text("Volver") }
        Text(titulo, style = MaterialTheme.typography.headlineSmall)
        if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        confirmacion?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        contenido()
    }
}

@Composable
private fun FormularioAlta(
    empresaVisible: Boolean,
    estado: EstadoCuentas,
    textoBoton: String,
    revisar: (CampoAlta, AltaUsuarioRequest, String) -> Unit,
    guardar: (AltaUsuarioRequest, String) -> Unit
) {
    var datos by remember { mutableStateOf(AltaUsuarioRequest("", "", "", "", null)) }
    var confirmacion by remember { mutableStateOf("") }
    val habilitado = !estado.ocupado
    val errores = estado.erroresAlta

    fun cambiar(campo: CampoAlta, nuevos: AltaUsuarioRequest) {
        datos = nuevos
        revisar(campo, nuevos, confirmacion)
    }

    CampoCuenta("Nombre de usuario", datos.usuarioId, { cambiar(CampoAlta.USUARIO, datos.copy(usuarioId = it)) },
        habilitado, error = errores[CampoAlta.USUARIO],
        ayuda = "Lo usarás para iniciar sesión. Usa de 3 a 64 caracteres y empieza con una minúscula o un número. " +
            "Admite minúsculas, números, puntos, guiones y guiones bajos. Evita exactamente 24 caracteres hexadecimales.")
    CampoCuenta("Nombre", datos.nombre, { cambiar(CampoAlta.NOMBRE, datos.copy(nombre = it)) },
        habilitado, error = errores[CampoAlta.NOMBRE])
    CampoCuenta("Correo electrónico", datos.correo, { cambiar(CampoAlta.CORREO, datos.copy(correo = it)) },
        habilitado, KeyboardType.Email, error = errores[CampoAlta.CORREO])
    if (empresaVisible) {
        CampoCuenta("Empresa (opcional)", datos.empresa.orEmpty(), { cambiar(CampoAlta.EMPRESA, datos.copy(empresa = it)) },
            habilitado, error = errores[CampoAlta.EMPRESA])
    }
    CampoCuenta("Contraseña", datos.contrasena, { cambiar(CampoAlta.CONTRASENA, datos.copy(contrasena = it)) },
        habilitado, KeyboardType.Password, error = errores[CampoAlta.CONTRASENA],
        ayuda = "Mínimo 12 caracteres y máximo 72 bytes.")
    CampoCuenta("Confirmar contraseña", confirmacion, {
        confirmacion = it
        revisar(CampoAlta.CONFIRMACION, datos, it)
    }, habilitado, KeyboardType.Password, error = errores[CampoAlta.CONFIRMACION])
    Button(enabled = habilitado, onClick = { guardar(datos, confirmacion) }) {
        Text(textoBoton)
    }
}

@Composable
private fun FormularioPerfil(perfil: UsuarioResponse, habilitado: Boolean, guardar: (EditarPerfilRequest) -> Unit) {
    var nombre by remember(perfil) { mutableStateOf(perfil.nombre.orEmpty()) }
    var correo by remember(perfil) { mutableStateOf(perfil.correo.orEmpty()) }
    var empresa by remember(perfil) { mutableStateOf(perfil.empresa.orEmpty()) }
    CampoCuenta("Nombre", nombre, { nombre = it }, habilitado)
    CampoCuenta("Correo electrónico", correo, { correo = it }, habilitado, KeyboardType.Email)
    CampoCuenta("Empresa (opcional)", empresa, { empresa = it }, habilitado)
    Button(enabled = habilitado, onClick = { guardar(EditarPerfilRequest(nombre, correo, empresa)) }) { Text("Guardar perfil") }
}

@Composable
internal fun CampoCuenta(
    etiqueta: String, valor: String, onCambiar: (String) -> Unit, habilitado: Boolean,
    teclado: KeyboardType = KeyboardType.Text,
    error: String? = null,
    ayuda: String? = null
) {
    val apoyo = error ?: ayuda
    OutlinedTextField(valor, onCambiar, Modifier.fillMaxWidth(), enabled = habilitado,
        label = { Text(etiqueta) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = teclado),
        isError = error != null, supportingText = if (apoyo == null) null else { { Text(apoyo) } },
        visualTransformation = if (teclado == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None)
}
