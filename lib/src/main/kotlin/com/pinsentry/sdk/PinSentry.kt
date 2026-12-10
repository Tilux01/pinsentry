package com.pinsentry.sdk

import android.content.Context
import java.util.Collections

class PinSentry private constructor(context: Context, private val config: PinSentryConfig) {
    private val context: Context = context.applicationContext
    private val store: PinStore = PinStore.load(this.context, config.assetName)
    private val log: EventLog = EventLog(config.logCapacity)
    private val simulationsSet = LinkedHashSet<String>()
    private val engine: RiskEngine = RiskEngine(this.context, store, simulationsSet)
    @Volatile
    private var currentReport: RiskReport = engine.evaluate()

    init {
        log.record("SYSTEM", "INIT", "PinSentry initialised with ${store.all().size} pin set(s)")
        log.record("SYSTEM", "BASELINE", currentReport.summary())
    }

    fun config(): PinSentryConfig = config

    fun pins(): PinStore = store

    fun events(): EventLog = log

    fun report(): RiskReport = currentReport

    fun refresh(): RiskReport {
        val next = engine.evaluate()
        currentReport = next
        log.record("CONTEXT", "RESCAN", next.summary())
        return next
    }

    fun policy(): SecurityPolicy = SecurityPolicy.forLevel(currentReport.level)

    fun network(): SecureNetwork = SecureNetwork(
        log,
        object : SecureNetwork.PolicySource {
            override fun currentPolicy(): SecurityPolicy = policy()
        },
        object : SecureNetwork.PinSource {
            override fun pinFor(host: String): Pin? = store.forHost(host)
            override fun clearOverrides() = store.clearOverrides()
        }
    )

    fun simulate(flag: String) {
        simulationsSet.add(flag)
        log.record("CONTEXT", "SIMULATE", "Forced signal $flag")
    }

    fun unsimulate(flag: String) {
        if (simulationsSet.remove(flag)) {
            log.record("CONTEXT", "SIMULATE", "Cleared simulated signal $flag")
        }
    }

    fun isSimulated(flag: String): Boolean = simulationsSet.contains(flag)

    fun clearSimulations() {
        simulationsSet.clear()
        log.record("CONTEXT", "SIMULATE", "Simulated signals cleared")
    }

    fun simulations(): Set<String> = Collections.unmodifiableSet(simulationsSet)

    fun log(category: String?, outcome: String?, detail: String?) {
        log.record(category, outcome, detail)
    }

    fun eventsSnapshot(): List<SecurityEvent> = log.snapshot()

    companion object {
        @Volatile
        private var instance: PinSentry? = null

        @JvmStatic
        @Synchronized
        fun init(context: Context, config: PinSentryConfig?): PinSentry {
            if (instance == null) {
                instance = PinSentry(context, config ?: PinSentryConfig())
            }
            return instance!!
        }

        @JvmStatic
        @Synchronized
        fun init(context: Context): PinSentry = init(context, PinSentryConfig())

        @JvmStatic
        @Synchronized
        fun get(): PinSentry = instance
            ?: throw IllegalStateException("PinSentry.init(context) must be called first")

        @JvmStatic
        @Synchronized
        fun isInitialised(): Boolean = instance != null
    }
}
