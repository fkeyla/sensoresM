package com.example.sensores

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import cn.pedant.SweetAlert.SweetAlertDialog

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val welcomeTextView = findViewById<TextView>(R.id.welcomeTextView)
        val manageUsersButton = findViewById<LinearLayout>(R.id.manageUsersButton)
        val manageUsersCard = findViewById<LinearLayout>(R.id.manageUsersCard)
        val manageSensoresButton = findViewById<LinearLayout>(R.id.manageSensoresButton)
        val historialAccesosButton = findViewById<LinearLayout>(R.id.historialAccesosButton)
        val datosUsuarioButton = findViewById<LinearLayout>(R.id.datosUsuarioButton)
        val abrirBarreraButton = findViewById<LinearLayout>(R.id.abrirBarreraButton)
        val abrirBarreraCard = findViewById<LinearLayout>(R.id.abrirBarreraCard)
        val tituloBarrera = findViewById<TextView>(R.id.tituloBarrera)
        val logoutButton = findViewById<LinearLayout>(R.id.logoutButton)

        // Datos desde SharedPreferences (respaldo) o Intent
        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        
        val rol = intent.getStringExtra("rol") ?: prefs.getString("rol", "OPERADOR") ?: "OPERADOR"
        val idDepartamento = if (intent.hasExtra("id_departamento")) {
            intent.getIntExtra("id_departamento", 1)
        } else {
            prefs.getInt("id_departamento", 1)
        }
        val nombre = intent.getStringExtra("nombre") ?: prefs.getString("nombre", "") ?: ""
        val email = intent.getStringExtra("email") ?: prefs.getString("email", "") ?: ""
        val estado = intent.getStringExtra("estado") ?: prefs.getString("estado", "") ?: ""
        val idUsuario = if (intent.hasExtra("id_usuario")) {
            intent.getIntExtra("id_usuario", -1)
        } else {
            prefs.getInt("id_usuario", -1)
        }

        welcomeTextView.text = "Bienvenido, $nombre"

        // ===== Gestión de usuarios: SOLO ADMIN =====
        if (rol == "ADMINISTRADOR") {
            manageUsersCard.visibility = View.VISIBLE
            manageUsersButton.setOnClickListener {
                startActivity(Intent(this, ManageUsersActivity::class.java))
            }
        } else {
            manageUsersCard.visibility = View.GONE
        }

        // ===== Control de barrera: ADMIN y OPERADOR =====
        if (idUsuario != -1 && estado == "ACTIVO") {
            tituloBarrera.visibility = View.VISIBLE
            abrirBarreraCard.visibility = View.VISIBLE

            abrirBarreraButton.setOnClickListener {
                controlarBarrera("ABRIR", idDepartamento, idUsuario)
            }
        } else {
            // por si el usuario está INACTIVO o algo raro
            tituloBarrera.visibility = View.GONE
            abrirBarreraCard.visibility = View.GONE
        }

        // ===== Botones comunes a ambos roles =====

        manageSensoresButton.setOnClickListener {
            val intent = Intent(this, ManageSensoresActivity::class.java)
            intent.putExtra("admin_id", idUsuario)
            intent.putExtra("rol", rol)
            startActivity(intent)
        }

        historialAccesosButton.setOnClickListener {
            val intent = Intent(this, HistorialAccesosActivity::class.java)
            intent.putExtra("id_departamento", idDepartamento.toString())
            startActivity(intent)
        }

        datosUsuarioButton.setOnClickListener {
            val intent = Intent(this, DatosUsuarioActivity::class.java)
            intent.putExtra("nombre", nombre)
            intent.putExtra("email", email)
            intent.putExtra("rol", rol)
            intent.putExtra("estado", estado)
            intent.putExtra("id_usuario", idUsuario)
            startActivity(intent)
        }

        // ===== Cerrar sesión con confirmación SweetAlert =====
        logoutButton.setOnClickListener {
            SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                .setTitleText("Cerrar sesión")
                .setContentText("¿Seguro que quieres cerrar la sesión actual?")
                .setCancelText("Cancelar")
                .setConfirmText("Sí, salir")
                .setConfirmClickListener { dialog ->
                    // Limpiar la sesión (los datos los guardaste en "usuario")
                    val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
                    prefs.edit().clear().apply()

                    dialog.dismissWithAnimation()

                    val intent = Intent(this, LoginActivity::class.java)
                    intent.flags =
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                }
                .setCancelClickListener { dialog ->
                    dialog.dismissWithAnimation()
                }
                .show()
        }
    }

    // ============================================
    // SWEET ALERT HELPERS
    // ============================================

    private fun showError(message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText("Error")
            .setContentText(message)
            .setConfirmText("Entendido")
            .show()
    }

    private fun showSuccess(message: String) {
        SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
            .setTitleText("Barrera")
            .setContentText(message)
            .setConfirmText("OK")
            .show()
    }

    // ============================================
    // CONTROLAR BARRERA
    // ============================================

    private fun controlarBarrera(accion: String, idDepartamento: Int, idUsuario: Int) {
        val client = okhttp3.OkHttpClient()
        val formBody = okhttp3.FormBody.Builder()
            .add("accion", accion)
            .add("id_departamento", idDepartamento.toString())
            .add("id_usuario", idUsuario.toString())
            .build()

        val request = okhttp3.Request.Builder()
            .url("http://34.228.133.35/api/control_barrera.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                runOnUiThread { showError("No se pudo conectar con el servidor.") }
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                val responseData = response.body?.string()
                runOnUiThread {
                    if (!response.isSuccessful || responseData == null) {
                        showError("Error en la comunicación con el servidor.")
                        return@runOnUiThread
                    }

                    try {
                        val json = org.json.JSONObject(responseData)
                        if (json.getBoolean("success")) {
                            showSuccess(json.optString("message", "Acción realizada correctamente."))
                        } else {
                            showError(json.optString("message", "Error al controlar la barrera."))
                        }
                    } catch (e: Exception) {
                        showError("No se pudo procesar la respuesta del servidor.")
                    }
                }
            }
        })
    }
}
