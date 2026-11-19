package com.kevcruz.parqueoslapaz.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.kevcruz.parqueoslapaz.data.api.RetrofitClient
import com.kevcruz.parqueoslapaz.data.models.UpdateDisponibilidadRequest
import com.kevcruz.parqueoslapaz.databinding.ActivityPanelAdminParqueoBinding
import kotlinx.coroutines.launch

class PanelAdminParqueoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPanelAdminParqueoBinding
    private var usuarioId: Int = -1
    private var parqueoId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPanelAdminParqueoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        usuarioId = prefs.getInt("usuario_id", -1)

        cargarInformacionCompleta()
        configurarBotones()
    }

    private fun cargarInformacionCompleta() {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.apiService.getParqueoCompleto(usuarioId)

                if (response.isSuccessful && response.body() != null) {
                    val info = response.body()!!
                    parqueoId = info.parqueo_id

                    // Información del Parqueo (Solo lectura)
                    binding.tvParqueoNombre.text = "Nombre: ${info.parqueo_nombre}"
                    binding.tvParqueoDireccion.text = "Dirección: ${info.direccion}"
                    binding.tvParqueoTarifa.text = "Tarifa: Bs ${info.tarifa_por_hora}/hora"
                    binding.tvParqueoHorario.text = "Horario: ${info.horario_apertura} - ${info.horario_cierre}"
                    binding.tvParqueoTipo.text = "Tipo de vehículo: ${info.tipo_vehiculo}"

                    // Información del Administrador (Solo lectura)
                    binding.tvAdminNombre.text = "Nombre: ${info.admin_nombre}"
                    binding.tvAdminEmail.text = "Email: ${info.admin_email}"
                    binding.tvAdminTelefono.text = "Teléfono: ${info.admin_telefono}"

                    // Campos editables
                    binding.etCapacidadTotal.setText(info.capacidad_total.toString())
                    binding.etCuposLibres.setText(info.cupos_libres.toString())

                    // Calcular y mostrar cupos ocupados
                    val ocupados = info.capacidad_total - info.cupos_libres
                    binding.tvCuposOcupados.text = "Cupos Ocupados: $ocupados (calculado automáticamente)"
                } else {
                    Toast.makeText(this@PanelAdminParqueoActivity, "No tienes un parqueo asignado", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@PanelAdminParqueoActivity, "Error de conexión: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun configurarBotones() {
        binding.btnActualizar.setOnClickListener {
            val capacidadTotal = binding.etCapacidadTotal.text.toString().toIntOrNull()
            val cuposLibres = binding.etCuposLibres.text.toString().toIntOrNull()

            if (capacidadTotal == null || capacidadTotal <= 0) {
                Toast.makeText(this, "Ingresa una capacidad total válida", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (cuposLibres == null || cuposLibres < 0) {
                Toast.makeText(this, "Ingresa cupos libres válidos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (cuposLibres > capacidadTotal) {
                Toast.makeText(this, "Los cupos libres no pueden ser mayores que la capacidad total", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Calcular cupos ocupados automáticamente
            val cuposOcupados = capacidadTotal - cuposLibres

            binding.btnActualizar.isEnabled = false
            binding.btnActualizar.text = "Guardando..."

            lifecycleScope.launch {
                try {
                    val request = UpdateDisponibilidadRequest(cuposLibres, cuposOcupados, usuarioId)
                    val response = RetrofitClient.apiService.updateDisponibilidad(parqueoId, request)

                    if (response.isSuccessful) {
                        Toast.makeText(this@PanelAdminParqueoActivity, "✅ Disponibilidad actualizada correctamente", Toast.LENGTH_LONG).show()
                        cargarInformacionCompleta() // Recargar para confirmar
                    } else {
                        Toast.makeText(this@PanelAdminParqueoActivity, "❌ Error al actualizar", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@PanelAdminParqueoActivity, "⚠️ Error de red: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    binding.btnActualizar.isEnabled = true
                    binding.btnActualizar.text = "💾 Actualizar Disponibilidad"
                }
            }
        }

        binding.btnCerrarSesion.setOnClickListener {
            val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
            prefs.edit().clear().apply()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}