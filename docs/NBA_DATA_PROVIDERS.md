# NBA schedule and score source

On 28 November 2026, the public ESPN site scoreboard responded to a dated GET without an account, token or key. NOVA reuses the upstream Cue sports base URL, date query builder and timestamp parser. Its foreground controller requests the US Eastern dates that overlap the selected device-local day. NBA night spans local 08:00 to the following 08:00, including daylight-saving transitions. The seven-day strip loads a day on selection.

| Probe | Result observed on the development host |
| --- | --- |
| [28 November 2026 scoreboard](https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard?dates=20261128) | HTTP 200, five scheduled events. Orlando at Washington was event 401910046, scheduled 22:00 UTC. The supplied zero placeholders were omitted from the presentation. |
| [28 November 2025 scoreboard](https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard?dates=20251128) | HTTP 200, eleven events. Cleveland at Atlanta was final with both scores and period 4. |
| [Game summary](https://site.api.espn.com/apis/site/v2/sports/basketball/nba/summary?event=401910046) | HTTP 200 for both probed game IDs. The response included game information, broadcasts and box score. Runtime game cards use the shared scoreboard. |
| Date range 20261127–20261129 in a single dates parameter | HTTP 400. Individual day queries worked. |
| [Team directory](https://site.api.espn.com/apis/site/v2/sports/basketball/nba/teams?limit=50) | HTTP 200, thirty teams. The bundled selection directory contains IDs, names, abbreviations, colors and the supplied logo URLs. |
| [Official NBA schedule candidate](https://cdn.nba.com/static/json/staticData/scheduleLeagueV2_1.json) | Returned HTTP 403 on this host. It has no runtime integration. |

The payload supplied away/home identity, scores, period, clock, venue and CDN image addresses. The checked scoreboard broadcast entries identified US markets. French coverage comes from the [separate broadcast resolver](BROADCASTER_INTEGRATION.md). The observed dates covered scheduled and final states. Live quarter, overtime, missing score, suspended and stale states also have controlled debug scenarios.

The endpoint is an undocumented website service. Schema, access, usage terms, rights and delays can change independently of NOVA. There is no service-level guarantee or license grant for redistributing team marks. The APK includes source-supplied image addresses and draws a local abbreviation when the mark is unavailable. User-enabled requests load original CDN artwork at the needed size. No team logo binary is bundled in the application.

## Refresh and offline behavior

An active live game requests a shared scoreboard after about 25 seconds. A near-tipoff game uses one minute, the current ordinary schedule ten minutes and other days six hours. Each overlapping ESPN day has its own cached timestamp. Navigation, opening another app or pausing the activity cancels requests. The HTTP client bounds response sizes and timeouts, uses available ETag and Last-Modified validators and honors 429/503 backoff. The two initial ESPN probes supplied no ETag.

Cache writes validate the response before replacing the last good entry. The view shows the oldest contributing update time, marks stale scores and retains local data after a failure. Score and clock changes update existing Views. Structural changes restore the focused game by ID. The feed never sends favorite teams, subscriptions or viewing history.

## Overnight results and box scores in 0.9.0

The **Aujourd’hui** page shows one NBA session: the US Eastern date of the current Eastern time minus 18 hours. In France, a morning or an afternoon therefore shows the night just played, and the next night replaces it around midnight. It reads the same dated scoreboard and the same cache as the NBA tab. An empty session is said as such; the night before is shown only on request and keeps its own date. The NBA tab keeps its local 08:00 to 08:00 grouping.

The box score comes from the game summary of the same website (`basketball/nba/summary?event=<id>`). It has its own consent, off by default. One game is requested, only after the focus has rested 120 ms on it. A running game is refreshed after 30 seconds, a final one after five minutes during eight hours, then hourly until 36 hours, then daily. Twenty box scores stay in memory and the validated answers in a bounded disk cache, erased when the consent is withdrawn. Failures double the delay and 429 or 503 are honoured.

**Verification limits.** The 28 November 2026 probe above saw HTTP 200 with a box score for two games. While this feature was written, the web reading tool received HTTP 403 for the scoreboard, and ESPN was not queried by any other route. The field names used by the parser (`boxscore.players[].statistics[].keys` and `athletes`, `boxscore.teams[].statistics`, `header.competitions[].competitors[].linescores`) follow the open-source libraries hoopR and sportsdataverse-py. The line scores and the status block of the summary were not checked against a received answer. The parser leaves a missing figure empty and refuses an answer for another game; the tests use answers built by hand.

**Terms.** The Disney terms of use, which name ESPN among Disney products, restrict access by robots, scripts and other automated means. Whether they reach `site.api.espn.com` is not stated. The consent text says that the source is undocumented, not guaranteed and restricted by those terms. A licensed provider would replace `SportsSource` and `parseBox`.

## French listings in 0.3

TV Sports publishes a direct-only NBA iCalendar for use by calendar clients. Its independent guide consent, six-hour freshness window and two-team matcher run only in the foreground NBA hub. The [integration report](BROADCASTER_INTEGRATION.md) records the dated real matches, unknowns and observed coverage gaps.
