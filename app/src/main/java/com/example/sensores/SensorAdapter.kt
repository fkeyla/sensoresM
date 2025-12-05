package com.example.sensores

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import org.json.JSONObject

class SensorAdapter(
    private val context: Context,
    private val sensores: List<JSONObject>
) : BaseAdapter() {

    override fun getCount(): Int = sensores.size

    override fun getItem(position: Int): JSONObject = sensores[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_sensor_card, parent, false)

        val sensor = sensores[position]

        val tvCodigoSensor = view.findViewById<TextView>(R.id.tvCodigoSensor)
        val tvEstado = view.findViewById<TextView>(R.id.tvEstado)
        val tvTipoSensor = view.findViewById<TextView>(R.id.tvTipoSensor)
        val tvUsuario = view.findViewById<TextView>(R.id.tvUsuario)
        val statusIndicator = view.findViewById<View>(R.id.statusIndicator)

        // Código del sensor
        tvCodigoSensor.text = sensor.optString("codigo_sensor", "---")

        // Tipo de sensor
        val tipo = sensor.optString("tipo", "TARJETA")
        tvTipoSensor.text = formatTipo(tipo)

        // Usuario asignado
        val usuario = sensor.optString("nombre_usuario", "").ifBlank { "Sin asignar" }
        tvUsuario.text = usuario

        // Estado con colores
        val estado = sensor.optString("estado", "ACTIVO").uppercase()
        tvEstado.text = estado

        when (estado) {
            "ACTIVO" -> {
                tvEstado.setTextColor(context.getColor(android.R.color.holo_green_light))
                tvEstado.setBackgroundResource(R.drawable.badge_success)
                statusIndicator.setBackgroundResource(R.drawable.status_indicator_permitted)
            }
            "INACTIVO" -> {
                tvEstado.setTextColor(context.getColor(android.R.color.darker_gray))
                tvEstado.setBackgroundResource(R.drawable.badge_inactive)
                statusIndicator.setBackgroundResource(R.drawable.status_indicator_inactive)
            }
            "BLOQUEADO", "PERDIDO" -> {
                tvEstado.setTextColor(context.getColor(android.R.color.holo_red_light))
                tvEstado.setBackgroundResource(R.drawable.badge_error)
                statusIndicator.setBackgroundResource(R.drawable.status_indicator_denied)
            }
            else -> {
                tvEstado.setTextColor(context.getColor(android.R.color.holo_orange_light))
                tvEstado.setBackgroundResource(R.drawable.badge_warning)
                statusIndicator.setBackgroundResource(R.drawable.status_indicator_warning)
            }
        }

        return view
    }

    private fun formatTipo(tipo: String): String {
        return when (tipo.uppercase()) {
            "TARJETA" -> "📇 Tarjeta RFID"
            "LLAVERO" -> "🔑 Llavero RFID"
            else -> tipo
        }
    }
}
