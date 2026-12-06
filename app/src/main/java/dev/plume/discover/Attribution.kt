package dev.plume.discover

/**
 * Who a viewing event belongs to, and why we think so.
 * Android's Watch Next does not say which profile of an application is active. A launch from a Discover page,
 * the last user of NOVA and a matching profile name are not evidence. They never put an event in a member's history.
 * There is no score: either the evidence exists or it does not.
 */
internal enum class Attribution {
    /** The provider exposed an identity that is bound to one member. */
    VERIFIED_PROVIDER_IDENTITY,
    /** A member assigned the event to themselves, or the household corrected it. */
    EXPLICIT_USER_ASSIGNMENT,
    /** The event comes from a file exported for one profile, imported into one member. */
    PROFILE_IMPORT,
    /** A local media account of one member played it. */
    LOCAL_MEDIA_ACCOUNT,
    /** Discover opened the application for a member. Nobody confirmed who watched. */
    INTENDED_LAUNCH,
    /** Declared as household activity. */
    SHARED_HOUSEHOLD,
    UNKNOWN;

    /** Only these may feed one member's recommendations. */
    val countsForRecommendations:Boolean
        get()=this==VERIFIED_PROVIDER_IDENTITY || this==EXPLICIT_USER_ASSIGNMENT || this==PROFILE_IMPORT || this==LOCAL_MEDIA_ACCOUNT
}

internal enum class EventKind { WATCH_NEXT_OBSERVATION, IMPORTED_VIEW, LOCAL_PLAYBACK, EXPLICIT_MARK }

internal data class ViewingEvent(
    val id:String,
    val content:ContentId,
    val provider:ProviderId?,
    val at:Long,
    val kind:EventKind,
    /** 0..1 when the source gave a position. */
    val progress:Float? = null,
    /** Null when the source does not say. A title and a date alone never mean completed. */
    val completed:Boolean? = null,
    val attribution:Attribution,
    /** Set only for an attribution that counts for recommendations. */
    val member:MemberId? = null,
    /** Set only for an intended launch: who NOVA meant it for, not who watched. */
    val intendedMember:MemberId? = null,
    /** The import this event came from, so that the import can be removed. */
    val importId:String? = null,
) {
    init {
        require(progress==null || progress in 0f..1f) { "Progress out of range" }
        require((member!=null)==attribution.countsForRecommendations) { "A member goes with a counting attribution, and only with it" }
        require(intendedMember==null || attribution==Attribution.INTENDED_LAUNCH) { "An intended member goes with an intended launch" }
    }
}

/** What NOVA knows when something is observed. Nothing in it is a guess. */
internal data class ObservationContext(
    val provider:ProviderId?,
    /** The binding that matches the provider's own identity, if the provider exposed one. */
    val verifiedBinding:ProviderProfileBinding? = null,
)

internal object Attributor {
    /**
     * A Watch Next row has no profile in it: unknown, unless the provider exposed an identity that one binding owns.
     * The member currently chosen in Discover is deliberately not a parameter.
     */
    fun observe(id:String,content:ContentId,at:Long,progress:Float?,context:ObservationContext):ViewingEvent {
        val binding=context.verifiedBinding
        val owner=if(binding!=null && binding.identifiesOneMember) binding.members.single() else null
        return ViewingEvent(id,content,context.provider,at,EventKind.WATCH_NEXT_OBSERVATION,progress,null,
            if(owner!=null) Attribution.VERIFIED_PROVIDER_IDENTITY else Attribution.UNKNOWN,owner)
    }

    /** A launch from a member's page records an intent, not a viewing. */
    fun launched(id:String,content:ContentId,provider:ProviderId,at:Long,intended:MemberId?)=
        ViewingEvent(id,content,provider,at,EventKind.EXPLICIT_MARK,null,null,Attribution.INTENDED_LAUNCH,null,intended)

    /** The household corrects an event. Null gives it back to the household, or to nobody. */
    fun reassign(event:ViewingEvent,to:MemberId?,shared:Boolean=false):ViewingEvent=when {
        to!=null -> event.copy(attribution=Attribution.EXPLICIT_USER_ASSIGNMENT,member=to,intendedMember=null)
        shared -> event.copy(attribution=Attribution.SHARED_HOUSEHOLD,member=null,intendedMember=null)
        else -> event.copy(attribution=Attribution.UNKNOWN,member=null,intendedMember=null)
    }
}
