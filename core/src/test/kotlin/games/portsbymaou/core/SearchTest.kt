package games.portsbymaou.core

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchTest {
    private val games: List<Game> = runBlocking {
        CatalogRepository("https://c.example", SampleFetcher(), MemoryStore()).sync().catalog!!.games
    }

    @Test fun `nickname search uses searchText`() =
        assertEquals(listOf("Metroid Prime 2: Echoes (Echoes Unbound)"), games.filtered(GameFilter(query = "mp2")).map { it.name })

    @Test fun `all tokens must match, in any order`() =
        assertEquals(1, games.filtered(GameFilter(query = "ocarina zelda")).size)

    @Test fun `accents are folded`() = assertEquals("pokemon", foldForSearch("Pokémon"))

    @Test fun `delisted hidden unless requested`() {
        assertEquals(2, games.filtered(GameFilter()).size)
        assertEquals(3, games.filtered(GameFilter(includeDelisted = true)).size)
    }

    @Test fun `platform and collection filters are exact`() {
        assertEquals(listOf("Nintendo 3DS"), games.filtered(GameFilter(platforms = setOf("Nintendo 3DS"))).flatMap { it.platforms })
        assertEquals(1, games.filtered(GameFilter(collection = "Metroid")).size)
        assertEquals(0, games.filtered(GameFilter(platforms = setOf("3DS"))).size)
    }

    @Test fun `ready-to-run filter excludes unknown and false`() =
        assertEquals(0, games.filtered(GameFilter(readyToRunOnly = true)).size)

    @Test fun `name sort is case-insensitive and popular sort puts higher popularity first`() {
        assertEquals(listOf("Metroid Prime 2: Echoes (Echoes Unbound)", "The Legend of Zelda: Ocarina of Time 3D (Ocarina-ReTuned)"),
            games.filtered(GameFilter(sort = GameSort.Name)).map { it.name })
        assertEquals("The Legend of Zelda: Ocarina of Time 3D (Ocarina-ReTuned)", games.filtered(GameFilter(sort = GameSort.Popular)).first().name)
    }

    @Test fun `platform counts`() =
        assertEquals(setOf("Nintendo GameCube" to 1, "Nintendo 3DS" to 1), games.platformCounts().toSet())

    @Test fun `windows mac and linux collapse into one PC platform`() {
        val g = games.first { !it.flags.delisted }.copy(platforms = listOf("Linux", "Mac", "PC (Microsoft Windows)", "Nintendo 3DS"))
        assertEquals(listOf("PC", "Nintendo 3DS"), g.platformGroups())
        assertEquals(1, listOf(g).filtered(GameFilter(platforms = setOf("PC"))).size)
        assertEquals(0, listOf(g).filtered(GameFilter(platforms = setOf("Mac"))).size)
    }

    @Test fun `genres must all match while other groups match any`() {
        val g = games.first { !it.flags.delisted }.copy(genres = listOf("RPG", "Puzzle"), themes = listOf("Fantasy"))
        assertEquals(1, listOf(g).filtered(GameFilter(genres = setOf("RPG", "Puzzle"))).size)
        assertEquals(0, listOf(g).filtered(GameFilter(genres = setOf("RPG", "Racing"))).size)
        assertEquals(1, listOf(g).filtered(GameFilter(themes = setOf("Fantasy", "Horror"))).size)
    }

    @Test fun `active filter count ignores search and sort`() {
        assertEquals(0, GameFilter(query = "x", sort = GameSort.Name).activeCount())
        assertEquals(2, GameFilter(readyToRunOnly = true, freeOnly = true, platforms = setOf("PC")).activeCount())
    }

    @Test fun `radar entries stay out of the main list and show under their subcategory`() {
        val radar = Game(id = "nova-hd", name = "N.O.V.A HD", radarCategory = "em-desenvolvimento")
        val all = games + radar
        assertEquals(0, all.filtered(GameFilter(query = "nova")).size) // main list only by default
        assertEquals(listOf("N.O.V.A HD"),
            all.filtered(GameFilter(query = "nova", radarCategories = RADAR_CATEGORIES.keys)).map { it.name })
        assertEquals(listOf("N.O.V.A HD"),
            all.filtered(GameFilter(radarCategories = setOf("em-desenvolvimento"))).map { it.name })
        assertEquals(0, all.filtered(GameFilter(radarCategories = setOf("arquivado"))).size)
    }

    @Test fun `para voce shuffles a wide pool and avoids excluded rails`() {
        val pool = (1..100).map { Game(id = "g$it", name = "G$it") }
        val a = pool.shuffledForYou(seed = 1, take = 25, exclude = setOf("g1", "g2", "g3"))
        val b = pool.shuffledForYou(seed = 2, take = 25, exclude = setOf("g1", "g2", "g3"))
        assertEquals(25, a.size)
        assertEquals(true, a.none { it.id in setOf("g1", "g2", "g3") })
        assertEquals(true, a.map { it.id } != b.map { it.id }) // different open, different order
        assertEquals(true, a.map { it.id } != pool.take(25).map { it.id }) // not the fixed top
    }

    @Test fun `each opening renews the seed so para voce redraws`() {
        // Android keeps the process alive between opens: renew() is what makes two openings differ.
        val pool = (1..400).map { Game(id = "g$it", name = "G$it") }
        val gen0 = AppOpenSeed.generation
        val first = pool.shuffledForYou(seed = AppOpenSeed.value, take = 25)
        AppOpenSeed.renew()
        assertEquals(gen0 + 1, AppOpenSeed.generation)
        val second = pool.shuffledForYou(seed = AppOpenSeed.value, take = 25)
        assertEquals(true, first.map { it.id } != second.map { it.id }) // two openings, different rail
        // The wide pool (16x) reaches well past the old top-150 slice.
        val seeds = (1L..40L).flatMap { seed -> pool.shuffledForYou(seed = seed, take = 25).map { it.id } }.toSet()
        assertEquals(true, seeds.size > 150)
    }

    @Test fun `recent sort is newest added first, no-date last, ties keep catalog order`() {
        fun g(id: String, added: String?) = Game(id = id, name = id, dates = GameDates(added = added))
        val list = listOf(g("old-alpha", null), g("dec25-a", "2026-12-25"), g("dec28-a", "2026-12-28"),
            g("dec25-b", "2026-12-25"), g("dec28-b", "2026-12-28"), g("no-date", null))
        assertEquals(listOf("dec28-a", "dec28-b", "dec25-a", "dec25-b", "old-alpha", "no-date"),
            list.filtered(GameFilter(sort = GameSort.Recent)).map { it.id })
    }
}
