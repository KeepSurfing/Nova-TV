package dev.plume.discover

/** What a provider integration can do. Every provider declares its own; none is assumed from another. */
internal enum class Capability {
    PUBLIC_CATALOG, REGIONAL_AVAILABILITY, SUBSCRIPTION_AVAILABILITY,
    PROFILE_LISTING, STABLE_PROFILE_IDS, PROFILE_HISTORY_IMPORT, PROFILE_WATCHLIST_IMPORT,
    EXPLICIT_AUTHORIZATION, PLAYBACK_PROGRESS, EXACT_CONTENT_LAUNCH, PROFILE_TARGETED_LAUNCH, LIVE_SYNC,
}

internal enum class Support {
    VERIFIED, USER_AUTHORIZED_IMPORT, PARTIAL, UNVERIFIED, UNSUPPORTED, UNAVAILABLE_ON_DEVICE;
    /** True when the capability may be relied on without the household doing something. */
    val relied:Boolean get()=this==VERIFIED
}

internal interface ProviderAdapter {
    val id:ProviderId
    val label:String
    fun support(capability:Capability):Support
}

/** A declaration written down, with the reason. It is not a verification. */
internal class DeclaredProvider(
    override val id:ProviderId,
    override val label:String,
    private val declared:Map<Capability,Support>,
    /** Why the unverified entries are unverified. Shown to the household and in the documentation. */
    val notes:String = "",
):ProviderAdapter {
    override fun support(capability:Capability)=declared[capability] ?: Support.UNVERIFIED
}

/** Providers can be added without touching the recommendation code. */
internal class ProviderRegistry {
    private val adapters=linkedMapOf<ProviderId,ProviderAdapter>()
    fun register(adapter:ProviderAdapter):ProviderRegistry { adapters[adapter.id]=adapter;return this }
    operator fun get(id:ProviderId)=adapters[id]
    val all:List<ProviderAdapter> get()=adapters.values.toList()
    /** An unknown provider supports nothing. */
    fun support(id:ProviderId,capability:Capability)=adapters[id]?.support(capability) ?: Support.UNSUPPORTED

    companion object {
        /**
         * What is believed about the providers of this household, as of this release. Nothing marked VERIFIED
         * here has been tested against a real account. The first release of Discover must test each line.
         */
        fun declared():ProviderRegistry=ProviderRegistry()
            .register(DeclaredProvider(ProviderId.NETFLIX,"Netflix",mapOf(
                Capability.PUBLIC_CATALOG to Support.UNSUPPORTED,
                Capability.PROFILE_LISTING to Support.UNSUPPORTED,
                Capability.STABLE_PROFILE_IDS to Support.UNSUPPORTED,
                Capability.PROFILE_HISTORY_IMPORT to Support.USER_AUTHORIZED_IMPORT,
                Capability.EXACT_CONTENT_LAUNCH to Support.PARTIAL,
                Capability.PROFILE_TARGETED_LAUNCH to Support.UNSUPPORTED,
                Capability.PLAYBACK_PROGRESS to Support.PARTIAL,
                Capability.LIVE_SYNC to Support.UNSUPPORTED,
            ),"The viewing history a member downloads from the account may carry a profile name. Not tried on a real file. No private API."))
            .register(DeclaredProvider(ProviderId.PRIME,"Prime Video",mapOf(
                Capability.PUBLIC_CATALOG to Support.UNSUPPORTED,
                Capability.PROFILE_LISTING to Support.UNSUPPORTED,
                Capability.STABLE_PROFILE_IDS to Support.UNSUPPORTED,
                Capability.PROFILE_HISTORY_IMPORT to Support.UNVERIFIED,
                Capability.EXACT_CONTENT_LAUNCH to Support.PARTIAL,
                Capability.PROFILE_TARGETED_LAUNCH to Support.UNSUPPORTED,
                Capability.PLAYBACK_PROGRESS to Support.PARTIAL,
            ),"Watch Next rows carry no profile: they stay unknown. Whether an account export names a profile is not established."))
            .register(DeclaredProvider(ProviderId.CANAL,"CANAL+",mapOf(
                Capability.PROFILE_HISTORY_IMPORT to Support.UNVERIFIED,
                Capability.EXACT_CONTENT_LAUNCH to Support.PARTIAL,
                Capability.PROFILE_TARGETED_LAUNCH to Support.UNSUPPORTED,
            ),"Nothing established about profiles or exports."))
            .register(DeclaredProvider(ProviderId.DISNEY,"Disney+",mapOf(
                Capability.PROFILE_HISTORY_IMPORT to Support.UNVERIFIED,
                Capability.PROFILE_TARGETED_LAUNCH to Support.UNSUPPORTED,
            ),"Nothing established about profiles or exports."))
            .register(DeclaredProvider(ProviderId.JELLYFIN,"Jellyfin",mapOf(
                Capability.PUBLIC_CATALOG to Support.UNAVAILABLE_ON_DEVICE,
                Capability.EXPLICIT_AUTHORIZATION to Support.UNVERIFIED,
                Capability.PROFILE_LISTING to Support.UNVERIFIED,
                Capability.PLAYBACK_PROGRESS to Support.UNVERIFIED,
            ),"Needs a server the household runs and a user it authorizes. No server is configured."))
    }
}

/** The steps of opening content in another application. Each is reached only when something confirms it. */
internal enum class LaunchStage {
    CONTENT_REQUESTED, PROVIDER_OPENED, DEEP_LINK_DISPATCHED, PROFILE_SELECTOR_SHOWN,
    PROFILE_CONFIRMED, PLAYBACK_CONFIRMED, PROGRESS_CONFIRMED,
}

internal class LaunchResult private constructor(
    val provider:ProviderId,
    val intended:MemberId?,
    val reached:Set<LaunchStage>,
) {
    /** The furthest step reached, or null when nothing was requested. */
    val furthest:LaunchStage? get()=reached.maxOrNull()

    /**
     * An event from this launch counts for a member only when the provider confirmed the profile and the playback.
     * Anything less is an intent.
     */
    fun attribution():Attribution =
        if(LaunchStage.PROFILE_CONFIRMED in reached && LaunchStage.PLAYBACK_CONFIRMED in reached) Attribution.VERIFIED_PROVIDER_IDENTITY
        else Attribution.INTENDED_LAUNCH

    class Recorder(private val provider:ProviderId,private val intended:MemberId?,private val registry:ProviderRegistry) {
        private val reached=linkedSetOf(LaunchStage.CONTENT_REQUESTED)
        fun opened()=apply {reached+=LaunchStage.PROVIDER_OPENED}
        fun dispatched()=apply {reached+=LaunchStage.DEEP_LINK_DISPATCHED}
        /** Only a provider with a verified profile mechanism can show it. */
        fun selectorShown()=apply {
            if(registry.support(provider,Capability.PROFILE_LISTING).relied) reached+=LaunchStage.PROFILE_SELECTOR_SHOWN
        }
        fun profileConfirmed()=apply {
            if(registry.support(provider,Capability.PROFILE_TARGETED_LAUNCH).relied) reached+=LaunchStage.PROFILE_CONFIRMED
        }
        fun playbackConfirmed()=apply {reached+=LaunchStage.PLAYBACK_CONFIRMED}
        fun progressConfirmed()=apply {reached+=LaunchStage.PROGRESS_CONFIRMED}
        fun result()=LaunchResult(provider,intended,reached.toSet())
    }
}
