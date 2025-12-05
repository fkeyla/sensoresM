package com.example.sensores

import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import androidx.appcompat.app.AlertDialog
import cn.pedant.SweetAlert.SweetAlertDialog

class DatosUsuarioActivity : AppCompatActivity() {

    private val client = OkHttpClient()
    private var idUsuario: Int = -1
    private var emailUsuario: String = "---"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_datos_usuario)

        val textViewNombre = findViewById<TextView>(R.id.textViewNombre)
        val textViewEmail = findViewById<TextView>(R.id.textViewEmail)
        val textViewRol = findViewById<TextView>(R.id.textViewRol)
        val textViewEstado = findViewById<TextView>(R.id.textViewEstado)
        val changePasswordButton = findViewById<Button>(R.id.changePasswordButton)

        // Leer de SharedPreferences como respaldo
        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)

        // Datos que llegan desde el MainActivity o SharedPreferences
        val nombre = intent.getStringExtra("nombre") 
            ?: prefs.getString("nombre", "---") 
            ?: "---"
        emailUsuario = intent.getStringExtra("email") 
            ?: prefs.getString("email", "---") 
            ?: "---"
        val rol = intent.getStringExtra("rol") 
            ?: prefs.getString("rol", "---") 
            ?: "---"
        val estado = intent.getStringExtra("estado") 
            ?: prefs.getString("estado", "---") 
            ?: "---"
        idUsuario = if (intent.hasExtra("id_usuario")) {
            intent.getIntExtra("id_usuario", -1)
        } else {
            prefs.getInt("id_usuario", -1)
        }

        textViewNombre.text = nombre
        textViewEmail.text = emailUsuario
        textViewRol.text = rol
        textViewEstado.text = estado

        if (idUsuario == -1) {
            showErrorAlert(
                "Error de sesión",
                "No se pudo obtener el ID de usuario. Por favor, vuelve a iniciar sesión."
            )
        }

        changePasswordButton.setOnClickListener {
            if (idUsuario == -1) {
                showErrorAlert(
                    "Error",
                    "No es posible cambiar la contraseña sin un ID de usuario válido."
                )
            } else {
                mostrarDialogoCambiarPass()
            }
        }
    }

    // ===================== SWEET ALERT HELPERS =====================

    private fun showErrorAlert(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("Entendido")
            .show()
    }

    private fun showSuccessAlert(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("Aceptar")
            .show()
    }

    private fun showWarningAlert(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("OK")
            .show()
    }

    // ===============================================================

    private fun mostrarDialogoCambiarPass() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_cambiar_password, null)

        val actualEditText = dialogView.findViewById<EditText>(R.id.passwordActualEditText)
        val nuevaEditText = dialogView.findViewById<EditText>(R.id.passwordNuevaEditText)
        val confirmarEditText = dialogView.findViewById<EditText>(R.id.passwordConfirmarEditText)
        val cancelButton = dialogView.findViewById<Button>(R.id.cancelButton)
        val saveButton = dialogView.findViewById<Button>(R.id.savePasswordButton)

        // Ojitos para mostrar/ocultar contraseñas
        val toggleActual = dialogView.findViewById<ImageView>(R.id.toggleActualPassword)
        val toggleNueva = dialogView.findViewById<ImageView>(R.id.toggleNuevaPassword)
        val toggleConfirmar = dialogView.findViewById<ImageView>(R.id.toggleConfirmarPassword)

        var isActualVisible = false
        var isNuevaVisible = false
        var isConfirmarVisible = false

        toggleActual.setOnClickListener {
            isActualVisible = !isActualVisible
            if (isActualVisible) {
                actualEditText.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                toggleActual.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            } else {
                actualEditText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                toggleActual.setImageResource(android.R.drawable.ic_menu_view)
            }
            actualEditText.setSelection(actualEditText.text.length)
        }

        toggleNueva.setOnClickListener {
            isNuevaVisible = !isNuevaVisible
            if (isNuevaVisible) {
                nuevaEditText.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                toggleNueva.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            } else {
                nuevaEditText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                toggleNueva.setImageResource(android.R.drawable.ic_menu_view)
            }
            nuevaEditText.setSelection(nuevaEditText.text.length)
        }

        toggleConfirmar.setOnClickListener {
            isConfirmarVisible = !isConfirmarVisible
            if (isConfirmarVisible) {
                confirmarEditText.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                toggleConfirmar.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            } else {
                confirmarEditText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                toggleConfirmar.setImageResource(android.R.drawable.ic_menu_view)
            }
            confirmarEditText.setSelection(confirmarEditText.text.length)
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        saveButton.setOnClickListener {
            val actual = actualEditText.text?.toString()?.trim() ?: ""
            val nueva = nuevaEditText.text?.toString()?.trim() ?: ""
            val confirmar = confirmarEditText.text?.toString()?.trim() ?: ""

            if (actual.isEmpty()) {
                actualEditText.error = "Ingresa tu contraseña actual"
                showWarningAlert(
                    "Campo requerido",
                    "Debes ingresar tu contraseña actual para continuar."
                )
                return@setOnClickListener
            }

            if (nueva.isEmpty()) {
                nuevaEditText.error = "Ingresa la nueva contraseña"
                showWarningAlert(
                    "Campo requerido",
                    "Debes ingresar una nueva contraseña."
                )
                return@setOnClickListener
            }

            if (confirmar.isEmpty()) {
                confirmarEditText.error = "Confirma la nueva contraseña"
                showWarningAlert(
                    "Campo requerido",
                    "Debes confirmar la nueva contraseña."
                )
                return@setOnClickListener
            }

            if (nueva.length < 6) {
                nuevaEditText.error = "Mínimo 6 caracteres"
                showWarningAlert(
                    "Contraseña muy corta",
                    "La nueva contraseña debe tener al menos 6 caracteres."
                )
                return@setOnClickListener
            }

            if (nueva != confirmar) {
                confirmarEditText.error = "Las contraseñas no coinciden"
                showWarningAlert(
                    "Error de confirmación",
                    "Las contraseñas nuevas no coinciden. Por favor verifica."
                )
                return@setOnClickListener
            }

            if (actual == nueva) {
                nuevaEditText.error = "Debe ser diferente a la actual"
                showWarningAlert(
                    "Contraseña repetida",
                    "La nueva contraseña debe ser diferente a la actual."
                )
                return@setOnClickListener
            }

            // Contraseña débil → SweetAlert de confirmación
            if (!esPasswordSegura(nueva)) {
                nuevaEditText.error = "Contraseña poco segura"

                val weakDialog = SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                    .setTitleText("⚠️ Contraseña débil")
                    .setContentText(
                        "Tu contraseña es débil. Para mayor seguridad, incluye:\n\n" +
                                "• Al menos una mayúscula\n" +
                                "• Al menos un número\n" +
                                "• Al menos un carácter especial (!@#\$%^&*)\n\n" +
                                "¿Deseas continuar de todas formas?"
                    )
                    .setConfirmText("Continuar")
                    .setCancelText("Mejorar contraseña")

                weakDialog.setConfirmClickListener { d ->
                    d.dismissWithAnimation()
                    cambiarPassword(actual, nueva)
                    dialog.dismiss()
                }

                weakDialog.setCancelClickListener { d ->
                    d.dismissWithAnimation()
                    // no cierra el dialog principal, para que pueda editar
                }

                weakDialog.show()
                return@setOnClickListener
            }

            // Todo OK
            cambiarPassword(actual, nueva)
            dialog.dismiss()
        }

        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    // 🔒 Contraseña segura
    private fun esPasswordSegura(password: String): Boolean {
        val tieneMayuscula = password.any { it.isUpperCase() }
        val tieneMinuscula = password.any { it.isLowerCase() }
        val tieneNumero = password.any { it.isDigit() }
        val tieneEspecial = password.any { !it.isLetterOrDigit() }

        return tieneMayuscula && tieneMinuscula && tieneNumero && tieneEspecial
    }

    private fun cambiarPassword(actual: String, nueva: String) {
        val loadingDialog = SweetAlertDialog(this, SweetAlertDialog.PROGRESS_TYPE)
        loadingDialog.titleText = "Cambiando contraseña"
        loadingDialog.contentText = "Por favor espera..."
        loadingDialog.setCancelable(false)
        loadingDialog.show()

        val formBody = FormBody.Builder()
            .add("id_usuario", idUsuario.toString())
            .add("email", emailUsuario)
            .add("password_actual", actual)
            .add("password_nueva", nueva)
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/cambiar_password.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    loadingDialog.dismissWithAnimation()
                    showErrorAlert(
                        "Error de conexión",
                        "No se pudo conectar con el servidor. Verifica tu conexión a internet."
                    )
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseData = response.body?.string()
                runOnUiThread {
                    loadingDialog.dismissWithAnimation()

                    android.util.Log.d("CAMBIAR_PASS", "HTTP: ${response.code}, body: $responseData")

                    if (!response.isSuccessful || responseData == null) {
                        showErrorAlert(
                            "Error del servidor",
                            "Ocurrió un problema al procesar tu solicitud. Código: ${response.code}"
                        )
                        return@runOnUiThread
                    }

                    try {
                        val json = JSONObject(responseData)
                        val success = json.optBoolean("success", false)
                        val msg = json.optString("message", "")

                        if (success) {
                            showSuccessAlert(
                                "✅ Contraseña actualizada",
                                msg.ifEmpty { "Tu contraseña ha sido cambiada exitosamente." }
                            )
                        } else {
                            showErrorAlert(
                                "No se pudo cambiar",
                                msg.ifEmpty { "Verifica que tu contraseña actual sea correcta." }
                            )
                        }

                    } catch (e: Exception) {
                        e.printStackTrace()
                        showErrorAlert(
                            "Error de respuesta",
                            "La respuesta del servidor no es válida."
                        )
                    }
                }
            }
        })
    }
}
