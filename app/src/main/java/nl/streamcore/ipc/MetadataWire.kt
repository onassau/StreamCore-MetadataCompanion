package nl.streamcore.ipc

/** Identical wire source in both independent APKs. Only primitive Bundle fields / bounded JSON. */
object MetadataWire {
    const val VERSION=2
    const val SERVICE="nl.streamcore.action.METADATA_SERVICE"
    const val SETUP="nl.streamcore.action.METADATA_SETUP"
    const val STATUS=1
    const val SEARCH=2
    const val DETAILS=3
    const val ARTWORK=4
    const val CANCEL=5
    const val PREFETCH=6
    const val REFRESH=7
    // Independently authorized, optional extras capability. Legacy STATUS remains unchanged.
    const val EXTRAS_STATUS=8
    const val POSTER_EVENT=101
    const val MAX_PREFETCH=20
    const val RESPONSE=100
    const val OK="ok"
    const val UNPAIRED="unpaired"
    const val SETUP_REQUIRED="setup_required"
    const val INCOMPATIBLE="incompatible"
    const val INVALID="invalid"
    const val BUSY="busy"
    const val EXPIRED="expired"
    const val REJECTED="rejected"
    const val RATE_LIMIT="rate_limit"
    const val FAILED="failed"
    const val CANCELLED="cancelled"
    const val MAX_CANDIDATES=20
    const val MAX_CANDIDATE_JSON=32*1024
    const val MAX_IMAGE=96*1024
    const val SESSION_MS=5*60*1000L
    // Optional response fields; compatible with existing v2 peers. Missing means unknown.
    const val API_INTERVAL="apiIntervalMs"
    const val API_ATTEMPTS="apiAttempts"
    const val API_REMAINING="apiRemaining"
    const val API_LAST_STATUS="apiLastStatus"
    const val API_COOLDOWN="apiCooldownSeconds"
    const val CAPABILITIES="search,details,artwork,cancel,prefetch,refresh"
    fun validId(value:String?)=value!=null && value.matches(Regex("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}"))
}
