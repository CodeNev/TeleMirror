package com.telemirror.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.xbill.DNS.ARecord
import org.xbill.DNS.DClass          // ✅ DClass به جای DnsClass
import org.xbill.DNS.Message
import org.xbill.DNS.Name
import org.xbill.DNS.Record
import org.xbill.DNS.Section
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.net.InetAddress
import java.time.Duration
import java.util.concurrent.TimeUnit

// ═══════════════ Models ═══════════════
@Entity(tableName = "channels")
data class Channel(
    @PrimaryKey val username: String,
    val title: String,
    val avatarUrl: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "posts")
data class Post(
    @PrimaryKey val id: String,
    val channelUsername: String,
    val postId: Long,
    val text: String?,
    val imageUrl: String?,
    val videoUrl: String?,
    val dateMillis: Long,
    val views: Int
)

@Entity(tableName = "dns_configs")
data class DnsConfig(
    @PrimaryKey val dnsAddress: String,
    val label: String,
    val latencyMs: Long,
    val active: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val shareCode: String get() = "TeleRoxy://?DNS=$dnsAddress***"
}

// ═══════════════ DAOs ═══════════════
@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY addedAt DESC") fun all(): Flow<List<Channel>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: Channel)
    @Query("DELETE FROM channels WHERE username = :u") suspend fun delete(u: String)
    @Query("DELETE FROM posts WHERE channelUsername = :u") suspend fun clearPosts(u: String)
}

@Dao
interface PostDao {
    @Query("SELECT * FROM posts WHERE channelUsername = :u ORDER BY dateMillis ASC")
    fun byChannel(u: String): Flow<List<Post>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(posts: List<Post>)
    @Query("DELETE FROM posts") suspend fun clearAll()
}

@Dao
interface DnsDao {
    @Query("SELECT * FROM dns_configs ORDER BY latencyMs ASC") fun all(): Flow<List<DnsConfig>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: DnsConfig)
    @Query("DELETE FROM dns_configs WHERE dnsAddress = :d") suspend fun delete(d: String)
    @Query("UPDATE dns_configs SET active = 0") suspend fun deactivateAll()
    @Query("UPDATE dns_configs SET active = 1 WHERE dnsAddress = :d") suspend fun activate(d: String)
    @Query("SELECT * FROM dns_configs WHERE active = 1 LIMIT 1") suspend fun active(): DnsConfig?
}

// ═══════════════ Database ═══════════════
@Database(entities = [Channel::class, Post::class, DnsConfig::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao
    abstract fun postDao(): PostDao
    abstract fun dnsDao(): DnsDao
    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(ctx: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "telemirror.db")
                .fallbackToDestructiveMigration().build().also { INSTANCE = it }
        }
    }
}

// ═══════════════ Network / TeleRoxy DNS ═══════════════
object NetworkConfig {
    private var _activeDns: String? = null
    private var _client: OkHttpClient? = null

    var activeDns: String?
        get() = _activeDns
        set(value) { _activeDns = value; _client = null }

    val client: OkHttpClient
        get() = _client ?: synchronized(this) { _client ?: create().also { _client = it } }

    fun create(): OkHttpClient {
        val b = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
        _activeDns?.let { b.dns(CustomDnsResolver(it)) }
        return b.build()
    }
}

/**
 * Resolver اختصاصی TeleRoxy — سازگار با dnsjava 3.x.
 * از SimpleResolver.send(Message) استفاده می‌کند (API عمومی) و هیچ حالت سراسری‌ای تغییر نمی‌دهد.
 * در صورت خطا، به Dns.SYSTEM برمی‌گردد تا درخواست متوقف نشود.
 */
class CustomDnsResolver(private val server: String) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        return try {
            val resolver = SimpleResolver(server)
            resolver.timeout = Duration.ofSeconds(5)

            val fqdn = if (hostname.endsWith(".")) hostname else "$hostname."
            val name = Name.fromString(fqdn)
            // ✅ استفاده از DClass.IN به جای DnsClass.IN
            val query = Message.newQuery(Record.newRecord(name, Type.A, DClass.IN))

            val response = resolver.send(query)
            val addrs = response.getSection(Section.ANSWER)
                .filterIsInstance<ARecord>()
                .mapNotNull { it.address }

            if (addrs.isEmpty()) Dns.SYSTEM.lookup(hostname) else addrs
        } catch (_: Exception) {
            Dns.SYSTEM.lookup(hostname)
        }
    }
}

// ═══════════════ TeleMirror API ═══════════════
object TeleMirrorApi {
    private const val GH_BACKUP = "https://raw.githubusercontent.com/sartoopjj/thefeed/main/data"

    suspend fun fetchChannelInfo(username: String): Channel? = withContext(Dispatchers.IO) {
        try {
            val html = httpGet("https://t.me/$username")
            val doc = Jsoup.parse(html)
            val title = doc.selectFirst("meta[property=og:title]")?.attr("content")
                ?: doc.selectFirst(".tgme_page_title")?.text() ?: "@$username"
            val avatar = doc.selectFirst("meta[property=og:image]")?.attr("content")
            Channel(username = username, title = title.trim(), avatarUrl = avatar)
        } catch (e: Exception) { null }
    }

    suspend fun fetchPosts(username: String): List<Post> = withContext(Dispatchers.IO) {
        val web = try { parseWeb(username) } catch (e: Exception) { emptyList() }
        if (web.isNotEmpty()) return@withContext web
        try { parseBackup(username) } catch (e: Exception) { emptyList() }
    }

    private fun httpGet(url: String): String {
        val req = Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36")
            .build()
        return NetworkConfig.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            resp.body?.string() ?: ""
        }
    }

    private fun parseWeb(username: String): List<Post> {
        val html = httpGet("https://t.me/s/$username")
        val doc = Jsoup.parse(html)
        val wrappers = doc.select(".tgme_widget_message_wrap")
        val out = ArrayList<Post>(wrappers.size)
        for (wrap in wrappers) {
            val msg = wrap.selectFirst(".tgme_widget_message") ?: continue
            val postId = msg.attr("data-post").substringAfterLast('/').toLongOrNull() ?: continue
            val text = msg.selectFirst(".tgme_widget_message_text")?.wholeText()?.trim()
            val style = msg.selectFirst(".tgme_widget_message_photo_wrap")?.attr("style")
            val imageUrl = style?.let {
                Regex("url\\(['\"]?(.*?)['\"]?\\)").find(it)?.groupValues?.getOrNull(1)
            }
            val videoUrl = msg.selectFirst("video")?.attr("src")?.ifBlank { null }
            val dateStr = msg.selectFirst("time")?.attr("datetime")
            val dateMillis = parseIsoDate(dateStr)
            val views = parseViews(msg.selectFirst(".tgme_widget_message_views")?.text())
            if (text != null || imageUrl != null || videoUrl != null) {
                out += Post("$username/$postId", username, postId, text, imageUrl, videoUrl, dateMillis, views)
            }
        }
        return out
    }

    private fun parseBackup(username: String): List<Post> {
        val json = httpGet("$GH_BACKUP/$username.json")
        return try {
            val arr = org.json.JSONArray(json)
            val out = ArrayList<Post>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pid = o.optLong("id", (i + 1).toLong())
                out += Post(
                    id = "$username/$pid", channelUsername = username, postId = pid,
                    text = o.optString("text", null),
                    imageUrl = o.optString("image", null)?.ifBlank { null },
                    videoUrl = o.optString("video", null)?.ifBlank { null },
                    dateMillis = o.optLong("date", System.currentTimeMillis()),
                    views = o.optInt("views", 0)
                )
            }
            out
        } catch (_: Exception) { emptyList() }
    }

    private fun parseIsoDate(s: String?): Long = try {
        if (s.isNullOrBlank()) System.currentTimeMillis()
        else java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli()
    } catch (_: Exception) { System.currentTimeMillis() }

    private fun parseViews(s: String?): Int {
        if (s.isNullOrBlank()) return 0
        val clean = s.replace("\u200C", "").replace(" ", "").trim()
        return when {
            clean.endsWith("K", true) -> (clean.dropLast(1).toDoubleOrNull()?.times(1000))?.toInt() ?: 0
            clean.endsWith("M", true) -> (clean.dropLast(1).toDoubleOrNull()?.times(1_000_000))?.toInt() ?: 0
            else -> clean.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}

// ═══════════════ TeleRoxy Engine ═══════════════
object TeleRoxyEngine {
    val SUGGESTED = listOf(
        "1.1.1.1" to "Cloudflare",
        "8.8.8.8" to "Google",
        "9.9.9.9" to "Quad9",
        "1.0.0.1" to "Cloudflare 2",
        "8.8.4.4" to "Google 2",
        "208.67.222.222" to "OpenDNS",
        "185.51.200.2" to "Shecan",
        "178.22.122.100" to "Shecan 2",
        "10.202.10.202" to "403.online",
        "10.202.10.102" to "403.online 2"
    )

    private val PROBE_URLS = listOf(
        "https://raw.githubusercontent.com/ircfspace/teleMirror/main/README.md",
        "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=fa&dt=t&q=hi"
    )

    suspend fun testDns(address: String, label: String): DnsConfig? = withContext(Dispatchers.IO) {
        val resolveLatency = runCatching {
            val t0 = System.currentTimeMillis()
            CustomDnsResolver(address).lookup("raw.githubusercontent.com")
            System.currentTimeMillis() - t0
        }.getOrNull() ?: return@withContext null

        val client = NetworkConfig.create().newBuilder()
            .dns(CustomDnsResolver(address))
            .callTimeout(8, TimeUnit.SECONDS)
            .build()

        var reachable = 0
        for (url in PROBE_URLS) {
            try {
                val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
                if (client.newCall(req).execute().use { it.isSuccessful }) reachable++
            } catch (_: Exception) { }
        }
        if (reachable < PROBE_URLS.size) return@withContext null

        DnsConfig(dnsAddress = address, label = label, latencyMs = resolveLatency, active = false)
    }

    suspend fun scanAll(): List<DnsConfig> = withContext(Dispatchers.IO) {
        SUGGESTED.mapNotNull { (dns, label) -> testDns(dns, label) }
    }

    fun parseImportCode(code: String): String? {
        val m = Regex("""DNS=([0-9a-zA-Z\.\-]+)""").find(code) ?: return null
        return m.groupValues[1]
    }
}
