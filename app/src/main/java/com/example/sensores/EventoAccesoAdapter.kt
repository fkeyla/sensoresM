package com.example.sensores

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

data class EventoAcceso(
    val fechaHora: String,
    val tipoEvento: String,
    val resultado: String,
    val sensor: String,
    val usuario: String
)

class EventoAccesoAdapter(
    private val context: Context,
    private val eventos: List<EventoAcceso>
) : BaseAdapter() {

    override fun getCount(): Int = eventos.size

    override fun getItem(position: Int): EventoAcceso = eventos[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_evento_acceso, parent, false)

        val evento = eventos[position]

        val tvTipoEvento = view.findViewById<TextView>(R.id.tvTipoEvento)
        val tvResultado = view.findViewById<TextView>(R.id.tvResultado)
        val tvFechaHora = view.findViewById<TextView>(R.id.tvFechaHora)
        val tvSensor = view.findViewById<TextView>(R.id.tvSensor)
        val tvUsuario = view.findViewById<TextView>(R.id.tvUsuario)
        val statusIndicator = view.findViewById<View>(R.id.statusIndicator)

        // Formatear tipo de evento para mejor legibilidad
        val tipoFormateado = formatTipoEvento(evento.tipoEvento)
        tvTipoEvento.text = tipoFormateado

        // Resultado con colores
        tvResultado.text = evento.resultado
        if (evento.resultado.uppercase() == "PERMITIDO") {
            tvResultado.setTextColor(context.getColor(android.R.color.holo_green_light))
            tvResultado.setBackgroundResource(R.drawable.badge_success)
            statusIndicator.setBackgroundResource(R.drawable.status_indicator_permitted)
        } else {
            tvResultado.setTextColor(context.getColor(android.R.color.holo_red_light))
            tvResultado.setBackgroundResource(R.drawable.badge_error)
            statusIndicator.setBackgroundResource(R.drawable.status_indicator_denied)
        }

        tvFechaHora.text = evento.fechaHora
        tvSensor.text = evento.sensor
        tvUsuario.text = evento.usuario

        return view
    }

    private fun formatTipoEvento(tipo: String): String {
        return when (tipo.uppercase()) {
            "APERTURA_MANUAL" -> "Apertura Manual"
            "APERTURA_SENSOR" -> "Apertura por Sensor"
            "CIERRE_MANUAL" -> "Cierre Manual"
            "CIERRE_SENSOR" -> "Cierre por Sensor"
            "APERTURA_RFID" -> "Apertura RFID"
            else -> tipo.replace("_", " ").lowercase()
                .replaceFirstChar { it.uppercase() }
        }
    }
}
