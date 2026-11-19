package com.kevcruz.parqueoslapaz.ui.activities

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.kevcruz.parqueoslapaz.R
import com.kevcruz.parqueoslapaz.data.api.RetrofitClient
import com.kevcruz.parqueoslapaz.data.models.FavoritoRequest
import com.kevcruz.parqueoslapaz.data.models.Parqueo
import kotlinx.coroutines.launch
import java.io.IOException

class MainActivity : AppCompatActivity(), OnMapReadyCallback, GoogleMap.OnMarkerClickListener {

    private lateinit var mMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var usuarioId: Int = -1
    private var favoritosList: List<Int> = emptyList()

    private val LA_PAZ_LAT_LNG = LatLng(-16.5000, -68.1500)
    private val LOCATION_PERMISSION_REQUEST_CODE = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Obtener ID del usuario guardado en Login
        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        usuarioId = prefs.getInt("usuario_id", -1)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        val mapFragment = supportFragmentManager.findFragmentById(R.id.mapFragment) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        mMap.uiSettings.isZoomControlsEnabled = true
        mMap.uiSettings.isMyLocationButtonEnabled = true
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LA_PAZ_LAT_LNG, 13f))

        checkLocationPermission()
        loadParqueosFromAPI()
    }

    // ... (Mantén las funciones checkLocationPermission, onRequestPermissionsResult y enableMyLocation igual que en la Fase 8) ...
    private fun checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), LOCATION_PERMISSION_REQUEST_CODE)
        } else {
            enableMyLocation()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            enableMyLocation()
        }
    }

    private fun enableMyLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            mMap.isMyLocationEnabled = true
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                if (location != null) mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(location.latitude, location.longitude), 15f))
            }
        }
    }

    // ==========================================
    // LÓGICA DE PARQUEOS Y MARCADORES
    // ==========================================
    private fun loadParqueosFromAPI() {
        lifecycleScope.launch {
            try {
                // Cargar parqueos y favoritos en paralelo (simulado secuencialmente por simplicidad)
                val responseParqueos = RetrofitClient.apiService.getParqueos()
                if (responseParqueos.isSuccessful && responseParqueos.body() != null) {
                    val parqueos = responseParqueos.body()!!

                    // Cargar favoritos si hay usuario logueado
                    if (usuarioId != -1) {
                        val responseFavs = RetrofitClient.apiService.getFavoritos(usuarioId)
                        if (responseFavs.isSuccessful) favoritosList = responseFavs.body() ?: emptyList()
                    }

                    dibujarMarcadores(parqueos)
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error cargando datos: ${e.message}")
            }
        }
    }

    private fun dibujarMarcadores(parqueos: List<Parqueo>) {
        mMap.clear()
        mMap.setOnMarkerClickListener(this)

        for (parqueo in parqueos) {
            // Convertimos el String a Double de forma segura.
            // Si falla, usamos el centro de La Paz como respaldo.
            val lat = parqueo.latitud.toDoubleOrNull() ?: -16.5000
            val lng = parqueo.longitud.toDoubleOrNull() ?: -68.1500
            val posicion = LatLng(lat, lng)

            val markerColor = if (parqueo.cupos_libres > 0) {
                BitmapDescriptorFactory.HUE_GREEN
            } else {
                BitmapDescriptorFactory.HUE_RED
            }

            val marker = mMap.addMarker(
                MarkerOptions().position(posicion).title(parqueo.nombre)
                    .snippet("Libres: ${parqueo.cupos_libres} | Tarifa: Bs ${parqueo.tarifa_por_hora}")
                    .icon(BitmapDescriptorFactory.defaultMarker(markerColor))
            )
            // Guardamos el objeto Parqueo completo en el "tag" del marcador
            marker?.tag = parqueo
        }
    }

    // ==========================================
    // MANEJO DE CLICS EN MARCADORES
    // ==========================================
    override fun onMarkerClick(marker: Marker): Boolean {
        val parqueo = marker.tag as? Parqueo
        if (parqueo != null) {
            mostrarDialogoParqueo(parqueo)
            return true // true = consumimos el evento (no muestra el InfoWindow nativo feo)
        }
        return false // false = muestra el InfoWindow nativo (para el marcador de "Mi ubicación")
    }

    private fun mostrarDialogoParqueo(parqueo: Parqueo) {
        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        val rolUsuario = prefs.getString("usuario_rol", "conductor")
        val esInvitado = (rolUsuario == "invitado")

        // Manejar el caso donde el teléfono sea nulo
        val telefono = parqueo.telefono_contacto ?: "No registrado"

        val builder = AlertDialog.Builder(this)
            .setTitle(parqueo.nombre)
            .setMessage(
                "📍 Dirección: ${parqueo.direccion}\n" +
                        "🕒 Horario: ${parqueo.horario_apertura} - ${parqueo.horario_cierre}\n" +
                        "🚗 Disponibilidad: ${parqueo.cupos_libres} de ${parqueo.capacidad_total}\n" +
                        "💰 Tarifa: Bs ${parqueo.tarifa_por_hora}/hora\n" +
                        "📞 Teléfono: $telefono" + // <-- AQUÍ SE MUESTRA EL TELÉFONO
                        if (esInvitado) "\n\n💡 Inicia sesión para guardar en favoritos." else ""
            )
            .setPositiveButton("🗺️ Cómo llegar") { _, _ -> abrirGoogleMaps(parqueo) }

        // Solo mostrar favoritos si NO es invitado
        if (!esInvitado) {
            val esFavorito = favoritosList.contains(parqueo.id)
            val textoFavorito = if (esFavorito) "Quitar de Favoritos" else "Guardar en Favoritos"
            builder.setNeutralButton(textoFavorito) { _, _ -> toggleFavorito(parqueo.id) }
        }

        builder.setNegativeButton("Cerrar", null).create().show()
    }

    private fun abrirGoogleMaps(parqueo: Parqueo) {
        // Uri para navegación en coche
        val gmmIntentUri = Uri.parse("google.navigation:q=${parqueo.latitud},${parqueo.longitud}&mode=d")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
        mapIntent.setPackage("com.google.android.apps.maps")

        if (mapIntent.resolveActivity(packageManager) != null) {
            startActivity(mapIntent)
        } else {
            Toast.makeText(this, "Google Maps no está instalado", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFavorito(parqueoId: Int) {
        if (usuarioId == -1) {
            Toast.makeText(this, "Debes iniciar sesión para usar favoritos", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            try {
                val request = FavoritoRequest(usuarioId, parqueoId)
                val response = RetrofitClient.apiService.toggleFavorito(request)
                if (response.isSuccessful) {
                    val mensaje = response.body()?.get("mensaje") ?: "Actualizado"
                    Toast.makeText(this@MainActivity, mensaje, Toast.LENGTH_SHORT).show()

                    // Actualizar lista local y recargar marcadores para reflejar cambios visuales si se desea
                    loadParqueosFromAPI()
                }
            } catch (e: IOException) {
                Toast.makeText(this@MainActivity, "Error de red", Toast.LENGTH_SHORT).show()
            }
        }
    }
}