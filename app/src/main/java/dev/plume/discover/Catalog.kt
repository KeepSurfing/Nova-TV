package dev.plume.discover

import java.text.Normalizer

/** The shared catalogue. Nothing in it belongs to a member, and it holds no viewing. */

internal enum class ContentKind { MOVIE, SERIES, SEASON, EPISODE }

/** Stable across members and providers. The source says whose identifier it is, for example "tmdb". */
internal data class ContentId(val source:String,val kind:ContentKind,val key:String) {
    init { require(source.matches(Regex("[a-z0-9_]{1,16}")) && key.isNotBlank() && key.length<=64) { "Invalid content identifier" } }
    override fun toString()=source+":"+kind.name.lowercase()+":"+key
}

internal data class RatingValue(val source:String,/** On a scale of 0 to 10. */val value:Float,val votes:Int?=null)

internal data class Title(
    val id:ContentId,
    val originalTitle:String,
    val localizedTitle:String? = null,
    val releaseYear:Int? = null,
    val runtimeMinutes:Int? = null,
    val synopsis:String? = null,
    val genres:Set<String> = emptySet(),
    val keywords:Set<String> = emptySet(),
    val cast:Set<String> = emptySet(),
    val crew:Set<String> = emptySet(),
    val ratings:List<RatingValue> = emptyList(),
    /** Addresses of artwork, with their source in the address. No picture is held here. */
    val artwork:List<String> = emptyList(),
    /** The series of a season or an episode. */
    val parent:ContentId? = null,
    val season:Int? = null,
    val episode:Int? = null,
) {
    val display:String get()=localizedTitle ?: originalTitle
    /** Cast and crew together: people the member may like. */
    val people:Set<String> get()=cast+crew
}

/** The least a metadata source needs to be asked. It never carries a history or a member. */
internal data class CatalogQuery(val title:String,val year:Int?=null,val kind:ContentKind?=null)

/**
 * A source of metadata, for example TMDB. Its terms of use and its attribution come first; the key belongs to the
 * household and is never part of the application.
 */
internal interface CatalogSource {
    val id:String
    fun lookup(query:CatalogQuery):List<Title>
}

internal enum class OfferType { SUBSCRIPTION, CHANNEL_ADDON, RENT, BUY, UNKNOWN }

/** What a household can say about getting a title. A public listing is not an entitlement. */
internal enum class Entitlement {
    INCLUDED_IN_KNOWN_SUBSCRIPTION,
    ON_PLATFORM_ENTITLEMENT_UNVERIFIED,
    ADDITIONAL_CHANNEL_REQUIRED,
    RENTAL,
    PURCHASE,
    UNKNOWN,
}

internal data class Availability(
    val content:ContentId,
    val provider:ProviderId,
    val territory:String,
    val offer:OfferType,
    val tier:String? = null,
    val source:String,
    val verifiedAt:Long? = null,
    /** An address NOVA can open, only if one is known. */
    val launch:String? = null,
)

/** A picture, sound or colour format of one title on one provider, with where the claim comes from. */
internal data class FormatEvidence(val content:ContentId,val provider:ProviderId,val format:String,val source:String)

internal object Availabilities {
    /**
     * Included only when the household said it holds a matching subscription in that territory.
     * Appearing in a public catalogue says nothing about what a member can watch.
     */
    fun entitlement(a:Availability,accounts:List<ProviderAccount>):Entitlement {
        val account=accounts.firstOrNull {it.provider==a.provider && (it.territory==null || it.territory.equals(a.territory,true))}
        return when(a.offer) {
            OfferType.SUBSCRIPTION -> when {
                account==null -> Entitlement.ON_PLATFORM_ENTITLEMENT_UNVERIFIED
                account.subscription!=null && (a.tier==null || a.tier.equals(account.subscription,true)) -> Entitlement.INCLUDED_IN_KNOWN_SUBSCRIPTION
                else -> Entitlement.ON_PLATFORM_ENTITLEMENT_UNVERIFIED
            }
            OfferType.CHANNEL_ADDON -> Entitlement.ADDITIONAL_CHANNEL_REQUIRED
            OfferType.RENT -> Entitlement.RENTAL
            OfferType.BUY -> Entitlement.PURCHASE
            OfferType.UNKNOWN -> Entitlement.UNKNOWN
        }
    }

    /** A format is claimed for a title only with evidence about that title on that provider. The device's own support is not evidence. */
    fun claimedFormats(content:ContentId,provider:ProviderId,evidence:List<FormatEvidence>):Set<String> =
        evidence.filter {it.content==content && it.provider==provider}.map {it.format}.toSet()
}

internal interface CatalogStore {
    fun title(id:ContentId):Title?
    fun titles():List<Title>
    fun put(title:Title)
    fun putAvailability(a:Availability)
    fun availability(id:ContentId):List<Availability>
    fun evidence():List<FormatEvidence>
    fun putEvidence(e:FormatEvidence)
}

internal class MemoryCatalog:CatalogStore {
    private val byId=linkedMapOf<ContentId,Title>()
    private val offers=mutableListOf<Availability>()
    private val formats=mutableListOf<FormatEvidence>()
    override fun title(id:ContentId)=byId[id]
    override fun titles()=byId.values.toList()
    override fun put(title:Title) {byId[title.id]=title}
    override fun putAvailability(a:Availability) {
        offers.removeAll {it.content==a.content && it.provider==a.provider && it.territory==a.territory && it.offer==a.offer};offers+=a
    }
    override fun availability(id:ContentId)=offers.filter {it.content==id}
    override fun evidence()=formats.toList()
    override fun putEvidence(e:FormatEvidence) {if(e !in formats) formats+=e}
}

/** Lower case, without accents or punctuation, single spaces: what two spellings of a title share. */
private val accents=Regex("\\p{M}+")
private val separators=Regex("[^\\p{L}\\p{N}]+")
internal fun normalizedTitle(value:String):String =
    Normalizer.normalize(value,Normalizer.Form.NFD).replace(accents,"").lowercase()
        .replace(separators," ").trim()
