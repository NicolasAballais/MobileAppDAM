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

@Composable
fun MenuScreen(
    onSolicitudes: () -> Unit,
    onQrs:()-> Unit,
    onCerrarSesion: () -> Unit,
    onPosts: ()->Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = "Menú principal",
            style = MaterialTheme.typography.headlineMedium
        )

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
                text = "Consultar solicitud por QR"
            )
        }
        //POSTS
        Button(
            onClick = onPosts,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        ) {

            Text(
                text = "Posts"
            )
        }
        //CERRAR SESIÓN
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

