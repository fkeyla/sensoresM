package com.example.sensores

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.widget.EditText
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import cn.pedant.SweetAlert.SweetAlertDialog   // 👈 IMPORTANTE

class LoginActivity : AppCompatActivity() {

    private lateinit var emailEditText: EditText
    private lateinit var passwordEditText: EditText
    private lateinit var loginButton: Button
    private lateinit var forgotPasswordText: TextView
    private lateinit var togglePasswordVisibility: ImageView
    private var isPasswordVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        emailEditText = findViewById(R.id.emailEditText)
        passwordEditText = findViewById(R.id.passwordEditText)
        loginButton = findViewById(R.id.loginButton)
        forgotPasswordText = findViewById(R.id.forgotPasswordText)
        togglePasswordVisibility = findViewById(R.id.togglePasswordVisibility)

        // Toggle para mostrar/ocultar contraseña
        togglePasswordVisibility.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                passwordEditText.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                togglePasswordVisibility.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            } else {
                passwordEditText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                togglePasswordVisibility.setImageResource(android.R.drawable.ic_menu_view)
            }
            // Mantener el cursor al final
            passwordEditText.setSelection(passwordEditText.text.length)
        }

        loginButton.setOnClickListener {
            val email = emailEditText.text.toString().trim()
            val password = passwordEditText.text.toString().trim()

            // Validaciones
            if (email.isBlank()) {
                emailEditText.error = "Ingresa tu correo"
                showWarning("Falta información", "Debes ingresar tu correo.")
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                emailEditText.error = "Correo no válido"
                showWarning("Correo inválido", "Revisa el formato del correo.")
                return@setOnClickListener
            }

            if (password.isBlank()) {
                passwordEditText.error = "Ingresa tu contraseña"
                showWarning("Falta información", "Debes ingresar tu contraseña.")
                return@setOnClickListener
            }

            loginUser(email, password)
        }

        forgotPasswordText.setOnClickListener {
            mostrarDialogRecuperarPassword()
        }
    }

    // ============================
    // SWEET ALERT HELPERS
    // ============================

    private fun showError(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("Entendido")
            .show()
    }

    private fun showWarning(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("OK")
            .show()
    }

    private fun showSuccess(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("Continuar")
            .show()
    }

    // ============================
    // LOGIN
    // ============================

    private fun loginUser(email: String, password: String) {
        val client = OkHttpClient()
        val formBody = FormBody.Builder()
            .add("email", email)
            .add("password", password)
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/login.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showError("Error de conexión", "No se pudo conectar con el servidor.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseData = response.body?.string()

                runOnUiThread {
                    if (!response.isSuccessful || responseData == null) {
                        showError("Error de servidor", "No se pudo procesar tu solicitud.")
                        return@runOnUiThread
                    }

                    try {
                        val json = JSONObject(responseData)

                        if (json.optBoolean("success")) {
                            val rol = json.getString("rol")
                            val idUsuario = json.getInt("id_usuario")
                            val idDepartamento = json.getInt("id_departamento")
                            val nombre = json.getString("nombre")
                            val emailResp = json.getString("email")
                            val estado = json.getString("estado")

                            if (estado != "ACTIVO") {
                                showWarning(
                                    "Acceso restringido",
                                    "Tu cuenta está $estado. No puedes iniciar sesión."
                                )
                                return@runOnUiThread
                            }

                            // Guardar sesión en SharedPreferences
                            val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
                            prefs.edit()
                                .putInt("id_usuario", idUsuario)
                                .putInt("id_departamento", idDepartamento)
                                .putString("rol", rol)
                                .putString("nombre", nombre)
                                .putString("email", emailResp)
                                .putString("estado", estado)
                                .apply()

                            // 👇 SIN SweetAlert de éxito, vamos directo al MainActivity
                            val intent = Intent(this@LoginActivity, MainActivity::class.java)
                            intent.putExtra("rol", rol)
                            intent.putExtra("id_usuario", idUsuario)
                            intent.putExtra("id_departamento", idDepartamento)
                            intent.putExtra("nombre", nombre)
                            intent.putExtra("email", emailResp)
                            intent.putExtra("estado", estado)
                            startActivity(intent)
                            finish()

                        } else {
                            val msg = json.optString("message", "Credenciales incorrectas")
                            showError("Inicio incorrecto", msg)
                        }

                    } catch (e: Exception) {
                        showError("Error", "Respuesta inválida del servidor.")
                    }
                }
            }
        })
    }

    // ============================
    // RECUPERAR CONTRASEÑA
    // ============================

    private fun mostrarDialogRecuperarPassword() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_recuperar_password, null)
        val emailEditText = dialogView.findViewById<EditText>(R.id.emailRecuperarEditText)
        val enviarButton = dialogView.findViewById<Button>(R.id.enviarRecuperarButton)
        val cancelarButton = dialogView.findViewById<Button>(R.id.cancelarRecuperarButton)

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        cancelarButton.setOnClickListener {
            dialog.dismiss()
        }

        enviarButton.setOnClickListener {
            val email = emailEditText.text.toString().trim()

            if (email.isBlank()) {
                showWarning("Falta información", "Debes ingresar tu correo.")
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                showWarning("Correo inválido", "Formato de correo incorrecto.")
                return@setOnClickListener
            }

            enviarSolicitudRecuperarPassword(email)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun enviarSolicitudRecuperarPassword(email: String) {
        val client = OkHttpClient()

        val formBody = FormBody.Builder()
            .add("email", email)
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/forgot_password.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread { showError("Error de conexión", "No se pudo contactar al servidor.") }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseData = response.body?.string()

                runOnUiThread {
                    if (!response.isSuccessful || responseData == null) {
                        showError("Error de servidor", "No se pudo procesar la solicitud.")
                        return@runOnUiThread
                    }

                    try {
                        val json = JSONObject(responseData)

                        if (json.optBoolean("success")) {
                            showSuccess(
                                "Correo enviado",
                                json.optString(
                                    "message",
                                    "Revisa tu correo para una nueva contraseña."
                                )
                            )
                        } else {
                            showError(
                                "No se pudo enviar",
                                json.optString("message", "Error al procesar la solicitud.")
                            )
                        }

                    } catch (e: Exception) {
                        showError("Error", "Respuesta inválida del servidor.")
                    }
                }
            }
        })
    }
}
