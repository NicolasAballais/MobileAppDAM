package com.example.evaluacion.ui.solicitudremota

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun FormularioRemoto(estado: EstadoSolicitudesRemotas, viewModel: SolicitudesRemotasViewModel) {
    val borrador = estado.borrador
    val errores = estado.erroresBorrador
    val servicio = estado.catalogo.firstOrNull { it.id == borrador.servicioId }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SelectorRemoto(
            etiqueta = "Servicio del catálogo",
            seleccionado = servicio?.nombre.orEmpty(),
            opciones = estado.catalogo,
            nombre = { it.nombre },
            habilitado = !estado.cargando,
            error = errores.servicio,
            elegir = { viewModel.cambiarBorrador(borrador.copy(servicioId = it.id)) }
        )
        servicio?.let { Text("Categoría: ${it.categoria}") }
        if (estado.catalogo.isEmpty() && !estado.cargando && estado.error == null) {
            Text("El catálogo no tiene servicios disponibles.")
        }
        CampoRemoto(
            etiqueta = "Título",
            valor = borrador.titulo,
            cambiar = { viewModel.cambiarBorrador(borrador.copy(titulo = it)) },
            habilitado = !estado.cargando,
            error = errores.titulo
        )
        CampoRemoto(
            etiqueta = "Descripción",
            valor = borrador.descripcion,
            cambiar = { viewModel.cambiarBorrador(borrador.copy(descripcion = it)) },
            habilitado = !estado.cargando,
            error = errores.descripcion,
            lineas = 3
        )
        Button(
            onClick = viewModel::crear,
            enabled = !estado.cargando && !estado.borradorPorComprobar && estado.catalogo.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Enviar solicitud")
        }
    }
}

@Composable
internal fun CampoRemoto(
    etiqueta: String,
    valor: String,
    cambiar: (String) -> Unit,
    habilitado: Boolean,
    error: String? = null,
    lineas: Int = 1
) {
    OutlinedTextField(
        value = valor,
        onValueChange = cambiar,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(etiqueta) },
        enabled = habilitado,
        singleLine = lineas == 1,
        minLines = lineas,
        isError = error != null,
        supportingText = error?.let { { Text(it) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> SelectorRemoto(
    etiqueta: String,
    seleccionado: String,
    opciones: List<T>,
    nombre: (T) -> String,
    habilitado: Boolean,
    error: String? = null,
    elegir: (T) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }
    val disponible = habilitado && opciones.isNotEmpty()
    ExposedDropdownMenuBox(
        expanded = abierto && disponible,
        onExpandedChange = { abierto = it && disponible }
    ) {
        OutlinedTextField(
            value = seleccionado,
            onValueChange = {},
            readOnly = true,
            enabled = disponible,
            singleLine = true,
            label = { Text(etiqueta) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(abierto && disponible) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            modifier = Modifier.menuAnchor(
                ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                enabled = disponible
            ).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = abierto && disponible, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(nombre(opcion)) },
                    onClick = {
                        abierto = false
                        elegir(opcion)
                    }
                )
            }
        }
    }
}
