package com.example.sensores

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import cn.pedant.SweetAlert.SweetAlertDialog

class ManageSensoresActivity : AppCompatActivity() {

    private lateinit var sensoresListView: ListView
    private lateinit var addSensorButton: LinearLayout
    private lateinit var refreshButton: LinearLayout
    private lateinit var sensorCountText: TextView
    private lateinit var emptyStateLayout: LinearLayout

    private val sensoresList = ArrayList<JSONObject>()
    private val client = OkHttpClient()
    private var sensoresJsonArray: JSONArray = JSONArray()
    private var adminId: String = ""
    private var rol: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_sensores)

        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        adminId = prefs.getInt("id_usuario", -1).toString()
        rol = prefs.getString("rol", "OPERADOR") ?: "OPERADOR"

        sensoresListView = findViewById(R.id.sensoresListView)
        addSensorButton = findViewById(R.id.addSensorButton)
        refreshButton = findViewById(R.id.refreshButton)
        sensorCountText = findViewById(R.id.sensorCountText)
        emptyStateLayout = findViewById(R.id.emptyStateLayout)

        // Solo admin puede añadir o editar
        if (rol == "ADMINISTRADOR") {
            addSensorButton.visibility = View.VISIBLE

            sensoresListView.setOnItemClickListener { _, _, position, _ ->
                val sensor = sensoresJsonArray.getJSONObject(position)
                showEditSensorDialog(sensor)
            }
        } else {
            addSensorButton.visibility = View.GONE
        }

        addSensorButton.setOnClickListener { showAddSensorDialog() }
        refreshButton.setOnClickListener { getSensores() }

        getSensores()
    }

    // ========== SweetAlert helpers ==========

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

    private fun showConfirmDialog(
        title: String,
        message: String,
        onConfirm: () -> Unit
    ) {
        SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("Confirmar")
            .setCancelText("Cancelar")
            .setConfirmClickListener { dialog ->
                dialog.dismissWithAnimation()
                onConfirm()
            }
            .setCancelClickListener { dialog ->
                dialog.dismissWithAnimation()
            }
            .show()
    }

    // =======================================

    private fun showAddSensorDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_sensor, null)

        val codigoEditText = dialogView.findViewById<EditText>(R.id.codigoEditText)
        val tipoSpinner = dialogView.findViewById<Spinner>(R.id.tipoSensorSpinner)
        val estadoSpinner = dialogView.findViewById<Spinner>(R.id.estadoSpinner)
        val departamentoSpinner = dialogView.findViewById<Spinner>(R.id.departamentoSpinner)
        val usuarioSpinner = dialogView.findViewById<Spinner>(R.id.usuarioSpinner)
        val saveButton = dialogView.findViewById<Button>(R.id.saveButton)
        val cancelButton = dialogView.findViewById<Button>(R.id.cancelButton)

        // Tipos de sensor
        val tipos = arrayOf("TARJETA", "LLAVERO")
        tipoSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tipos)

        // Estados
        val estados = arrayOf("ACTIVO", "INACTIVO", "BLOQUEADO")
        estadoSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, estados)

        // Datos del admin logueado
        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        val adminIdInt = prefs.getInt("id_usuario", -1)
        val idDepartamentoAdmin = prefs.getInt("id_departamento", -1)

        // Cargar departamentos (solo el del admin)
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
            departamentoSpinner.isEnabled = false
        }

        // Cargar usuarios activos
        cargarUsuarios(adminIdInt) { nombres, ids ->
            if (nombres.isEmpty()) {
                showWarningAlert(
                    "Sin usuarios disponibles",
                    "No hay usuarios activos en tu departamento. Primero debes crear un usuario para asignarle el sensor."
                )
            }

            usuarioSpinner.adapter =
                ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, nombres)
            usuarioSpinner.tag = ids
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        saveButton.setOnClickListener {
            val codigo = codigoEditText.text.toString().trim().uppercase()
            val tipo = tipoSpinner.selectedItem?.toString() ?: ""
            val estado = estadoSpinner.selectedItem?.toString() ?: ""

            val deptoIds = departamentoSpinner.tag as? List<Int> ?: emptyList()
            val idDepartamento =
                if (deptoIds.isNotEmpty()) deptoIds[departamentoSpinner.selectedItemPosition] else -1

            val usuarioIds = usuarioSpinner.tag as? List<Int> ?: emptyList()
            val idUsuarioAsignado =
                if (usuarioIds.isNotEmpty()) usuarioIds[usuarioSpinner.selectedItemPosition] else -1

            // Validaciones
            if (codigo.isBlank()) {
                codigoEditText.error = "El código es requerido"
                showWarningAlert("Campo requerido", "Debes ingresar el código del sensor.")
                return@setOnClickListener
            }

            if (codigo.length < 4) {
                codigoEditText.error = "Mínimo 4 caracteres"
                showWarningAlert("Código muy corto", "El código del sensor debe tener al menos 4 caracteres.")
                return@setOnClickListener
            }

            // Formato hexadecimal
            if (!codigo.matches(Regex("^[0-9A-F]+$"))) {
                SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                    .setTitleText("Formato de código")
                    .setContentText(
                        "El código parece no ser hexadecimal válido.\n\n" +
                                "Normalmente los sensores RFID usan formato hexadecimal (0-9, A-F).\n\n" +
                                "Código ingresado: $codigo\n\n" +
                                "¿Deseas continuar de todas formas?"
                    )
                    .setConfirmText("Continuar")
                    .setCancelText("Corregir")
                    .setConfirmClickListener { d ->
                        d.dismissWithAnimation()
                        validarYGuardarSensor(
                            codigo, tipo, estado, idDepartamento,
                            idUsuarioAsignado, adminIdInt, dialog
                        )
                    }
                    .setCancelClickListener { d ->
                        d.dismissWithAnimation()
                    }
                    .show()
                return@setOnClickListener
            }

            // Validaciones finales y guardar
            validarYGuardarSensor(
                codigo, tipo, estado, idDepartamento,
                idUsuarioAsignado, adminIdInt, dialog
            )
        }

        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun validarYGuardarSensor(
        codigo: String,
        tipo: String,
        estado: String,
        idDepartamento: Int,
        idUsuarioAsignado: Int,
        adminId: Int,
        dialog: AlertDialog
    ) {
        if (idDepartamento == -1) {
            showErrorAlert(
                "Departamento inválido",
                "No se pudo obtener el departamento del administrador."
            )
            return
        }

        if (idUsuarioAsignado == -1) {
            showWarningAlert(
                "Usuario no seleccionado",
                "Debes seleccionar un usuario para asignarle el sensor."
            )
            return
        }

        if (adminId == -1) {
            showErrorAlert(
                "Sesión inválida",
                "No se pudo obtener el administrador actual. Vuelve a iniciar sesión."
            )
            return
        }

        registrarSensor(
            codigo = codigo,
            tipo = tipo,
            estado = estado,
            idDepartamento = idDepartamento,
            idUsuario = idUsuarioAsignado,
            adminId = adminId
        )
        dialog.dismiss()
    }

    private fun getSensores() {
        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        val idUsuario = prefs.getInt("id_usuario", -1)

        val formBody = FormBody.Builder()
            .add("id_usuario", idUsuario.toString())
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/get_sensores.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showErrorAlert(
                        "Error de conexión",
                        "No se pudieron obtener los sensores. Verifica tu conexión a internet."
                    )
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseData = response.body?.string()

                runOnUiThread {
                    if (response.isSuccessful && responseData != null) {
                        try {
                            val json = JSONObject(responseData)

                            if (json.optBoolean("success") && json.has("sensores")) {
                                val sensores = json.getJSONArray("sensores")
                                sensoresJsonArray = sensores

                                sensoresList.clear()

                                if (sensores.length() == 0) {
                                    emptyStateLayout.visibility = View.VISIBLE
                                    sensoresListView.visibility = View.GONE
                                    sensorCountText.text = "Total de sensores: 0"
                                } else {
                                    emptyStateLayout.visibility = View.GONE
                                    sensoresListView.visibility = View.VISIBLE

                                    sensoresList.clear()
                                    for (i in 0 until sensores.length()) {
                                        sensoresList.add(sensores.getJSONObject(i))
                                    }

                                    sensoresListView.adapter = SensorAdapter(
                                        this@ManageSensoresActivity,
                                        sensoresList
                                    )

                                    sensorCountText.text =
                                        "Total de sensores: ${sensores.length()}"
                                }

                            } else {
                                val msg = json.optString("message", "No se pudieron obtener sensores")
                                showWarningAlert("Sin datos", msg)
                                emptyStateLayout.visibility = View.VISIBLE
                                sensoresListView.visibility = View.GONE
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            showErrorAlert(
                                "Error de procesamiento",
                                "Error al procesar datos de sensores."
                            )
                        }
                    } else {
                        showErrorAlert("Error del servidor", "Código HTTP: ${response.code}")
                    }
                }
            }
        })
    }

    private fun showEditSensorDialog(sensor: JSONObject) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_edit_sensor, null)

        val sensorInfoText = dialogView.findViewById<TextView>(R.id.sensorInfoText)
        val estadoSpinner = dialogView.findViewById<Spinner>(R.id.estadoSpinner)
        val usuarioSpinner = dialogView.findViewById<Spinner>(R.id.usuarioSpinner)
        val deleteButton = dialogView.findViewById<Button>(R.id.deleteSensorButton)
        val saveButton = dialogView.findViewById<Button>(R.id.saveButton)
        val cancelButton = dialogView.findViewById<Button>(R.id.cancelButton)

        val idSensor = sensor.getInt("id_sensor")
        val codigoSensor = sensor.optString("codigo_sensor", "")
        val tipoSensor = sensor.optString("tipo", "")
        val usuarioActual = sensor.optString("nombre_usuario", "").ifBlank { "Sin asignar" }
        val idUsuarioActual = sensor.optInt("id_usuario", -1)

        sensorInfoText.text = "Sensor: $codigoSensor ($tipoSensor)"

        // Configurar spinner de estados
        val estados = arrayOf("ACTIVO", "INACTIVO", "PERDIDO", "BLOQUEADO")
        estadoSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, estados)

        val estadoActual = sensor.optString("estado", "ACTIVO").uppercase()
        var index = estados.indexOf(estadoActual)
        if (index < 0) index = 0
        estadoSpinner.setSelection(index)

        // Cargar usuarios para el spinner
        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        val adminIdInt = prefs.getInt("id_usuario", -1)

        cargarUsuarios(adminIdInt) { nombres, ids ->
            if (nombres.isEmpty()) {
                usuarioSpinner.adapter = ArrayAdapter(
                    this,
                    android.R.layout.simple_spinner_dropdown_item,
                    listOf(usuarioActual)
                )
                usuarioSpinner.tag = listOf(idUsuarioActual)
            } else {
                usuarioSpinner.adapter = ArrayAdapter(
                    this,
                    android.R.layout.simple_spinner_dropdown_item,
                    nombres
                )
                usuarioSpinner.tag = ids

                // Seleccionar el usuario actual
                val currentIndex = ids.indexOf(idUsuarioActual)
                if (currentIndex >= 0) {
                    usuarioSpinner.setSelection(currentIndex)
                }
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        saveButton.setOnClickListener {
            val nuevoEstado = estadoSpinner.selectedItem.toString()
            val usuarioIds = usuarioSpinner.tag as? List<Int> ?: emptyList()
            val nuevoIdUsuario = if (usuarioIds.isNotEmpty()) {
                usuarioIds[usuarioSpinner.selectedItemPosition]
            } else {
                idUsuarioActual
            }

            updateSensor(idSensor, nuevoEstado, nuevoIdUsuario)
            dialog.dismiss()
        }

        cancelButton.setOnClickListener {
            dialog.dismiss()
        }

        deleteButton.setOnClickListener {
            SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
                .setTitleText("Eliminar sensor")
                .setContentText(
                    "¿Estás seguro de que deseas eliminar el sensor $codigoSensor?\n\n" +
                    "⚠️ IMPORTANTE: También se eliminará todo el historial de accesos asociado a este sensor.\n\n" +
                    "Esta acción no se puede deshacer."
                )
                .setConfirmText("Eliminar")
                .setCancelText("Cancelar")
                .setConfirmButtonBackgroundColor(android.graphics.Color.parseColor("#DD3333"))
                .setConfirmClickListener { sweetDialog ->
                    sweetDialog.dismissWithAnimation()
                    deleteSensor(idSensor)
                    dialog.dismiss()
                }
                .setCancelClickListener { sweetDialog ->
                    sweetDialog.dismissWithAnimation()
                }
                .show()
        }

        dialog.show()
    }

    private fun updateSensor(idSensor: Int, estado: String, idUsuario: Int) {
        val formBody = FormBody.Builder()
            .add("id_sensor", idSensor.toString())
            .add("estado", estado)
            .add("id_usuario", idUsuario.toString())
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/update_sensor.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showErrorAlert("Error de conexión", "No se pudo actualizar el sensor.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""

                runOnUiThread {
                    if (!body.trimStart().startsWith("{")) {
                        showErrorAlert("Respuesta inválida", "El servidor no devolvió una respuesta válida.")
                        return@runOnUiThread
                    }

                    try {
                        val json = JSONObject(body)

                        if (json.optBoolean("success")) {
                            showSuccessAlert("Actualizado", "El sensor se actualizó correctamente.")
                            getSensores()
                        } else {
                            val msg = json.optString("message", "Error al actualizar")
                            showErrorAlert("No se pudo actualizar", msg)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        showErrorAlert("Error", "Error al procesar la respuesta del servidor.")
                    }
                }
            }
        })
    }

    private fun deleteSensor(idSensor: Int) {
        val formBody = FormBody.Builder()
            .add("id_sensor", idSensor.toString())
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/delete_sensor.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showErrorAlert("Error de conexión", "No se pudo eliminar el sensor.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""

                runOnUiThread {
                    if (body.isBlank()) {
                        showErrorAlert("Error", "El servidor no devolvió respuesta.")
                        return@runOnUiThread
                    }

                    try {
                        val json = JSONObject(body)
                        if (json.optBoolean("success")) {
                            val eventosEliminados = json.optInt("eventos_eliminados", 0)
                            val mensaje = if (eventosEliminados > 0) {
                                "El sensor ha sido eliminado correctamente.\n\nSe eliminaron $eventosEliminados registros de acceso."
                            } else {
                                "El sensor ha sido eliminado correctamente."
                            }
                            // Primero actualizar la lista, luego mostrar mensaje
                            getSensores()
                            showSuccessAlert("Eliminado", mensaje)
                        } else {
                            showErrorAlert(
                                "No se pudo eliminar",
                                json.optString("message", "Error desconocido")
                            )
                        }
                    } catch (e: Exception) {
                        showErrorAlert("Error", "Respuesta inválida del servidor.")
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
                    showErrorAlert("Error", "No se pudieron cargar los departamentos.")
                    callback(emptyList(), emptyList())
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val json = JSONObject(response.body?.string() ?: "")

                if (json.optBoolean("success") && json.has("departamentos")) {
                    val deps = json.getJSONArray("departamentos")
                    val nombres = mutableListOf<String>()
                    val ids = mutableListOf<Int>()

                    for (i in 0 until deps.length()) {
                        val d = deps.getJSONObject(i)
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

    private fun cargarUsuarios(adminId: Int, callback: (List<String>, List<Int>) -> Unit) {
        val formBody = FormBody.Builder()
            .add("admin_id", adminId.toString())
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/get_users.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showErrorAlert("Error", "No se pudieron cargar los usuarios.")
                    callback(emptyList(), emptyList())
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: ""
                val json = JSONObject(body)

                if (json.optBoolean("success") && json.has("usuarios")) {
                    val arr = json.getJSONArray("usuarios")
                    val nombres = mutableListOf<String>()
                    val ids = mutableListOf<Int>()

                    for (i in 0 until arr.length()) {
                        val u = arr.getJSONObject(i)
                        if (u.optString("estado") == "ACTIVO") {
                            nombres.add(u.optString("nombre", ""))
                            ids.add(u.optInt("id_usuario", -1))
                        }
                    }

                    runOnUiThread { callback(nombres, ids) }
                } else {
                    runOnUiThread { callback(emptyList(), emptyList()) }
                }
            }
        })
    }

    private fun registrarSensor(
        codigo: String,
        tipo: String,
        estado: String,
        idDepartamento: Int,
        idUsuario: Int,
        adminId: Int
    ) {
        val formBody = FormBody.Builder()
            .add("admin_id", adminId.toString())
            .add("codigo_sensor", codigo)
            .add("tipo", tipo)
            .add("estado", estado)
            .add("id_departamento", idDepartamento.toString())
            .add("id_usuario", idUsuario.toString())
            .build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/register_sensor.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showErrorAlert("Error de conexión", "No se pudo registrar el sensor.")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val json = JSONObject(response.body?.string() ?: "")

                runOnUiThread {
                    if (json.optBoolean("success")) {
                        showSuccessAlert("Sensor registrado", "El sensor se ha registrado exitosamente.")
                        getSensores()
                    } else {
                        val msg = json.optString("message", "Error al registrar sensor")
                        showErrorAlert("No se pudo registrar", msg)
                    }
                }
            }
        })
    }
}
