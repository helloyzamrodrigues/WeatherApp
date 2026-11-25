package com.weatherapp.model

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.google.android.gms.maps.model.LatLng
import com.weatherapp.api.WeatherService
import com.weatherapp.db.fb.FBCity
import com.weatherapp.db.fb.FBDatabase
import com.weatherapp.db.fb.FBUser
import com.weatherapp.db.fb.toFBCity

class MainViewModel (private val db: FBDatabase, private val service: WeatherService): ViewModel(), FBDatabase.Listener {
    private val _user = mutableStateOf<User?>(null)
    val user : User?
        get() = _user.value

    private fun getInitialCities() = List(20) { i ->
        City(name = "Cidade $i", weather = "Carregando clima...")
    }

    private val _cities = getInitialCities().toMutableStateList()
    val cities
        get() = _cities.toList()

    init {
        db.setListener(this)
    }

    fun remove(city: City) {
        db.remove(city.toFBCity())
        _cities.removeIf { it.name == city.name }
    }

    fun add(name: String, location: LatLng? = null) {
        db.add(City(name = name, location = location).toFBCity())
    }

    override fun onUserLoaded(user: FBUser) {
        _user.value = user.toUser()
        _cities.clear()
    }

    override fun onUserSignOut() {
        _user.value = null
        _cities.clear()
    }

    override fun onCityAdded(city: FBCity) {
        val newCity = city.toCity()
        if (_cities.none { it.name == newCity.name }) {
            _cities.add(newCity)
        }
    }

    override fun onCityUpdated(city: FBCity) {
        val updatedCity = city.toCity()
        val index = _cities.indexOfFirst { it.name == updatedCity.name }
        if (index != -1) {
            _cities[index] = updatedCity
        }
    }

    override fun onCityRemoved(city: FBCity) {
        _cities.removeIf { it.name == city.name }

    }

    fun addCity(name: String) {
        service.getLocation(name) { lat, lng ->
            val location = if (lat != null && lng != null) LatLng(lat, lng) else null
            db.add(City(name = name, location = location).toFBCity())
        }
    }
    fun addCity(location: LatLng) {
        service.getName(location.latitude, location.longitude) { name ->
            val cityName = name ?: "Cidade@%.2f:%.2f".format(location.latitude, location.longitude)
            db.add(City(name = cityName, location = location).toFBCity())
        }
    }
}

class MainViewModelFactory(private val db : FBDatabase, private val service: WeatherService) :
    ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(db, service) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
