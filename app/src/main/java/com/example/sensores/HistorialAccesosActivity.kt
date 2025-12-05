package com.example.sensores

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import cn.pedant.SweetAlert.SweetAlertDialog

class HistorialAccesosActivity : AppCompatActivity() {

    private lateinit var listViewHistorial: ListView
    private lateinit var accessCountText: TextView
    private lateinit var emptyStateLayout: LinearLayout
    private val eventosList = ArrayList<EventoAcceso>()
    private val client = OkHttpClient()
    private var idDepartamento: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_historial_accesos)

        listViewHistorial = findViewById(R.id.listViewHistorial)
        accessCountText = findViewById(R.id.accessCountText)
        emptyStateLayout = findViewById(R.id.emptyStateLayout)

        val refreshButton = findViewById<LinearLayout>(R.id.refreshHistorialButton)
        refreshButton.setOnClickListener { getHistorialAccesos() }

        // viene desde MainActivity
        idDepartamento = intent.getStringExtra("id_departamento") ?: "1"

        getHistorialAccesos()
    }

    // ---------------- SweetAlert helpers ----------------

    private fun showErrorDialog(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.ERROR_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("Entendido")
            .show()
    }

    private fun showWarningDialog(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.WARNING_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("OK")
            .show()
    }

    private fun showInfoDialog(title: String, message: String) {
        SweetAlertDialog(this, SweetAlertDialog.NORMAL_TYPE)
            .setTitleText(title)
            .setContentText(message)
            .setConfirmText("Cerrar")
            .show()
    }

    // ----------------------------------------------------

    private fun getHistorialAccesos() {
        val prefs = getSharedPreferences("usuario", MODE_PRIVATE)
        val idUsuario = prefs.getInt("id_usuario", -1)
        val rol = prefs.getString("rol", "OPERADOR") ?: "OPERADOR"

        val formBodyBuilder = FormBody.Builder()
            .add("id_departamento", idDepartamento)

        // ADMINISTRADOR ve todo / OPERADOR solo lo suyo
        if (rol != "ADMINISTRADOR" && idUsuario != -1) {
            formBodyBuilder.add("id_usuario", idUsuario.toString())
        }

        val formBody = formBodyBuilder.build()

        val request = Request.Builder()
            .url("http://34.228.133.35/api/get_eventos_acceso.php")
            .post(formBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    showErrorDialog(
                        "Error de conexión",
                        "No se pudo obtener el historial de accesos. Revisa tu conexión a internet."
                    )
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseData = response.body?.string()

                runOnUiThread {
                    if (response.isSuccessful && responseData != null) {
                        try {
                            val json = JSONObject(responseData)

                            if (json.optBoolean("success")) {
                                val eventos = json.getJSONArray("eventos")
                                eventosList.clear()

                                if (eventos.length() == 0) {
                                    listViewHistorial.visibility = View.GONE
                                    emptyStateLayout.visibility = View.VISIBLE
                                } else {
                                    listViewHistorial.visibility = View.VISIBLE
                                    emptyStateLayout.visibility = View.GONE
                                    
                                    for (i in 0 until eventos.length()) {
                                        val evento = eventos.getJSONObject(i)
                                        eventosList.add(
                                            EventoAcceso(
                                                fechaHora = evento.getString("fecha_hora"),
                                                tipoEvento = evento.getString("tipo_evento"),
                                                resultado = evento.getString("resultado"),
                                                sensor = evento.getString("codigo_sensor"),
                                                usuario = evento.getString("nombre_usuario")
                                            )
                                        )
                                    }
                                }

                                val adapter = EventoAccesoAdapter(
                                    this@HistorialAccesosActivity,
                                    eventosList
                                )
                                listViewHistorial.adapter = adapter

                                accessCountText.text =
                                    "Total de registros: ${eventos.length()}"

                            } else {
                                showWarningDialog(
                                    "No autorizado",
                                    json.optString(
                                        "message",
                                        "No tienes permisos para ver este historial."
                                    )
                                )
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            showErrorDialog(
                                "Error de datos",
                                "Ocurrió un problema al procesar la información del servidor."
                            )
                        }
                    } else {
                        showErrorDialog(
                            "Error en el servidor",
                            "El servidor respondió con un error (${response.code})."
                        )
                    }
                }
            }
        })
    }
}
