package dev.plume.discover

/**
 * NOVA Discover, foundation (0.12.0). Nothing here is shown on Home and nothing reaches a server.
 * A household member is a local label for recommendations. It is not an account and not an authentication.
 */

/** A stable local identifier. Never a name, never read from a provider. */
internal data class MemberId(val value:String) {
    init { require(value.isNotBlank() && value.length<=64) { "Invalid member identifier" } }
}

/** What a member says they like. Only the member's own page may read it. */
internal data class MemberPreferences(
    val likedGenres:Set<String> = emptySet(),
    val avoidedGenres:Set<String> = emptySet(),
    val maxRuntimeMinutes:Int? = null,
    val languages:Set<String> = emptySet(),
    val allowRewatch:Boolean = false,
)

internal data class HouseholdMember(
    val id:MemberId,
    val displayName:String,
    val avatar:String? = null,
    val createdAt:Long,
    val preferences:MemberPreferences = MemberPreferences(),
)

/** A provider such as a streaming service or a local media server. */
internal data class ProviderId(val value:String) {
    init { require(value.matches(Regex("[a-z0-9][a-z0-9_.-]{0,31}"))) { "Invalid provider identifier" } }
    companion object {
        val NETFLIX=ProviderId("netflix")
        val PRIME=ProviderId("prime")
        val CANAL=ProviderId("canal")
        val DISNEY=ProviderId("disney")
        val JELLYFIN=ProviderId("jellyfin")
    }
}

/** A local reference to an account. It never holds a password, a cookie or a token. */
internal data class AccountRef(val value:String) {
    init { require(value.isNotBlank() && value.length<=64) { "Invalid account reference" } }
}

internal data class ProviderAccount(
    val ref:AccountRef,
    val provider:ProviderId,
    /** The label the household gave this account. */
    val alias:String,
    /** An ISO 3166 territory, when the household supplied it. */
    val territory:String? = null,
    /** What the household said it subscribes to. Not verified against the provider. */
    val subscription:String? = null,
)

internal enum class BindingStatus { ACTIVE, PENDING, REMOVED }

/** How far a binding between a provider profile and a member is known to be right. */
internal enum class Verification {
    /** The provider exposed a stable identity that matches. */
    PROVIDER_CONFIRMED,
    /** A member said so. */
    USER_ASSERTED,
    /** Only a display name matches. A name is a label, not an identity. */
    NAME_ONLY,
}

/**
 * A provider profile and the members who use it. One account can hold two profiles, two accounts can exist,
 * a profile can be shared by both members, a provider can have no profiles, and a member may have no access.
 * The profile label is a display name: it is not stable and it is not a credential.
 */
internal data class ProviderProfileBinding(
    val account:AccountRef,
    val profileLabel:String,
    /** Only when the provider legitimately exposes one. */
    val providerProfileId:String? = null,
    /** Empty while nobody is assigned; two members when the profile is shared. */
    val members:Set<MemberId> = emptySet(),
    val status:BindingStatus = BindingStatus.PENDING,
    val verification:Verification = Verification.NAME_ONLY,
    val createdAt:Long,
    val updatedAt:Long,
) {
    /** True only when a viewing event may be tied to exactly one member through this binding. */
    val identifiesOneMember:Boolean
        get()=status==BindingStatus.ACTIVE && members.size==1 && providerProfileId!=null &&
            verification==Verification.PROVIDER_CONFIRMED
}

/** The household as Discover sees it. Two members at most in this release. */
internal data class Household(
    val members:List<HouseholdMember>,
    val accounts:List<ProviderAccount> = emptyList(),
    val bindings:List<ProviderProfileBinding> = emptyList(),
) {
    init {
        require(members.size<=MAX_MEMBERS) { "A household has at most $MAX_MEMBERS members here" }
        require(members.map {it.id}.toSet().size==members.size) { "Duplicate member" }
        val known=members.map {it.id}.toSet()
        require(bindings.all {b->known.containsAll(b.members)}) { "A binding names an unknown member" }
        require(bindings.all {b->accounts.any {it.ref==b.account}}) { "A binding names an unknown account" }
    }
    fun member(id:MemberId)=members.firstOrNull {it.id==id}
    /** The providers a member can use: through an active binding to them. */
    fun providersOf(id:MemberId):Set<ProviderId> =
        bindings.filter {it.status==BindingStatus.ACTIVE && id in it.members}
            .mapNotNull {b->accounts.firstOrNull {it.ref==b.account}?.provider}.toSet()
    companion object { const val MAX_MEMBERS=2 }
}
