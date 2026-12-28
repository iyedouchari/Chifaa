package com.example.chifaa.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.room.Room
import com.example.chifaa.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.*
import java.text.SimpleDateFormat
import java.util.*

fun JSONArray.rows() = List(length()) { getJSONObject(it) }
fun today() = SimpleDateFormat("yyyy-MM-dd",Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
fun published(items: List<JSONObject>): List<JSONObject> {
    val now = today()
    val format = SimpleDateFormat("yyyy-MM-dd",Locale.US).apply { isLenient = false }
    fun valid(date:String) = date.length==10 && runCatching { format.format(format.parse(date)!!) == date }.getOrDefault(false)
    val eligible = items.filter { it.optString("language") in listOf("French","MSA","Darija") && it.optString("approval_status") == "Clinically approved" &&
        valid(it.optString("expiry_date")) && it.optString("expiry_date") >= now &&
        valid(it.optString("review_date")) && it.optString("review_date") <= now }
    return eligible.filter { old -> eligible.none { it.getString("content_id") == old.optString("superseded_by") } }
}
data class Listing(val items: List<JSONObject> = emptyList(), val offline: Boolean = false)
class PatientRepository(val api: ChifaaApi, private val cache: PublicCache.Documents) {
    private fun bucket(path: String) = BuildConfig.CHIFAA_API_URL + path
    private fun read(path: String): List<JSONObject> {
        val payload=cache.read(bucket(path)) ?: return emptyList()
        return if(payload.startsWith("[")) JSONArray(payload).rows()
            else JSONObject(payload).getJSONArray("items").rows()
    }
    private fun save(path: String, items: List<JSONObject>, refreshed:Boolean=false) {
        val syncTime=if(refreshed) System.currentTimeMillis() else cache.read(bucket(path))
            ?.takeIf { it.startsWith("{") }?.let { JSONObject(it).optLong("synced_at") } ?: 0L
        require(path in listOf("/library","/directory"))
        cache.put(PublicCache.Entry().apply { bucket = this@PatientRepository.bucket(path); payload = JSONObject()
            .put("items",JSONArray(items)).put("synced_at",syncTime).toString() })
    }
    suspend fun list(path: String, token: String) = withContext(Dispatchers.IO) {
        require(path in listOf("/library","/directory"))
        val stored = read(path)
        val live = try { api.request(path,token=token).getJSONArray("items").rows() }
            catch (e: java.io.IOException) { if (stored.isEmpty()) throw e else null }
        val items = live ?: stored
        if (path == "/directory") {
            if (live != null) save(path,live,true)
            Listing(items,live == null)
        } else {
            val valid = published(items)
            save(path,valid.filter { item -> stored.any { it.getString("content_id")==item.getString("content_id") } },live!=null)
            Listing(valid,live == null)
        }
    }
    suspend fun viewed(item: JSONObject) = withContext(Dispatchers.IO) {
        save("/library",published((listOf(item)+read("/library")).distinctBy { it.getString("content_id") }))
    }
}
class PatientViewModel(app: Application): AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app,PublicCache::class.java,"chifaa-public").build()
    val repository = PatientRepository(ChifaaApi(),db.documents())
    private val listings = listOf("/library","/directory").associateWith { MutableStateFlow(Listing()) }
    fun listing(path:String) = listings.getValue(path).asStateFlow()
    suspend fun load(path: String,token: String) {
        val current=listings.getValue(path)
        current.value = Listing()
        current.value = repository.list(path,token)
    }
    override fun onCleared() { db.close() }
}