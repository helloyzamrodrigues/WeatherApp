package com.weatherapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.weatherapp.api.WeatherService
import com.weatherapp.model.City
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CityDialogViewModel(private val service: WeatherService) : ViewModel() {
    var query by mutableStateOf("")
    var suggestions by mutableStateOf<List<City>>(emptyList())
        private set

    private var searchJob: Job? = null

    fun onQueryChanged(value: String) {
        query = value
        searchJob?.cancel()
        if (value.length < 3) {
            suggestions = emptyList()
        } else {
            searchJob = viewModelScope.launch {
                val res = service.search(query)
                val cities = res?.mapNotNull { item ->
                    if (item.name != null) {
                        val location = if (item.lat != null && item.lon != null) {
                            LatLng(item.lat!!, item.lon!!)
                        } else null
                        City(item.name!!, location = location)
                    } else null
                }
                suggestions = cities ?: emptyList()
            }
        }
    }
}

class CityDialogViewModelFactory(private val service: WeatherService) :
    ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CityDialogViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CityDialogViewModel(service) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

typealias CityDialogVMFactory = CityDialogViewModelFactory