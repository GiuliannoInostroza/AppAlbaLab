package com.example.albalab.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.albalab.ui.components.BarraSuperior
import com.example.albalab.ui.components.CampoTexto
import com.example.albalab.viewmodel.MainViewModel
import com.example.albalab.viewmodel.UsuarioViewModel

// Formulario: recuperar contraseña en 2 pasos.
// 1) Se escribe el correo y el auth-service genera un código de 6 números (llega como notificación).
// 2) Se escribe el código y la nueva contraseña
@Composable
fun RecuperarScreen(
    mainViewModel: MainViewModel,
    usuarioViewModel: UsuarioViewModel
) {
    val context = LocalContext.current
    val estado by usuarioViewModel.recuperar.collectAsState()

    // El código llega como notificación: en Android 13 o superior se pide el permiso
    val permisoNotificaciones = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        topBar = { BarraSuperior(titulo = "Recuperar contraseña", onVolver = { mainViewModel.navigateBack() }) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (estado.codigoEnviado) {
                        "Te enviamos un código de 6 números (revisa tus notificaciones). Escríbelo junto a tu nueva contraseña."
                    } else {
                        "Escribe el correo de tu cuenta y te enviaremos un código para crear una nueva contraseña."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                CampoTexto(
                    valor = estado.correo,
                    onValorChange = usuarioViewModel::onRecuperarCorreoChange,
                    etiqueta = "Correo electrónico",
                    icono = Icons.Filled.Email,
                    error = estado.errores.correo,
                    teclado = KeyboardType.Email
                )

                // Paso 2: aparece con animación cuando el código ya fue enviado
                AnimatedVisibility(visible = estado.codigoEnviado) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CampoTexto(
                            valor = estado.codigo,
                            onValorChange = usuarioViewModel::onRecuperarCodigoChange,
                            etiqueta = "Código de 6 números",
                            icono = Icons.Filled.Pin,
                            error = estado.errores.codigo,
                            teclado = KeyboardType.Number
                        )
                        CampoTexto(
                            valor = estado.clave,
                            onValorChange = usuarioViewModel::onRecuperarClaveChange,
                            etiqueta = "Nueva contraseña",
                            icono = Icons.Filled.Lock,
                            error = estado.errores.clave,
                            esClave = true,
                            teclado = KeyboardType.Password
                        )
                        CampoTexto(
                            valor = estado.confirmarClave,
                            onValorChange = usuarioViewModel::onRecuperarConfirmarChange,
                            etiqueta = "Repite la nueva contraseña",
                            icono = Icons.Filled.LockReset,
                            error = estado.errores.confirmarClave,
                            esClave = true,
                            teclado = KeyboardType.Password
                        )
                    }
                }

                AnimatedVisibility(visible = estado.errores.general != null) {
                    Text(text = estado.errores.general ?: "", color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        if (!estado.codigoEnviado) {
                            usuarioViewModel.enviarCodigo()
                        } else {
                            usuarioViewModel.restablecerClave {
                                Toast.makeText(context, "Contraseña cambiada. Ya puedes ingresar.", Toast.LENGTH_LONG).show()
                                mainViewModel.navigateBack()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(if (estado.codigoEnviado) "Cambiar contraseña" else "Enviar código")
                }
                if (estado.codigoEnviado) {
                    TextButton(onClick = { usuarioViewModel.enviarCodigo() }) {
                        Text("Enviar otro código")
                    }
                }
            }
        }
    }
}
