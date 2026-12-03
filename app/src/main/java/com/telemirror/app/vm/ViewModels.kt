package com.telemirror.app.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.telemirror.app.TeleMirrorApp
import com.telemirror.app.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class AppViewModel(private val app: TeleMirrorApp) : ViewModel() {
    private val channelDao = app.db.channelDao()
    private val postDao = app.db.postDao()

    private val _search = MutableStateFlow("")
    val search: StateFlow<String> = _search

    val channels: StateFlow<List<Channel>> = channelDao.all()
        .combine(_search) { list, q ->
            if (q.isBlank()) list else list.filter {
                it.username.contains(q, true) || it.title.contains(q, true)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onSearch(q: String) { _search.value = q }

    private val _addLoading = MutableStateFlow(false)
    val addLoading: StateFlow<Boolean> = _addLoading
    private val _addError = MutableStateFlow<String?>(null)
    val addError: StateFlow<String?> = _addError
    fun clearAddError() { _addError.value = null }

    fun addChannel(rawInput: String, onDone: () -> Unit) {
        val username = normalizeUsername(rawInput) ?: run {
            _addError.value = "لینک یا آیدی معتبر نیست"
            return
        }
        viewModelScope.launch {
            _addLoading.value = true
            _addError.value = null
            val info = TeleMirrorApi.fetchChannelInfo(username)
            if (info == null) {
                _addLoading.value = false
                _addError.value = "کانال پیدا نشد یا در دسترس نیست"
                return@launch
            }
            channelDao.upsert(info)
            val posts = TeleMirrorApi.fetchPosts(username)
            if (posts.isNotEmpty()) postDao.insertAll(posts)
            _addLoading.value = false
            onDone()
        }
    }

    fun removeChannel(username: String) = viewModelScope.launch {
        channelDao.clearPosts(username)
        channelDao.delete(username)
    }

    fun postsFor(username: String): StateFlow<List<Post>> =
        postDao.byChannel(username)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing

    fun refreshChannel(username: String) = viewModelScope.launch {
        _refreshing.value = true
        val posts = TeleMirrorApi.fetchPosts(username)
        if (posts.isNotEmpty()) postDao.insertAll(posts)
        _refreshing.value = false
    }

    fun clearCache() = viewModelScope.launch { postDao.clearAll() }

    fun clearAll() = viewModelScope.launch {
        postDao.clearAll()
        channelDao.all().firstOrNull()?.forEach { channelDao.delete(it.username) }
    }

    private fun normalizeUsername(input: String): String? {
        var s = input.trim()
        if (s.isBlank()) return null
        s = s.removePrefix("https://").removePrefix("http://")
            .removePrefix("t.me/").removePrefix("telegram.me/")
            .removePrefix("@").removePrefix("s/")
        s = s.substringBefore('/').substringBefore('?')
        return if (s.matches(Regex("^[A-Za-z0-9_]{4,32}$"))) s else null
    }
}

class TeleRoxyViewModel(private val app: TeleMirrorApp) : ViewModel() {
    private val dao = app.db.dnsDao()

    val configs: StateFlow<List<DnsConfig>> = dao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning
    private val _progress = MutableStateFlow("")
    val progress: StateFlow<String> = _progress

    fun scan() = viewModelScope.launch {
        _scanning.value = true
        _progress.value = "در حال اسکن DNSها..."
        val results = TeleRoxyEngine.scanAll()
        results.forEach { dao.upsert(it) }
        _progress.value = "${results.size} DNS موفق ذخیره شد"
        _scanning.value = false
    }

    fun testCustom(address: String) = viewModelScope.launch {
        _scanning.value = true
        _progress.value = "در حال تست $address..."
        val cfg = TeleRoxyEngine.testDns(address.trim(), "Custom")
        if (cfg != null) {
            dao.upsert(cfg)
            _progress.value = "✅ $address تأیید شد"
        } else {
            _progress.value = "❌ $address ناموفق"
        }
        _scanning.value = false
    }

    fun activate(config: DnsConfig) = viewModelScope.launch {
        dao.deactivateAll()
        dao.activate(config.dnsAddress)
        NetworkConfig.activeDns = config.dnsAddress
        _progress.value = "DNS فعال شد: ${config.dnsAddress}"
    }

    fun deactivate() = viewModelScope.launch {
        dao.deactivateAll()
        NetworkConfig.activeDns = null
        _progress.value = "اتصال عادی فعال شد"
    }

    fun delete(config: DnsConfig) = viewModelScope.launch {
        dao.delete(config.dnsAddress)
        if (config.active) NetworkConfig.activeDns = null
    }

    fun importCode(code: String) = viewModelScope.launch {
        val dns = TeleRoxyEngine.parseImportCode(code)
        if (dns == null) { _progress.value = "کد نامعتبر"; return@launch }
        testCustom(dns)
    }
}
