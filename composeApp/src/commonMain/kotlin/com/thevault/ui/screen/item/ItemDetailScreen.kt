package com.thevault.ui.screen.item

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thevault.domain.model.Components
import com.thevault.domain.model.ItemStatus
import com.thevault.domain.model.PriceGrade
import com.thevault.domain.model.PricePoint
import com.thevault.domain.model.priceGrade
import com.thevault.domain.usecase.GetPriceHistoryUseCase
import com.thevault.domain.usecase.ObservePriceSnapshotsUseCase
import com.thevault.ui.component.CopyPanel
import com.thevault.ui.component.CopyPurchase
import com.thevault.ui.component.DeleteConfirmDialog
import com.thevault.ui.component.DetailButtons
import com.thevault.ui.component.DetailHeader
import com.thevault.ui.component.DetailTopBar
import com.thevault.ui.component.LoadingBox
import com.thevault.ui.component.MarketSection
import com.thevault.ui.component.MenuEntry
import com.thevault.ui.component.PricePaidDialog
import com.thevault.ui.component.StatusDialog
import com.thevault.ui.component.chartReference
import com.thevault.ui.component.label
import com.thevault.ui.component.needsDetails
import com.thevault.ui.component.photoMenuEntries
import com.thevault.ui.screen.collection.CollectionEntry
import com.thevault.ui.screen.collection.ItemActions
import com.thevault.ui.screen.collection.ItemKind
import com.thevault.ui.screen.collection.ItemPhotos
import com.thevault.ui.screen.collection.ValueSource
import com.thevault.ui.screen.collection.VaultEntriesSource
import com.thevault.ui.screen.collection.localHistory
import com.thevault.ui.screen.collection.mergeHistory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

/**
 * UI state of a console or accessory detail.
 *
 * @property entry Item, null while loading or once deleted.
 * @property grade Grade shown in the « Cote eBay » section.
 * @property deleted Whether the item was deleted.
 * @property history Price history (backend completed with local snapshots), oldest first.
 */
data class ItemDetailUiState(
    val entry: CollectionEntry? = null,
    val grade: PriceGrade = PriceGrade.CIB,
    val deleted: Boolean = false,
    val history: List<PricePoint> = emptyList(),
)

/** ViewModel of a console or accessory detail. */
class ItemDetailViewModel(
    source: VaultEntriesSource,
    private val actions: ItemActions,
    private val photos: ItemPhotos,
    observeSnapshots: ObservePriceSnapshotsUseCase,
    private val getHistory: GetPriceHistoryUseCase,
) : ViewModel() {
    private val target = MutableStateFlow<Pair<ItemKind, String>?>(null)
    private val grade = MutableStateFlow<PriceGrade?>(null)
    private val deleted = MutableStateFlow(false)
    private val remoteHistory = MutableStateFlow<List<PricePoint>>(emptyList())

    /** Observable UI state. */
    val uiState: StateFlow<ItemDetailUiState> =
        combine(source.entries(), target, grade, deleted) { all, t, g, d ->
            val entry = t?.let { (kind, id) -> all.find { it.kind == kind && it.id == id } }
            ItemDetailUiState(entry, g ?: entry?.condition?.priceGrade ?: PriceGrade.CIB, d)
        }.combine(observeSnapshots()) { s, snaps ->
            s.copy(
                history =
                    localHistory(
                        s.entry
                            ?.id
                            ?.let { snaps[it] }
                            .orEmpty(),
                    ),
            )
        }.combine(remoteHistory) { s, remote -> s.copy(history = mergeHistory(remote, s.history)) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ItemDetailUiState())

    /** Shows the item [id] of [kind] and loads its price history. */
    fun load(
        kind: ItemKind,
        id: String,
    ) {
        if (target.value == kind to id) return
        target.value = kind to id
        remoteHistory.value = emptyList()
        viewModelScope.launch { remoteHistory.value = getHistory(id) }
    }

    /** Shows the quote of [value]. */
    fun onGradeSelected(value: PriceGrade) {
        grade.value = value
    }

    /** Changes the status. */
    fun setStatus(status: ItemStatus) {
        val (kind, id) = target.value ?: return
        viewModelScope.launch { actions.setStatus(kind, id, status) }
    }

    /** Changes the price paid. */
    fun setPurchasePrice(price: Double?) {
        val (kind, id) = target.value ?: return
        viewModelScope.launch { actions.setPurchasePrice(kind, id, price) }
    }

    /** Ticks or unticks a part of the copy; the completeness follows. */
    fun setComponents(components: Components) {
        val (kind, id) = target.value ?: return
        viewModelScope.launch { actions.editDetails(kind, listOf(id)) { it.copy(components = components) } }
    }

    /** Makes [uri] the photo of the item. */
    fun setPhoto(uri: String) {
        val (_, id) = target.value ?: return
        viewModelScope.launch { photos.set(id, uri) }
    }

    /** Removes the photo of the item: the catalogue cover is shown again. */
    fun removePhoto() {
        val (_, id) = target.value ?: return
        viewModelScope.launch { photos.remove(id) }
    }

    /** Deletes the item. */
    fun delete() {
        val (kind, id) = target.value ?: return
        viewModelScope.launch {
            photos.remove(id)
            actions.delete(kind, id)
            deleted.value = true
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/**
 * Console or accessory detail.
 *
 * @param kind Console or accessory.
 * @param id Item identifier.
 * @param onBack Back navigation.
 * @param onEdit Opens the form.
 * @param viewModel Screen ViewModel.
 */
@Composable
fun ItemDetailScreen(
    kind: ItemKind,
    id: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    viewModel: ItemDetailViewModel = koinViewModel(),
) {
    LaunchedEffect(kind, id) { viewModel.load(kind, id) }
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }
    var statusDialog by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }
    var priceDialog by remember { mutableStateOf(false) }
    val entry = state.entry ?: return LoadingBox()
    val photoMenu = photoMenuEntries(entry.hasPhoto, viewModel::setPhoto, viewModel::removePhoto)
    if (statusDialog) {
        StatusDialog(entry.status, {
            viewModel.setStatus(it)
            statusDialog = false
            if (it.needsDetails) onEdit()
        }, { statusDialog = false })
    }
    if (priceDialog) {
        PricePaidDialog(entry.purchasePrice, {
            viewModel.setPurchasePrice(it)
            priceDialog = false
        }, { priceDialog = false })
    }
    if (deleteDialog) {
        DeleteConfirmDialog(entry.title, {
            deleteDialog = false
            viewModel.delete()
        }, { deleteDialog = false })
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DetailTopBar(
            onBack,
            caption = entry.status.label,
            menu =
                listOf(
                    MenuEntry("Modifier", onClick = onEdit),
                    MenuEntry("Changer le statut", onClick = { statusDialog = true }),
                ) + photoMenu + MenuEntry("Supprimer", destructive = true, onClick = { deleteDialog = true }),
            onCaption = { statusDialog = true },
        )
        val credits = listOf(entry.manufacturer.label, entry.subtype).filter { it.isNotBlank() && it != "Autres" }.joinToString(" · ")
        DetailHeader(
            entry.title,
            entry.platform,
            entry.region,
            entry.details.regionVariant,
            entry.coverUrl,
            credits,
            fromIgdb = false,
            photoMenu = photoMenu,
            hasPhoto = entry.hasPhoto,
        )
        CopyPanel(
            entry.details,
            CopyPurchase(
                entry.purchasePrice,
                entry.acquiredAt,
                entry.value,
                entry.valueSource == ValueSource.UsIndicative,
                entry.addedAt,
            ),
            onEditPrice = { priceDialog = true },
            onComponents = viewModel::setComponents,
        )
        MarketSection(
            entry.quotes,
            state.grade,
            state.history,
            viewModel::onGradeSelected,
            entry.usPrice,
            chartReference(entry.status, entry.details, entry.purchasePrice, state.grade),
            search = "${entry.title} ${entry.platform}".trim(),
            hasOwnValue = entry.valueSource == ValueSource.Manual,
            onEstimate = onEdit,
        )
        DetailButtons(entry.status == ItemStatus.WISHLIST, { viewModel.setStatus(ItemStatus.OWNED) }, onEdit)
    }
}
