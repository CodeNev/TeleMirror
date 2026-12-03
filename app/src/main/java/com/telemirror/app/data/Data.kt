package com.telemirror.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.room.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.xbill.DNS.ARecord
import org.xbill.DNS.DClass
import org.xbill.DNS.Message
import org.xbill.DNS.Name
import org.xbill.DNS.Record
import org.xbill.DNS.Section
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.net.InetAddress
import java.security.MessageDigest
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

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
    val shareCode: String get() = "TeleRoxy://?DNS=$dnsAddress"
}

@Entity(tableName = "saved_note")
data class SavedNote(
    @PrimaryKey val id: Int = 1,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

// ═══════════════ DAOs ═══════════════
@Dao interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY addedAt DESC") fun all(): Flow<List<Channel>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: Channel)
    @Query("DELETE FROM channels WHERE username = :u") suspend fun delete(u: String)
    @Query("DELETE FROM posts WHERE channelUsername = :u") suspend fun clearPosts(u: String)
}

@Dao interface PostDao {
    @Query("SELECT * FROM posts WHERE channelUsername = :u ORDER BY dateMillis ASC")
    fun byChannel(u: String): Flow<List<Post>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(posts: List<Post>)
    @Query("DELETE FROM posts") suspend fun clearAll()
}

@Dao interface DnsDao {
    @Query("SELECT * FROM dns_configs ORDER BY latencyMs ASC") fun all(): Flow<List<DnsConfig>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: DnsConfig)
    @Query("DELETE FROM dns_configs WHERE dnsAddress = :d") suspend fun delete(d: String)
    @Query("UPDATE dns_configs SET active = 0") suspend fun deactivateAll()
    @Query("UPDATE dns_configs SET active = 1 WHERE dnsAddress = :d") suspend fun activate(d: String)
    @Query("SELECT * FROM dns_configs WHERE active = 1 LIMIT 1") suspend fun active(): DnsConfig?
}

@Dao interface SavedNoteDao {
    @Query("SELECT * FROM saved_note WHERE id = 1 LIMIT 1") fun get(): Flow<SavedNote?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(n: SavedNote)
    @Query("DELETE FROM saved_note") suspend fun clear()
}

// ═══════════════ Database ═══════════════
@Database(
    entities = [Channel::class, Post::class, DnsConfig::class, SavedNote::class],
    version = 2, exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao
    abstract fun postDao(): PostDao
    abstract fun dnsDao(): DnsDao
    abstract fun savedNoteDao(): SavedNoteDao
    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(ctx: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "telemirror.db")
                .fallbackToDestructiveMigration().build().also { INSTANCE = it }
        }
    }
}

// ═══════════════ Prefs (Theme + Lock) ═══════════════
object Prefs {
    private lateinit var sp: SharedPreferences
    fun init(ctx: Context) { sp = ctx.getSharedPreferences("tm_prefs", Context.MODE_PRIVATE) }

    // Theme
    fun theme(): String = sp.getString("theme", "green") ?: "green"
    fun setTheme(k: String) = sp.edit().putString("theme", k).apply()

    // Lock
    fun lockEnabled(): Boolean = sp.getBoolean("lock_enabled", false)
    fun setLockEnabled(v: Boolean) = sp.edit().putBoolean("lock_enabled", v).apply()
    fun pinHash(): String? = sp.getString("pin_hash", null)
    fun setPinHash(h: String?) {
        if (h == null) sp.edit().remove("pin_hash").apply()
        else sp.edit().putString("pin_hash", h).apply()
    }
    fun hashPin(pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(pin.toByteArray()).joinToString("") { "%02x".format(it) }
    }
    fun verifyPin(pin: String): Boolean = pinHash() == hashPin(pin)
}

// ═══════════════ Network + TeleRoxy DNS ═══════════════
object NetworkConfig {
    private var _activeDns: String? = null
    private var _client: OkHttpClient? = null

    var activeDns: String?
        get() = _activeDns
        set(v) { _activeDns = v; _client = null }

    val client: OkHttpClient
        get() = _client ?: synchronized(this) { _client ?: create().also { _client = it } }

    fun create(): OkHttpClient {
        val b = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
        _activeDns?.let { b.dns(CustomDnsResolver(it)) }
        return b.build()
    }
}

class CustomDnsResolver(private val server: String) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        return try {
            val resolver = SimpleResolver(server).apply { timeout = Duration.ofSeconds(6) }
            val name = Name.fromString(if (hostname.endsWith(".")) hostname else "$hostname.")
            val query = Message.newQuery(Record.newRecord(name, Type.A, DClass.IN))
            val addrs = resolver.send(query).getSection(Section.ANSWER)
                .filterIsInstance<ARecord>().mapNotNull { it.address }
            if (addrs.isEmpty()) Dns.SYSTEM.lookup(hostname) else addrs
        } catch (e: Exception) {
            Log.w("TeleRoxy", "DNS $server failed for $hostname: ${e.message}")
            Dns.SYSTEM.lookup(hostname)
        }
    }
}

// ═══════════════ TeleMirror API ═══════════════
object TeleMirrorApi {
    private const val TAG = "TeleMirrorApi"
    private const val GH_BACKUP = "https://raw.githubusercontent.com/sartoopjj/thefeed/main/data"

    // هدرهای واقعی مرورگر — برای جلوگیری از بلاک شدن توسط Telegram
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36"

    private fun request(url: String): Request =
        Request.Builder().url(url)
            .header("User-Agent", UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Cache-Control", "no-cache")
            .header("Pragma", "no-cache")
            .header("Referer", "https://t.me/")
            .header("Sec-Fetch-Dest", "document")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
            .header("Upgrade-Insecure-Requests", "1")
            .build()

    private fun httpGet(url: String): String {
        val resp = NetworkConfig.client.newCall(request(url)).execute()
        resp.use {
            if (!it.isSuccessful) error("HTTP ${it.code}")
            return it.body?.string() ?: ""
        }
    }

    /**
     * تلاش برای دریافت اطلاعات کانال با چند استراتژی.
     * خروجی Result برای پیام خطای دقیق.
     */
    suspend fun fetchChannelInfo(username: String): Result<Channel> = withContext(Dispatchers.IO) {
        val urls = listOf(
            "https://t.me/$username",
            "https://t.me/s/$username"
        )
        var lastError: Throwable? = null
        for (u in urls) {
            try {
                val html = httpGet(u)
                if (html.isBlank()) { lastError = Exception("پاسخ خالی از $u"); continue }
                val doc = Jsoup.parse(html)
                val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
                    ?: doc.selectFirst(".tgme_page_title")?.text()?.trim()
                    ?: doc.selectFirst(".tgme_channel_info_header_title")?.text()?.trim()
                val avatar = doc.selectFirst("meta[property=og:image]")?.attr("content")
                    ?: doc.selectFirst(".tgme_page_photo_image img")?.attr("src")
                val hasError = doc.selectFirst(".tgme_page_error") != null
                if (hasError) { lastError = Exception("کانال خصوصی یا ناموجود"); continue }
                if (title.isNullOrBlank()) { lastError = Exception("عنوان کانال پیدا نشد"); continue }
                return@withContext Result.success(
                    Channel(username = username, title = title, avatarUrl = avatar)
                )
            } catch (e: UnknownHostException) {
                lastError = Exception("DNS نمی‌تواند t.me را resolve کند.\nیک DNS در TeleRoxy فعال کنید.")
            } catch (e: SocketTimeoutException) {
                lastError = Exception("اتصال به t.me تایم‌اوت شد.\nممکن است ISP دسترسی را بلاک کرده باشد.")
            } catch (e: SSLException) {
                lastError = Exception("SSL/SNI مسدود است.\nDNS تنها مشکل را حل نمی‌کند — به VPN نیاز دارید.")
            } catch (e: Exception) {
                lastError = Exception("خطا: ${e.message ?: "نامشخص"}")
                Log.e(TAG, "fetchChannelInfo($u)", e)
            }
        }
        Result.failure(lastError ?: Exception("نامشخص"))
    }

    suspend fun fetchPosts(username: String): List<Post> = withContext(Dispatchers.IO) {
        // 1) Telegram Web
        try {
            val posts = parseWeb(username)
            if (posts.isNotEmpty()) return@withContext posts
        } catch (e: Exception) {
            Log.w(TAG, "parseWeb failed: ${e.message}")
        }
        // 2) GitHub Backup
        try {
            val posts = parseBackup(username)
            if (posts.isNotEmpty()) return@withContext posts
        } catch (e: Exception) {
            Log.w(TAG, "parseBackup failed: ${e.message}")
        }
        emptyList()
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
                ?: msg.selectFirst(".tgme_widget_message_video_player")?.attr("data-src")?.ifBlank { null }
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

    /** تست تشخیصی — از Settings اجرا می‌شود */
    suspend fun diagnose(): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        sb.appendLine("DNS فعال: ${NetworkConfig.activeDns ?: "سیستم"}")
        sb.appendLine()
        val tests = listOf(
            "t.me/telegram" to "https://t.me/telegram",
            "GitHub" to "https://raw.githubusercontent.com/ircfspace/teleMirror/main/README.md",
            "Google Translate" to "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=fa&dt=t&q=hi"
        )
        for ((name, url) in tests) {
            try {
                val t0 = System.currentTimeMillis()
                val body = httpGet(url)
                val dt = System.currentTimeMillis() - t0
                sb.appendLine("✅ $name — ${dt}ms (${body.length}B)")
            } catch (e: Exception) {
                sb.appendLine("❌ $name — ${e.message}")
            }
        }
        sb.toString()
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
            .callTimeout(8, TimeUnit.SECONDS).build()

        var reachable = 0
        for (url in PROBE_URLS) {
            try {
                if (client.newCall(Request.Builder().url(url)
                        .header("User-Agent", "Mozilla/5.0").build())
                        .execute().use { it.isSuccessful }) reachable++
            } catch (_: Exception) { }
        }
        if (reachable < PROBE_URLS.size) return@withContext null
        DnsConfig(dnsAddress = address, label = label, latencyMs = resolveLatency, active = false)
    }

    suspend fun scanAll(): List<DnsConfig> = withContext(Dispatchers.IO) {
        SUGGESTED.mapNotNull { (dns, label) -> testDns(dns, label) }
    }

    fun parseImportCode(code: String): String? =
        Regex("""DNS=([0-9a-zA-Z\.\-]+)""").find(code)?.groupValues?.get(1)
}
