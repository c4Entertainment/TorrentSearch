package com.prajwalch.torrentsearch.ui.providerpicker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.data.repository.SettingsRepository
import com.prajwalch.torrentsearch.domain.SearchProviderManager
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.CloudflareProtectionStatus
import com.prajwalch.torrentsearch.domain.model.SearchProviderInfo
import com.prajwalch.torrentsearch.domain.model.SearchProviderSafety
import com.prajwalch.torrentsearch.domain.model.isUnsafe
import com.prajwalch.torrentsearch.ui.component.CategoryChipsRow
import com.prajwalch.torrentsearch.ui.searchproviders.component.SearchProviderListItem
import com.prajwalch.torrentsearch.ui.searchproviders.component.SearchProviderUnsafeDetailsDialog
import com.prajwalch.torrentsearch.ui.theme.spaces

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import org.koin.compose.koinInject

/**
 * Asks which search providers to use. Shown the first time a search would run
 * with none chosen. Nothing is pre-selected and none is recommended: the user
 * picks every provider themselves, and can change them later in Settings.
 *
 * Host apps show this before opening TorrentSearch when
 * [com.prajwalch.torrentsearch.TorrentSearch.hasChosenProviders] is false.
 *
 * @param onDismiss The sheet was closed without choosing; nothing is saved.
 * @param onChosen The choice was saved.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChooseSearchProvidersSheet(
    onDismiss: () -> Unit,
    onChosen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val providerManager = koinInject<SearchProviderManager>()
    val settings = koinInject<SettingsRepository>()
    val providerInfos by remember(providerManager) { providerManager.getProviderInfos() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val nsfwMode by settings.enableNSFWMode.collectAsStateWithLifecycle(initialValue = false)

    var selectedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Category.All) }
    var unsafeDetails by remember { mutableStateOf<SearchProviderInfo?>(null) }
    val scope = rememberCoroutineScope()

    // Locked providers need a Cloudflare challenge first, which the
    // providers screen handles; adult ones only show in NSFW mode.
    val choices = providerInfos
        .filter { it.cloudflareProtectionStatus != CloudflareProtectionStatus.Locked }
        .filter { nsfwMode || !it.isNsfw() }
        .sortedBy { it.name.lowercase() }
    val shown = choices
        .filter { category == Category.All || category in it.supportedCategories }
        .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    val categories = Category.entries.filter { nsfwMode || !it.isNSFW }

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
            text = stringResource(R.string.choose_providers_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                horizontal = MaterialTheme.spaces.large,
                vertical = MaterialTheme.spaces.small,
            ),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.choose_providers_filter_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spaces.large),
        )
        CategoryChipsRow(
            categories = categories,
            selectedCategory = category,
            onCategoryClick = { category = it },
            contentPadding = PaddingValues(
                horizontal = MaterialTheme.spaces.large,
            ),
            modifier = Modifier.padding(vertical = MaterialTheme.spaces.small),
        )

        LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
            if (shown.isEmpty() && providerInfos.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.choose_providers_none_match),
                        modifier = Modifier.padding(MaterialTheme.spaces.large),
                    )
                }
            }
            items(items = shown, key = { it.id }) { info ->
                val checked = info.id in selectedIds
                val toggle = { enable: Boolean ->
                    selectedIds = if (enable) selectedIds + info.id else selectedIds - info.id
                }
                SearchProviderListItem(
                    name = info.name,
                    url = info.url,
                    supportedCategories = info.supportedCategories,
                    origin = info.origin,
                    safety = info.safety,
                    protectionStatus = info.cloudflareProtectionStatus,
                    enabled = checked,
                    onEnable = toggle,
                    onUnlockProtection = {},
                    onShowUnsafeReason = { unsafeDetails = info },
                    modifier = Modifier.clickable { toggle(!checked) },
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.spaces.large),
        ) {
            Text(
                text = stringResource(R.string.choose_providers_selected_count, selectedIds.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                enabled = selectedIds.isNotEmpty(),
                onClick = {
                    scope.launch {
                        // Saving makes the host drop this sheet, which would
                        // cancel the scope before onChosen ran.
                        withContext(NonCancellable) {
                            providerManager.chooseProviders(selectedIds.toSet())
                            onChosen()
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.choose_providers_confirm))
            }
        }
    }

    unsafeDetails?.let { info ->
        val reason = (info.safety as? SearchProviderSafety.Unsafe)?.reason
        if (reason != null) {
            SearchProviderUnsafeDetailsDialog(
                onDismissRequest = { unsafeDetails = null },
                providerName = info.name,
                url = info.url,
                unsafeReason = stringResource(reason),
            )
        }
    }
}

private fun SearchProviderInfo.isNsfw(): Boolean =
    safety.isUnsafe() || supportedCategories.any { it.isNSFW }
