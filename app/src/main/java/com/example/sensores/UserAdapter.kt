package com.example.sensores

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject

class UserAdapter(
    private val context: Context,
    private val usuarios: List<JSONObject>
) : BaseAdapter() {

    override fun getCount(): Int = usuarios.size

    override fun getItem(position: Int): JSONObject = usuarios[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_user_card, parent, false)

        val user = usuarios[position]

        val tvInitials = view.findViewById<TextView>(R.id.tvInitials)
        val tvNombre = view.findViewById<TextView>(R.id.tvNombre)
        val tvRol = view.findViewById<TextView>(R.id.tvRol)
        val tvEmail = view.findViewById<TextView>(R.id.tvEmail)
        val tvEstado = view.findViewById<TextView>(R.id.tvEstado)
        val statusIndicator = view.findViewById<View>(R.id.statusIndicator)
        val statusDot = view.findViewById<View>(R.id.statusDot)
        val avatarContainer = view.findViewById<LinearLayout>(R.id.avatarContainer)

        // Nombre
        val nombre = user.optString("nombre", "Usuario")
        tvNombre.text = nombre

        // Iniciales
        tvInitials.text = getInitials(nombre)

        // Email
        tvEmail.text = user.optString("email", "---")

        // Rol con colores
        val rol = user.optString("rol", "OPERADOR").uppercase()
        if (rol == "ADMINISTRADOR") {
            tvRol.text = "ADMIN"
            tvRol.setBackgroundResource(R.drawable.badge_admin)
            tvRol.setTextColor(context.getColor(android.R.color.holo_purple))
            avatarContainer.setBackgroundResource(R.drawable.avatar_circle_admin)
        } else {
            tvRol.text = "OPERADOR"
            tvRol.setBackgroundResource(R.drawable.badge_operador)
            tvRol.setTextColor(context.getColor(android.R.color.white))
            avatarContainer.setBackgroundResource(R.drawable.avatar_circle_operador)
        }

        // Estado con colores
        val estado = user.optString("estado", "ACTIVO").uppercase()
        tvEstado.text = estado.lowercase().replaceFirstChar { it.uppercase() }

        when (estado) {
            "ACTIVO" -> {
                tvEstado.setTextColor(context.getColor(android.R.color.holo_green_light))
                statusIndicator.setBackgroundResource(R.drawable.status_indicator_permitted)
                statusDot.setBackgroundResource(R.drawable.status_dot_green)
            }
            "INACTIVO" -> {
                tvEstado.setTextColor(context.getColor(android.R.color.darker_gray))
                statusIndicator.setBackgroundResource(R.drawable.status_indicator_inactive)
                statusDot.setBackgroundResource(R.drawable.status_dot_gray)
            }
            "BLOQUEADO" -> {
                tvEstado.setTextColor(context.getColor(android.R.color.holo_red_light))
                statusIndicator.setBackgroundResource(R.drawable.status_indicator_denied)
                statusDot.setBackgroundResource(R.drawable.status_dot_red)
            }
            else -> {
                tvEstado.setTextColor(context.getColor(android.R.color.holo_orange_light))
                statusIndicator.setBackgroundResource(R.drawable.status_indicator_warning)
                statusDot.setBackgroundResource(R.drawable.status_dot_gray)
            }
        }

        return view
    }

    private fun getInitials(name: String): String {
        val parts = name.trim().split(" ")
        return when {
            parts.size >= 2 -> "${parts[0].firstOrNull()?.uppercase() ?: ""}${parts[1].firstOrNull()?.uppercase() ?: ""}"
            parts.isNotEmpty() -> parts[0].take(2).uppercase()
            else -> "??"
        }
    }
}
