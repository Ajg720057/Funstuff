package com.funstuff.pricecheck.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.funstuff.pricecheck.data.HttpException
import com.funstuff.pricecheck.data.Matching
import com.funstuff.pricecheck.data.PriceBook
import com.funstuff.pricecheck.data.PriceRepository
import com.funstuff.pricecheck.data.PriceResult
import com.funstuff.pricecheck.data.Refine
import com.funstuff.pricecheck.data.SavedPrice
import com.funstuff.pricecheck.data.SearchOutcome
import com.funstuff.pricecheck.data.Settings
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PriceViewModel(app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)
    private val book = PriceBook(app)
    private val repo = PriceRepository(settings, book)

    var query by mutableStateOf("")
    var zip by mutableStateOf(settings.zip)
        private set
    var picked by mutableStateOf(settings.pickedStores)
        private set
    var showOtherStores by mutableStateOf(settings.showOtherStores)
        private set
    var recent by mutableStateOf(settings.recentSearches)
        private set
    var savedPrices by mutableStateOf(book.all())
        private set

    var loading by mutableStateOf(false)
        private set
    var outcome by mutableStateOf<SearchOutcome?>(null)
        private set

    /** "Narrow it down" options turned on for the current search (keys from [Refine]). */
    var refine by mutableStateOf(emptySet<String>())
        private set

    var krogerStatus by mutableStateOf(settings.krogerLocationName.ifBlank { null })
        private set
    var krogerChecking by mutableStateOf(false)
        private set

    private var searchJob: Job? = null

    fun search(q: String = query) {
        val term = q.trim()
        if (term.isEmpty() || zip.isBlank()) return
        query = term
        recent = (listOf(term) + recent.filterNot { it.equals(term, true) }).take(8)
        settings.recentSearches = recent
        searchJob?.cancel()
        refine = emptySet()
        searchJob = viewModelScope.launch {
            loading = true
            try {
                outcome = repo.search(term).let { o -> o.copy(groups = groupsFor(o.results)) }
            } finally {
                loading = false
            }
        }
    }

    fun clearResults() {
        searchJob?.cancel()
        loading = false
        outcome = null
        query = ""
        refine = emptySet()
    }

    fun toggleRefine(key: String) {
        refine = if (key in refine) refine - key else refine + key
        regroup()
    }

    fun clearRefine() {
        refine = emptySet()
        regroup()
    }

    private fun groupsFor(results: List<PriceResult>) =
        PriceRepository.group(Refine.filter(results, refine), picked, showOtherStores)

    fun updateZip(value: String) {
        zip = value.filter { it.isDigit() }.take(5)
        settings.zip = zip
    }

    fun togglePicked(store: String) {
        picked = if (store in picked) picked - store else picked + store
        settings.pickedStores = picked
        regroup()
    }

    fun updateShowOtherStores(v: Boolean) {
        showOtherStores = v
        settings.showOtherStores = v
        regroup()
    }

    private fun regroup() {
        val o = outcome ?: return
        outcome = o.copy(groups = groupsFor(o.results))
    }

    fun savePrice(store: String, item: String, price: Double, unit: String) {
        book.add(store, item, price, unit)
        savedPrices = book.all()
        val o = outcome ?: return
        val saved = savedPrices.last()
        if (!Matching.matches(saved.item, o.query)) return
        val r = PriceBook.toResult(saved, SimpleDateFormat("MMM d", Locale.US).format(Date(saved.savedAt)))
        val results = o.results.filterNot {
            it.source == r.source && it.store == r.store && it.name.equals(r.name, true)
        } + r
        outcome = o.copy(results = results, groups = groupsFor(results))
    }

    fun deleteSaved(p: SavedPrice) {
        book.remove(p.id)
        savedPrices = book.all()
    }

    fun saveKroger(id: String, secret: String) {
        settings.krogerClientId = id
        settings.krogerClientSecret = secret
        settings.krogerLocationId = ""
        krogerStatus = null
    }

    fun findMarianos() {
        viewModelScope.launch {
            krogerChecking = true
            krogerStatus = try {
                "Using " + repo.findMarianos()
            } catch (e: HttpException) {
                if (e.code == 400 || e.code == 401 || e.code == 403) "Kroger didn't accept that client ID and secret."
                else "Didn't work: Kroger answered ${e.code}."
            } catch (e: java.io.IOException) {
                "Didn't work: check your internet connection."
            } catch (e: Exception) {
                "Didn't work: " + (e.message ?: e.javaClass.simpleName)
            } finally {
                krogerChecking = false
            }
        }
    }
}
