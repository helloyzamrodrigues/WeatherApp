package com.weatherapp.ui

import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.core.content.ContextCompat.getDrawable
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.weatherapp.R
import com.weatherapp.api.WeatherService
import com.weatherapp.db.fb.FBDatabase
import com.weatherapp.db.local.LocalDatabase
import com.weatherapp.model.MainViewModel
import com.weatherapp.model.Weather
import com.weatherapp.monitor.ForecastMonitor
import com.weatherapp.repo.Repository
import com.weatherapp.ui.theme.WeatherAppTheme

@SuppressLint("UnrememberedMutableState")
@Composable
fun MapPage(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Gray)
            .wrapContentSize(Alignment.Center)
    ) {
        val camPosState = rememberCameraPositionState ()
        val context = LocalContext.current
        val hasLocationPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context,
                    android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                        PackageManager.PERMISSION_GRANTED
            )
        }
        GoogleMap (modifier = modifier.fillMaxSize(),
            onMapClick = {
                viewModel.addCity(it)
            },
            cameraPositionState = camPosState,
            properties = MapProperties(isMyLocationEnabled = hasLocationPermission),
            uiSettings = MapUiSettings(myLocationButtonEnabled = true)
        ){
            val cities = viewModel.cities.collectAsStateWithLifecycle(emptyMap()).value
            val weatherMap = viewModel.weather
                .collectAsStateWithLifecycle(emptyMap()).value
            cities.values.forEach {
                if (it.location != null) {
                    val weather = weatherMap[it.name]?:Weather.LOADING

                    LaunchedEffect(it.name) {
                        viewModel.loadWeather(it.name)
                    }

                    LaunchedEffect(weather) {
                        viewModel.loadBitmap(it.name)
                    }

                    val image = weather.bitmap ?:
                        getDrawable(context, R.drawable.loading)!!.toBitmap()
                    val icon = BitmapDescriptorFactory
                        .fromBitmap(image.scale(120,120))
                    val desc = if (weather == Weather.LOADING) "Carregando clima..."
                    else weather.desc
                    Marker(state = MarkerState(position = it.location),
                        icon = icon, title = it.name, snippet = desc)
                }
            }
        }
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview(showBackground = true)
@Composable
fun MapPagePreview() {
    val context = LocalContext.current
    WeatherAppTheme {
        MapPage(viewModel = MainViewModel(
            Repository(FBDatabase(), LocalDatabase(context, "preview_db")),
            WeatherService(context),
            ForecastMonitor(context)
        ))
    }
}
