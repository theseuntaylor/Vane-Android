package com.theseuntaylor.vane.feature.favouriteLocations.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.theseuntaylor.vane.R
import com.theseuntaylor.vane.core.components.VaneAppBar
import com.theseuntaylor.vane.core.components.VaneSearchTextField

@Composable
fun AddFavouriteLocationScreen(
    modifier: Modifier = Modifier,
    viewModel: FavouriteLocationViewModel = hiltViewModel(),
    navController: NavController,
    showMessage: (String) -> Unit,
) {
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.addResults.collect { result ->
            when (result) {
                is AddFavouriteResult.Added ->
                    showMessage(resources.getString(R.string.favourite_added, result.name))
                is AddFavouriteResult.AlreadySaved ->
                    showMessage(resources.getString(R.string.favourite_already_saved, result.name))
                // Stay on the search so the user can try again.
                is AddFavouriteResult.Failed ->
                    showMessage(resources.getString(R.string.favourite_add_failed, result.name))
            }
            // The place is in the list now: show it there rather than inviting a second tap.
            if (result !is AddFavouriteResult.Failed && navController.previousBackStackEntry != null) {
                navController.navigateUp()
            }
        }
    }

    Scaffold(
        topBar = {
            VaneAppBar(
                title = stringResource(R.string.add_a_new_location),
                navController = navController,
                navigateBack = {
                    if (navController.previousBackStackEntry != null) {
                        navController.navigateUp()
                    }
                }
            )
        }
    ) { paddingValues ->

        val focusRequester = remember { FocusRequester() }
        var searchedAddress: String by remember { mutableStateOf("") }
        val listOfAddresses = viewModel.listOfAddresses

        Column(modifier = modifier.padding(paddingValues)) {
            Text(
                text = stringResource(R.string.add_another_location), style = MaterialTheme.typography.titleLarge
            )
            Box(modifier = Modifier.height(10.dp))
            VaneSearchTextField(
                value = searchedAddress,
                modifier = modifier.focusRequester(
                    focusRequester = focusRequester
                ),
                onValueChanged = { newSearchedAddress ->
                    searchedAddress = newSearchedAddress
                    viewModel.searchLocation(searchedAddress = searchedAddress)
                }
            )
            Box(modifier = Modifier.height(14.dp))

            val addresses = listOfAddresses.collectAsState().value
            if (addresses.isNotEmpty()) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.search_results), style = MaterialTheme.typography.titleLarge
                        )
                    }
                    itemsIndexed(addresses) { _, address ->
                        Card(
                            modifier = modifier.fillMaxWidth(),
                            onClick = {
                                viewModel.saveNewFavouriteLocation(address = address)
                            }
                        ) {
                            Column(
                                modifier = modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "${address.getAddressLine(0)}, ${address.countryCode}",
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.latitude, address.latitude),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = stringResource(R.string.longitude, address.longitude),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
    }
}