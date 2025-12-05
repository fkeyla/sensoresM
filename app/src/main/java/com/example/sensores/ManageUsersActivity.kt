package com.example.sensores

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import android.util.Patterns
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import cn.pedant.SweetAlert.SweetAlertDialog   // 👈 IMPORTANTE

class ManageUsersActivity : AppCompatActivity() {

    private lateinit var usersListView: ListView
    private lateinit var addUserButton: LinearLayout
    private lateinit var refreshUsersButton: LinearLayout
    private lateinit var userCountText: TextView
    private lateinit var emptyStateLayout: LinearLayout

    private val usersList = ArrayList<JSONObject>()
    private val client = OkHttpClient()
    private var adminId: String = ""
    private var usuariosJsonArray: JSONArray = JSONArray()
    private var rol: String = "OPERADOR"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_users)

        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        adminId = prefs.getInt("id_usuario", -1).toString()
        rol = prefs.getString("rol", "OPERADOR") ?: "OPERADOR"

        usersListView = findViewById(R.id.usersListView)
        addUserButton = findViewById(R.id.addUserButton)
        refreshUsersButton = findViewById(R.id.refreshUsersButton)
        userCountText = findViewById(R.id.userCountText)
        emptyStateLayout = findViewById(R.id.emptyStateLayout)

        // Solo ADMIN puede gestionar usuarios
        if (rol != "ADMINISTRADOR") {
            addUserButton.visibility = View.GONE
            Toast.makeText(this, "No autorizado", Toast.LENGTH_SHORT).show()
        } else {
            addUserButton.visibility = View.VISIBLE
            addUserButton.setOnClickListener {
                showAddUserDialog()
            }
        }

        refreshUsersButton.setOnClickListener {
            getUsers()
        }

        getUsers()

        usersListView.setOnItemClickListener { _, _, position, _ ->
            val user = usuariosJsonArray.getJSONObject(position)
            showEditUserDialog(user)
        }
    }

    // -------- SweetAlerts --------

    private fun showAlert(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("OK")
            .show()
    }

    private fun showSuccessAlert(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.SUCCESS_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("Aceptar")
            .show()
    }

    // -----------------------------

    // validación de contraseña fuerte
    private fun esPasswordValida(password: String): Boolean {
        // Min 8, 1 minúscula, 1 mayúscula, 1 número y 1 caracter especial
        val passwordPattern =
            Regex("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$")
        return passwordPattern.matches(password)
    }

    private fun showAddUserDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_user, null)
        val nombreEditText = dialogView.findViewById<EditText>(R.id.nombreEditText)
        val emailEditText = dialogView.findViewById<EditText>(R.id.emailEditText)
        val passwordEditText = dialogView.findViewById<EditText>(R.id.passwordEditText)
        val togglePasswordButton = dialogView.findViewById<ImageButton>(R.id.togglePasswordButton)
        val rolSpinner = dialogView.findViewById<Spinner>(R.id.rolSpinner)
        val departamentoSpinner = dialogView.findViewById<Spinner>(R.id.departamentoSpinner)
        val saveButton = dialogView.findViewById<Button>(R.id.saveButton)
        val cancelButton = dialogView.findViewById<Button>(R.id.cancelButton)

        // Toggle para mostrar/ocultar contraseña
        var isPasswordVisible = false
        togglePasswordButton.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                passwordEditText.inputType = android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                togglePasswordButton.setImageResource(R.drawable.ic_eye)
            } else {
                passwordEditText.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                togglePasswordButton.setImageResource(R.drawable.ic_eye_off)
            }
            passwordEditText.setSelection(passwordEditText.text.length)
        }

        val roles = arrayOf("ADMINISTRADOR", "OPERADOR")
        rolSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, roles)

        // Tomamos el departamento del admin logueado
        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        val idDepartamentoAdmin = prefs.getInt("id_departamento", -1)

        // Cargamos departamentos pero filtramos SOLO el del admin
        cargarDepartamentos { nombres, ids ->
            val nombresFiltrados = mutableListOf<String>()
            val idsFiltrados = mutableListOf<Int>()

            for (i in ids.indices) {
                if (ids[i] == idDepartamentoAdmin) {
                    nombresFiltrados.add(nombres[i])
                    idsFiltrados.add(ids[i])
                }
            }

            departamentoSpinner.adapter =
                ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, nombresFiltrados)
            departamentoSpinner.tag = idsFiltrados

            // No dejamos que cambie el depto (solo el suyo)
            departamentoSpinner.isEnabled = false
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        saveButton.setOnClickListener {
            val nombre = nombreEditText.text?.toString()?.trim() ?: ""
            val email = emailEditText.text?.toString()?.trim() ?: ""
            val password = passwordEditText.text?.toString()?.trim() ?: ""
            val rolSeleccionado = rolSpinner.selectedItem.toString()

            val deptoIds = departamentoSpinner.tag as? List<Int> ?: emptyList()
            val idDepartamento = if (deptoIds.isNotEmpty())
                deptoIds[departamentoSpinner.selectedItemPosition]
            else
                -1

            // ✅ Validaciones
            if (nombre.isBlank()) {
                nombreEditText.error = "Ingresa el nombre"
                showAlert("Falta información", "Debes ingresar el nombre del usuario.")
                return@setOnClickListener
            }

            if (email.isBlank()) {
                emailEditText.error = "Ingresa el correo"
                showAlert("Falta información", "Debes ingresar el correo electrónico.")
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                emailEditText.error = "Correo inválido"
                showAlert("Correo inválido", "El correo ingresado no parece válido.")
                return@setOnClickListener
            }

            if (password.isBlank()) {
                passwordEditText.error = "Ingresa la contraseña"
                showAlert("Falta información", "Debes ingresar una contraseña.")
                return@setOnClickListener
            }

            if (!esPasswordValida(password)) {
                passwordEditText.error = "Contraseña insegura"
                showAlert(
                    "Contraseña inválida",
                    "La contraseña debe tener al menos 8 caracteres, una mayúscula, una minúscula, un número y un caracter especial."
                )
                return@setOnClickListener
            }

            if (idDepartamento == -1) {
                showAlert(
                    "Departamento inválido",
                    "No se pudo obtener el departamento del administrador."
                )
                return@setOnClickListener
            }

            val adminIdInt = prefs.getInt("id_usuario", -1)
            if (adminIdInt == -1) {
                showAlert(
                    "Sesión inválida",
                    "No se pudo obtener el administrador actual. Vuelve a iniciar sesión."
                )
                return@setOnClickListener
            }

            registrarUsuario(adminIdInt, nombre, email, password, rolSeleccionado, idDepartamento)
            dialog.dismiss()
        }

        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun registrarUsuario(
        adminId: Int,
        nombre: String,
        email: String,
        password: String,
        rol: String,
        idDepartamento: Int
    ) {
        val formBody = FormBody.Builder()
            .add("admin_id", adminId.toString())
            .add("nombre", nombre)
            .add("email", email)
            .add("password", password)
            .add("rol", rol)
            .add("id_departamento", idDepartamento.toString())
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/register.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showAlert("Error de conexión", "No se pudo registrar el usuario.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val json = JSONObject(response.body?.string() ?: "")
                runOnUiThread {
                    if (json.optBoolean("success")) {
                        showSuccessAlert("Usuario registrado", "El usuario se ha registrado correctamente.")
                        getUsers()
                    } else {
                        showAlert(
                            "No se pudo registrar",
                            json.optString("message", "Error al registrar el usuario")
                        )
                    }
                }
            }
        })
    }

    private fun getUsers() {
        val formBody = FormBody.Builder()
            .add("admin_id", adminId)
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/get_users.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showAlert("Error de conexión", "No se pudieron obtener los usuarios.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseData = response.body?.string()
                runOnUiThread {
                    if (response.isSuccessful && responseData != null) {
                        val json = JSONObject(responseData)
                        if (json.optBoolean("success")) {
                            val usuarios = json.getJSONArray("usuarios")
                            usuariosJsonArray = usuarios
                            usersList.clear()

                            if (usuarios.length() == 0) {
                                emptyStateLayout.visibility = View.VISIBLE
                                usersListView.visibility = View.GONE
                                userCountText.text = "Total de usuarios: 0"
                            } else {
                                emptyStateLayout.visibility = View.GONE
                                usersListView.visibility = View.VISIBLE

                                for (i in 0 until usuarios.length()) {
                                    usersList.add(usuarios.getJSONObject(i))
                                }

                                val adapter = UserAdapter(
                                    this@ManageUsersActivity,
                                    usersList
                                )
                                usersListView.adapter = adapter

                                userCountText.text = "Total de usuarios: ${usuarios.length()}"
                            }
                        } else {
                            showAlert(
                                "No autorizado",
                                json.optString("message", "No autorizado para ver usuarios.")
                            )
                            emptyStateLayout.visibility = View.VISIBLE
                            usersListView.visibility = View.GONE
                        }
                    } else {
                        showAlert("Error en el servidor", "Ocurrió un problema al obtener los usuarios.")
                    }
                }
            }
        })
    }

    private fun showEditUserDialog(user: JSONObject) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_edit_user, null)
        val nombreEditText = dialogView.findViewById<EditText>(R.id.nombreEditText)
        val emailEditText = dialogView.findViewById<EditText>(R.id.emailEditText)
        val rolSpinner = dialogView.findViewById<Spinner>(R.id.rolSpinner)
        val estadoSpinner = dialogView.findViewById<Spinner>(R.id.estadoSpinner)
        val deleteUserButton = dialogView.findViewById<Button>(R.id.deleteUserButton)
        val saveButton = dialogView.findViewById<Button>(R.id.saveButton)
        val cancelButton = dialogView.findViewById<Button>(R.id.cancelButton)

        nombreEditText.setText(user.getString("nombre"))
        emailEditText.setText(user.getString("email"))

        val roles = arrayOf("ADMINISTRADOR", "OPERADOR")
        rolSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, roles)
        rolSpinner.setSelection(roles.indexOf(user.getString("rol")))

        val estados = arrayOf("ACTIVO", "INACTIVO", "BLOQUEADO")
        estadoSpinner.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, estados)
        estadoSpinner.setSelection(estados.indexOf(user.getString("estado")))

        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        val adminIdInt = prefs.getInt("id_usuario", -1)
        val esMismoUsuario = user.getInt("id_usuario") == adminIdInt

        // Si es el mismo admin logueado → no puede bloquearse ni borrarse
        if (esMismoUsuario) {
            deleteUserButton.visibility = View.GONE
            estadoSpinner.isEnabled = false
            rolSpinner.isEnabled = false
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        saveButton.setOnClickListener {
            val nombre = nombreEditText.text?.toString()?.trim() ?: ""
            val email = emailEditText.text?.toString()?.trim() ?: ""
            val rolSeleccionado = rolSpinner.selectedItem.toString()
            val estado = estadoSpinner.selectedItem.toString()

            if (nombre.isBlank()) {
                nombreEditText.error = "Ingresa el nombre"
                showAlert("Falta información", "Debes ingresar el nombre del usuario.")
                return@setOnClickListener
            }

            if (email.isBlank()) {
                emailEditText.error = "Ingresa el correo"
                showAlert("Falta información", "Debes ingresar el correo electrónico.")
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                emailEditText.error = "Correo inválido"
                showAlert("Correo inválido", "El correo ingresado no parece válido.")
                return@setOnClickListener
            }

            // Si es el mismo admin: por seguridad, solo permitimos cambiar nombre/email
            val rolFinal = if (esMismoUsuario) user.getString("rol") else rolSeleccionado
            val estadoFinal = if (esMismoUsuario) user.getString("estado") else estado

            if (esMismoUsuario && (rolSeleccionado != rolFinal || estado != estadoFinal)) {
                showAlert(
                    "Acción no permitida",
                    "No puedes cambiar tu propio rol ni estado desde la app."
                )
            }

            updateUser(user.getInt("id_usuario"), nombre, email, rolFinal, estadoFinal)
            dialog.dismiss()
        }

        deleteUserButton.setOnClickListener {
            if (esMismoUsuario) {
                showAlert(
                    "Acción no permitida",
                    "No puedes eliminar tu propio usuario desde la app."
                )
                return@setOnClickListener
            }

            val adminIdInt = adminId.toIntOrNull() ?: -1
            if (adminIdInt <= 0) {
                showAlert("Error", "Sesión inválida. Vuelve a iniciar sesión.")
                return@setOnClickListener
            }

            SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                .setTitleText("Eliminar usuario")
                .setContentText("¿Seguro que deseas eliminar a ${user.optString("nombre", "este usuario")}?")
                .setConfirmText("Eliminar")
                .setCancelText("Cancelar")
                .setConfirmClickListener { d ->
                    d.dismissWithAnimation()
                    eliminarUsuario(adminIdInt, user.optInt("id_usuario", -1))
                    dialog.dismiss()
                }
                .setCancelClickListener { d -> d.dismissWithAnimation() }
                .show()
        }

        dialog.show()
    }

    private fun updateUser(idUsuario: Int, nombre: String, email: String, rol: String, estado: String) {
        val formBody = FormBody.Builder()
            .add("admin_id", adminId)
            .add("id_usuario", idUsuario.toString())
            .add("nombre", nombre)
            .add("email", email)
            .add("rol", rol)
            .add("estado", estado)
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/update_user.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showAlert("Error de conexión", "No se pudo actualizar el usuario.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseData = response.body?.string()
                runOnUiThread {
                    if (response.isSuccessful && responseData != null) {
                        val json = JSONObject(responseData)
                        if (json.optBoolean("success")) {
                            showSuccessAlert("Usuario actualizado", "Los datos del usuario se actualizaron correctamente.")
                            getUsers()
                        } else {
                            showAlert(
                                "No se pudo actualizar",
                                json.optString("message", "Error al actualizar usuario")
                            )
                        }
                    } else {
                        showAlert("Error en el servidor", "Ocurrió un problema al actualizar el usuario.")
                    }
                }
            }
        })
    }

    private fun eliminarUsuario(adminId: Int, idUsuario: Int) {
        val formBody = FormBody.Builder()
            .add("admin_id", adminId.toString())
            .add("id_usuario", idUsuario.toString())
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/delete_user.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showAlert("Error de conexión", "No se pudo desactivar/eliminar el usuario.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                runOnUiThread {
                    try {
                        if (body.isBlank() || !body.trimStart().startsWith("{")) {
                            showAlert("Error del servidor", "Respuesta inválida del servidor.")
                            return@runOnUiThread
                        }
                        
                        val json = JSONObject(body)
                        if (json.optBoolean("success")) {
                            val mensaje = json.optString("message", "Operación completada")
                            // Determinar título según si fue eliminado o desactivado
                            val titulo = if (mensaje.contains("desactivado", ignoreCase = true)) {
                                "Usuario desactivado"
                            } else {
                                "Usuario eliminado"
                            }
                            showSuccessAlert(titulo, mensaje)
                            getUsers()
                        } else {
                            showAlert(
                                "Error",
                                json.optString("message", "Error al procesar usuario")
                            )
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        showAlert("Error", "Error al procesar la respuesta: ${e.message}")
                    }
                }
            }
        })
    }

    private fun cargarDepartamentos(callback: (List<String>, List<Int>) -> Unit) {
        val request = Request.Builder()
            .url("http://34.228.133.35/api/get_departamentos.php")
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showAlert("Error", "No se pudieron cargar los departamentos.")
                    callback(emptyList(), emptyList())
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val json = JSONObject(response.body?.string() ?: "")
                if (json.has("departamentos")) {
                    val departamentos = json.getJSONArray("departamentos")
                    val nombres = mutableListOf<String>()
                    val ids = mutableListOf<Int>()
                    for (i in 0 until departamentos.length()) {
                        val d = departamentos.getJSONObject(i)
                        nombres.add("${d.getString("numero")} - ${d.getString("torre")}")
                        ids.add(d.getInt("id_departamento"))
                    }
                    runOnUiThread { callback(nombres, ids) }
                } else {
                    runOnUiThread { callback(emptyList(), emptyList()) }
                }
            }
        })
    }
}
