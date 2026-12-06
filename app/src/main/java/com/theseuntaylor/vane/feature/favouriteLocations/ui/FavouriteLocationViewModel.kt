package com.theseuntaylor.vane.feature.favouriteLocations.ui

import android.database.sqlite.SQLiteException
import android.location.Address
import android.location.Geocoder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theseuntaylor.vane.core.utils.findAddresses
import com.theseuntaylor.vane.feature.favouriteLocations.domain.FavouritesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What happened when the user picked a place to add, so the screen can tell them. */
sealed interface AddFavouriteResult {
    val name: String

    data class Added(override val name: String) : AddFavouriteResult
    data class AlreadySaved(override val name: String) : AddFavouriteResult
    data class Failed(override val name: String) : AddFavouriteResult
}

@HiltViewModel
class FavouriteLocationViewModel @Inject constructor(
    private val geocoder: Geocoder,
    private val useCase: FavouritesUseCase,
) : ViewModel() {

    private val _listOfAddresses = MutableStateFlow<List<Address>>(emptyList())
    val listOfAddresses = _listOfAddresses.asStateFlow()

    private var searchJob: Job? = null

    // Each result is shown once, even if the screen is recreated meanwhile.
    private val _addResults = Channel<AddFavouriteResult>(Channel.BUFFERED)
    val addResults = _addResults.receiveAsFlow()
    private var saving = false

    fun searchLocation(searchedAddress: String) {
        if (!Geocoder.isPresent()) return
        // Each keystroke starts a search; only the latest one may update the results.
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val addresses = geocoder.findAddresses(searchedAddress, 10)
            if (addresses.isNotEmpty()) {
                _listOfAddresses.value = addresses
            }
        }
    }

    fun saveNewFavouriteLocation(address: Address) {
        // A second tap while the first is saving would report the place as already saved.
        if (saving) return
        saving = true
        val name = address.featureName ?: address.getAddressLine(0).orEmpty()
        viewModelScope.launch {
            val result = try {
                if (useCase.invokeSaveNewFavouriteLocation(address)) AddFavouriteResult.Added(name)
                else AddFavouriteResult.AlreadySaved(name)
            } catch (e: SQLiteException) {
                AddFavouriteResult.Failed(name)
            }
            _addResults.send(result)
            saving = false
        }
    }
}
