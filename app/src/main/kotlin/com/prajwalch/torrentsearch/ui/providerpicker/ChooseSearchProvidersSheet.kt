package com.prajwalch.torrentsearch.ui.providerpicker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.provider.SearchProviderId
import com.prajwalch.torrentsearch.ui.searchproviders.SearchProvidersViewModel
import com.prajwalch.torrentsearch.ui.searchproviders.component.CloudflareChallengeBottomSheet
import com.prajwalch.torrentsearch.ui.searchproviders.component.SearchProviderFilterRow
import com.prajwalch.torrentsearch.ui.searchproviders.component.SearchProviderList
import com.prajwalch.torrentsearch.ui.theme.spaces

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

import org.koin.androidx.compose.koinViewModel

import kotlin.time.Duration.Companion.seconds

/**
 * Asks which search providers to use: the first time a search would run with
 * none chosen, and when the user wants more. It is Settings › Search providers
 * in a sheet. It has no provider logic of its own: the list, filters, badges,
 * toggles and Cloudflare unlock all come from that screen's ViewModel and
 * components, so a change there applies here too. Nothing is pre-selected or
 * recommended, and toggles save straight away, as in Settings.
 *
 * Host apps show this before opening TorrentSearch when
 * [com.prajwalch.torrentsearch.TorrentSearch.hasChosenProviders] is false.
 *
 * @param onDismiss The sheet was closed without tapping Done.
 * @param onChosen Done was tapped with at least one provider enabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChooseSearchProvidersSheet(
    onDismiss: () -> Unit,
    onChosen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchProvidersViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Decided once the list has loaded, so the text doesn't change on the first toggle.
    var firstChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
    if (firstChoice == null && uiState.totalNumProviders > 0) {
        firstChoice = uiState.enabledProvidersCount == 0
    }

    var query by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    // The same Cloudflare unlock as Settings › Search providers.
    val challengeSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var protectedProvider by rememberSaveable { mutableStateOf<Pair<SearchProviderId, String>?>(null) }
    protectedProvider?.let { (providerId, solverUrl) ->
        CloudflareChallengeBottomSheet(
            onDismiss = { protectedProvider = null },
            solverUrl = solverUrl,
            onChallengeSolved = {
                viewModel.unlockAndEnableProvider(providerId)
                scope.launch {
                    delay(1.seconds)
                    challengeSheetState.hide()
                    protectedProvider = null
                }
            },
            webViewMaxHeight = 500.dp,
            sheetState = challengeSheetState,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.choose_providers_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(horizontal = MaterialTheme.spaces.large)
                .semantics { heading() },
        )
        Text(
            text = stringResource(
                if (firstChoice != false) R.string.choose_providers_text else R.string.choose_providers_text_edit,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                horizontal = MaterialTheme.spaces.large,
                vertical = MaterialTheme.spaces.small,
            ),
        )
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                viewModel.filterSearchProviders(it)
            },
            placeholder = { Text(stringResource(R.string.choose_providers_filter_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spaces.large),
        )
        SearchProviderFilterRow(
            categories = uiState.categories,
            category = uiState.filter.category,
            onCategorySelect = viewModel::toggleCategory,
            protection = uiState.filter.protection,
            onProtectionSelect = viewModel::toggleProviderProtection,
            modifier = Modifier.padding(horizontal = MaterialTheme.spaces.large),
        )
        SearchProviderList(
            searchProviders = uiState.searchProviders,
            onEnableSearchProvider = viewModel::enableSearchProvider,
            onUnlockProtection = { id, solverUrl -> protectedProvider = id to solverUrl },
            // Editing a Torznab provider needs its own screen, in Settings.
            onEditConfig = {},
            onDeleteConfig = viewModel::deleteTorznabConfig,
            contentPadding = PaddingValues(horizontal = MaterialTheme.spaces.large),
            modifier = Modifier.weight(1f, fill = false),
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spaces.large),
        ) {
            Text(
                text = stringResource(
                    R.string.settings_search_providers_summary_format,
                    uiState.enabledProvidersCount,
                    uiState.totalNumProviders,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                enabled = uiState.enabledProvidersCount > 0,
                onClick = onChosen,
            ) {
                Text(stringResource(R.string.choose_providers_confirm))
            }
        }
    }
}
