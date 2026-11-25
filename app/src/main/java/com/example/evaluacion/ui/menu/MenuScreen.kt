package com.example.evaluacion.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.TextButton
import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado

@Composable
fun MenuScreen(
    usuario: UsuarioAutenticado,
    cerrandoSesion: Boolean,
    onSolicitudesRemotas: () -> Unit,
    onSolicitudes: () -> Unit,
    onQrs:()-> Unit,
    onCerrarSesion: () -> Unit,
    onPosts: ()->Unit,
    onPerfil: () -> Unit,
    onGestionUsuarios: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = "Menú principal",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "${usuario.nombre} · ${usuario.rol.etiqueta}",
            modifier = Modifier.padding(top = 8.dp)
        )

        Button(
            onClick = onSolicitudesRemotas,
            enabled = !cerrandoSesion,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        ) {
            Text("Solicitudes en línea")
        }

        if (usuario.rol == RolUsuario.CLIENTE) {
            Button(
                onClick = onSolicitudes,
                enabled = !cerrandoSesion,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            ) {
                Text("Solicitudes locales (Room) — Demostración")
            }
            Button(
                onClick = onQrs,
                enabled = !cerrandoSesion,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            ) {
                Text("Consultar solicitud local por QR (Room)")
            }
        }
        if (usuario.rol == RolUsuario.ADMINISTRADOR) {
            Button(onClick = onGestionUsuarios, enabled = !cerrandoSesion,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Gestionar usuarios") }
        }
        Button(onClick = onPerfil, enabled = !cerrandoSesion,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Mi perfil") }
        //POSTS
        Button(
            onClick = onPosts,
            enabled = !cerrandoSesion,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        ) {

            Text(
                text = "API externa — Posts de demostración"
            )
        }
        //CERRAR SESIÓN
        TextButton(
            onClick = onCerrarSesion,
            enabled = !cerrandoSesion,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {

            Text(
                text = if (cerrandoSesion) "Cerrando sesión…" else "Cerrar sesión"
            )
        }

    }
}

