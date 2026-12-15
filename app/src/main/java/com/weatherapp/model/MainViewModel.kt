package com.weatherapp.model

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.google.android.gms.maps.model.LatLng
import com.weatherapp.api.WeatherService
import com.weatherapp.api.toForecast
import com.weatherapp.api.toWeather
import com.weatherapp.db.fb.FBCity
import com.weatherapp.db.fb.FBDatabase
import com.weatherapp.db.fb.FBUser
import com.weatherapp.db.fb.toFBCity
import com.weatherapp.monitor.ForecastMonitor
import com.weatherapp.ui.nav.Route

class MainViewModel(
    private val db: FBDatabase,
    private val service: WeatherService,
    private val monitor: ForecastMonitor
) : ViewModel(), FBDatabase.Listener {

    private val _user = mutableStateOf<User?>(null)
    val user: User?
        get() = _user.value

    private val _cities = mutableStateMapOf<String, City>()
    val cities: List<City> by derivedStateOf {
        _cities.values.toList().sortedBy { it.name }
    }

    private var _city = mutableStateOf<String?>(null)
    var city: String?
        get() = _city.value
        set(tmp) {
            _city.value = tmp
        }

    private var _page = mutableStateOf<Route>(Route.Home)
    var page: Route
        get() = _page.value
        set(tmp) {
            _page.value = tmp
        }

    private val _weather = mutableStateMapOf<String, Weather>()

    private val _forecast = mutableStateMapOf<String, List<Forecast>?>()

    fun forecast(name: String) = _forecast.getOrPut(name) {
        loadForecast(name)
        emptyList()
    }

    private fun loadForecast(name: String) {
        service.getForecast(name) { apiForecast ->
            apiForecast?.let {
                _forecast[name] = apiForecast.toForecast()
            }
        }
    }

    init {
        db.setListener(this)
    }

    fun remove(city: City) {
        db.remove(city.toFBCity())
    }

    fun add(name: String, location: LatLng? = null) {
        db.add(City(name = name, location = location).toFBCity())
    }

    fun update(city: City) {
        db.update(city.toFBCity())
    }

    override fun onUserLoaded(user: FBUser) {
        _user.value = user.toUser()
    }

    override fun onUserSignOut() {
        _user.value = null
        _cities.clear()
        monitor.cancelAll()
    }

    override fun onCityAdded(city: FBCity) {
        if (city.name != null) {
            _cities[city.name!!] = city.toCity()
            monitor.updateCity(city.toCity())
        }
    }

    override fun onCityUpdated(city: FBCity) {
        if (city.name != null) {
            _cities.remove(city.name)
            _cities[city.name!!] = city.toCity()
            monitor.updateCity(city.toCity())
        }
    }

    override fun onCityRemoved(city: FBCity) {
        if (city.name != null) {
            _cities.remove(city.name)
            monitor.cancelCity(city.toCity())
        }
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

    fun weather(name: String) = _weather.getOrPut(name) {
        loadWeather(name)
        Weather.LOADING
    }

    private fun loadBitmap(name: String) {
        _weather[name]?.let { weather ->
            service.getBitmap(weather.imgUrl) { bitmap ->
                _weather[name] = weather.copy(bitmap = bitmap)
            }
        }
    }

    private fun loadWeather(name: String) {
        service.getWeather(name) { apiWeather ->
            apiWeather?.let {
                _weather[name] = apiWeather.toWeather()
                loadBitmap(name)
            }
        }
    }
}

class MainViewModelFactory(
    private val db: FBDatabase,
    private val service: WeatherService,
    private val monitor: ForecastMonitor
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(db, service, monitor) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
