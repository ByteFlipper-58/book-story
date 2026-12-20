/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.metadata

import com.byteflipper.everbook.domain.metadata.BookMetadataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataParsingTest {

    private val unusedTransport = object : MetadataHttpTransport {
        override suspend fun getText(url: String, headers: Map<String, String>): String =
            error("Unexpected network call: $url")

        override suspend fun getBytes(url: String, maxBytes: Int, headers: Map<String, String>): ByteArray? =
            error("Unexpected binary call: $url")
    }

    @Test
    fun sanitizerCleansMessyTxtAndAudiobookFilenames() {
        val messyTxt = MetadataQuerySanitizer.buildInitialQuery(
            rawTitle = "01_Frank_Herbert_-_Dune_(1965)_[FB2].txt",
            rawAuthor = "Unknown"
        )
        assertEquals("Dune", messyTxt.titleQuery)
        assertEquals("Frank Herbert", messyTxt.authorQuery)
        assertEquals("Dune Frank Herbert", messyTxt.query)

        val russianAudio = MetadataQuerySanitizer.buildInitialQuery(
            rawTitle = "Анджей Сапковский - Последнее желание (Аудиокнига) [128kbps].mp3",
            rawAuthor = "Неизвестно"
        )
        assertEquals("Последнее желание", russianAudio.titleQuery)
        assertEquals("Анджей Сапковский", russianAudio.authorQuery)

        val duplicatedAuthor = MetadataQuerySanitizer.buildInitialQuery(
            rawTitle = "Фрэнк Герберт - Дюна (Хроники Дюны, книга 1)",
            rawAuthor = "Фрэнк Герберт",
            rawDescription = "ISBN 978-5-17-123456-7"
        )
        assertEquals("Дюна", duplicatedAuthor.titleQuery)
        assertEquals("Фрэнк Герберт", duplicatedAuthor.authorQuery)
        assertEquals("9785171234567", duplicatedAuthor.isbnHint)

        val dotSeparated = MetadataQuerySanitizer.buildInitialQuery(
            rawTitle = "Frank.Herbert.Dune.pdf",
            rawAuthor = "Frank Herbert"
        )
        assertEquals("Frank Herbert Dune", dotSeparated.query)
        assertEquals("Frank Herbert", dotSeparated.authorHint)

        assertEquals("мертвые души", MetadataQuerySanitizer.normalizeForMatch("Мёртвые души!"))
    }

    @Test
    fun seriesParserHandlesEnglishAndRussianPatterns() {
        val enParen = SeriesMetadataParser.parse("Dune (Dune Chronicles, Book 1) (Unabridged)")
        assertEquals("Dune", enParen.cleanTitle)
        assertEquals("Dune Chronicles", enParen.series)
        assertEquals("1", enParen.seriesNumber)

        val enHash = SeriesMetadataParser.parse("The Name of the Wind (Kingkiller Chronicle #1)")
        assertEquals("The Name of the Wind", enHash.cleanTitle)
        assertEquals("Kingkiller Chronicle", enHash.series)
        assertEquals("1", enHash.seriesNumber)

        val enColon = SeriesMetadataParser.parse("Dune: Book 1 of the Dune Chronicles")
        assertEquals("Dune", enColon.cleanTitle)
        assertEquals("Dune Chronicles", enColon.series)
        assertEquals("1", enColon.seriesNumber)

        val ruBook = SeriesMetadataParser.parse("Последнее желание (Ведьмак, книга 1)")
        assertEquals("Последнее желание", ruBook.cleanTitle)
        assertEquals("Ведьмак", ruBook.series)
        assertEquals("1", ruBook.seriesNumber)

        val ruCycle = SeriesMetadataParser.parse("Кровь эльфов (Цикл «Ведьмак», том 3)")
        assertEquals("Кровь эльфов", ruCycle.cleanTitle)
        assertEquals("Ведьмак", ruCycle.series)
        assertEquals("3", ruCycle.seriesNumber)

        val decimal = SeriesMetadataParser.parse("Edgedancer (Stormlight Archive, Book 2.5)")
        assertEquals("Edgedancer", decimal.cleanTitle)
        assertEquals("Stormlight Archive", decimal.series)
        assertEquals("2.5", decimal.seriesNumber)
    }

    @Test
    fun cleanHtmlDescriptionPreservesParagraphsAndUnescapesEntities() {
        val cleaned = SeriesMetadataParser.cleanHtmlDescription(
            "<p>Paul Atreides &amp; Arrakis.</p><p>First line<br/>Second line &quot;spice&quot;.</p>"
        )
        assertEquals("Paul Atreides & Arrakis.\n\nFirst line\nSecond line \"spice\".", cleaned)
    }

    @Test
    fun googleBooksParserExtractsHdCoversSeriesAndIsbn() {
        val json = """
            {
              "items": [
                {
                  "id": "B1hSG45JCX4C",
                  "volumeInfo": {
                    "title": "Dune (Dune Chronicles, Book 1)",
                    "authors": ["Frank Herbert"],
                    "publishedDate": "1965-08-01",
                    "description": "<b>Epic</b> sci-fi classic.<br>Set on Arrakis.",
                    "language": "en",
                    "industryIdentifiers": [
                      {"type": "ISBN_10", "identifier": "0441172717"},
                      {"type": "ISBN_13", "identifier": "9780441172719"}
                    ],
                    "imageLinks": {
                      "thumbnail": "http://books.google.com/books/content?id=B1hSG45JCX4C&printsec=frontcover&img=1&zoom=1&edge=curl&source=gbs_api"
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val provider = GoogleBooksMetadataProvider(unusedTransport)
        assertEquals(
            "intitle:\"Последнее желание\" inauthor:\"Анджей Сапковский\"",
            provider.buildStructuredQuery("Последнее желание", "Анджей Сапковский")
        )
        assertEquals(
            "intitle:Dune inauthor:Herbert",
            provider.buildStructuredQuery("Dune", "Herbert")
        )
        val parsed = provider.parseResponse(json)

        assertEquals(1, parsed.size)
        val item = parsed.single()
        assertEquals(BookMetadataSource.GOOGLE_BOOKS, item.source)
        assertEquals("Dune", item.title)
        assertEquals("Frank Herbert", item.author)
        assertEquals("Dune Chronicles", item.series)
        assertEquals("1", item.seriesNumber)
        assertEquals("Dune Chronicles #1", item.formattedSeries)
        assertEquals("1965", item.publishedYear)
        assertEquals("9780441172719", item.isbn)
        assertEquals("Epic sci-fi classic.\nSet on Arrakis.", item.description)
        assertTrue(item.coverHdUrls.first().contains("fife=w1000-h1500"))
        assertTrue(item.coverPreviewUrl!!.startsWith("https://"))
        assertFalse(item.coverPreviewUrl.contains("edge=curl"))
    }

    @Test
    fun openLibraryParserExtractsCoversSeriesAndWorkDescriptions() {
        val searchJson = """
            {
              "docs": [
                {
                  "key": "/works/OL893415W",
                  "title": "Dune",
                  "author_name": ["Frank Herbert"],
                  "cover_i": 123456,
                  "isbn": ["9780441172719"],
                  "first_publish_year": 1965,
                  "first_sentence": ["In the week before their departure to Arrakis..."],
                  "series": ["Dune, #1"]
                }
              ]
            }
        """.trimIndent()

        val provider = OpenLibraryMetadataProvider(unusedTransport)
        val parsed = provider.parseSearchResponse(searchJson)

        assertEquals(1, parsed.size)
        val item = parsed.single()
        assertEquals(BookMetadataSource.OPEN_LIBRARY, item.source)
        assertEquals("Dune", item.title)
        assertEquals("Frank Herbert", item.author)
        assertEquals("Dune", item.series)
        assertEquals("1", item.seriesNumber)
        assertEquals("/works/OL893415W", item.openLibraryWorkKey)
        assertEquals("https://covers.openlibrary.org/b/id/123456-L.jpg?default=false", item.coverHdUrls.first())

        val workJsonObjectDesc = """
            {
              "description": {
                "type": "/type/text",
                "value": "Set on the desert planet Arrakis, [Dune](https://example.com) is the story of Paul Atreides.\n----------\nContains extras"
              }
            }
        """.trimIndent()
        assertEquals(
            "Set on the desert planet Arrakis, Dune is the story of Paul Atreides.",
            provider.parseWorkDescription(workJsonObjectDesc)
        )

        val workJsonStringDesc = """{"description": "Plain string work description."}"""
        assertEquals("Plain string work description.", provider.parseWorkDescription(workJsonStringDesc))
    }

    @Test
    fun itunesParserExtractsAudiobookAndUpgradesHdArtwork() {
        val json = """
            {
              "results": [
                {
                  "wrapperType": "audiobook",
                  "collectionId": 555001,
                  "collectionName": "Dune (Dune Chronicles, Book 1) (Unabridged)",
                  "artistName": "Frank Herbert",
                  "description": "A stunning <i>full-cast</i> audiobook.",
                  "releaseDate": "2007-01-09T08:00:00Z",
                  "artworkUrl100": "https://is1-ssl.mzstatic.com/image/thumb/Music/v4/aa/bb/100x100bb.jpg"
                }
              ]
            }
        """.trimIndent()

        val provider = ItunesMetadataProvider(unusedTransport)
        val parsed = provider.parseResponse(json, defaultAudiobook = true)

        assertEquals(1, parsed.size)
        val item = parsed.single()
        assertEquals(BookMetadataSource.ITUNES, item.source)
        assertTrue(item.isAudiobookResult)
        assertEquals("Dune", item.title)
        assertEquals("Frank Herbert", item.author)
        assertEquals("Dune Chronicles", item.series)
        assertEquals("1", item.seriesNumber)
        assertEquals("A stunning full-cast audiobook.", item.description)
        assertEquals("2007", item.publishedYear)
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/Music/v4/aa/bb/1200x1200bb.jpg",
            item.coverHdUrls.first()
        )
        assertNotNull(item.coverPreviewUrl)

        assertEquals(listOf("RU", "KZ", "US"), provider.resolveCountryOrder("Ведьмак"))
        assertTrue(provider.resolveCountryOrder("Dune").contains("US"))
    }

    @Test
    fun audibleParserExtractsNativeSeriesAnd1024Artwork() {
        val json = """
            {
              "products": [
                {
                  "asin": "B002V1OF70",
                  "title": "Dune",
                  "subtitle": "Book One in the Dune Chronicles",
                  "release_date": "2007-05-29",
                  "language": "english",
                  "authors": [{"name": "Frank Herbert"}],
                  "publisher_summary": "<p>Classic desert epic.</p>",
                  "series": [
                    {"title": "The Dune Sequence", "sequence": "12"},
                    {"title": "Dune", "sequence": "1"}
                  ],
                  "product_images": {
                    "500": "https://example.com/500.jpg",
                    "1024": "https://example.com/1024.jpg"
                  }
                }
              ]
            }
        """.trimIndent()

        val provider = AudibleMetadataProvider(unusedTransport)
        val parsed = provider.parseResponse(json)

        assertEquals(1, parsed.size)
        val item = parsed.single()
        assertEquals(BookMetadataSource.AUDIBLE, item.source)
        assertTrue(item.isAudiobookResult)
        assertEquals("Dune", item.title)
        assertEquals("Frank Herbert", item.author)
        assertEquals("Dune", item.series)
        assertEquals("1", item.seriesNumber)
        assertEquals("Classic desert epic.", item.description)
        assertEquals("https://example.com/1024.jpg", item.coverHdUrls.first())
    }

    @Test
    fun fantLabParserFiltersArticlesExtractsRussianMetadataAndEnrichesWork() {
        val searchJson = """
            {
              "matches": [
                {
                  "work_id": 4325,
                  "rusname": "Дюна",
                  "name": "Dune",
                  "all_autor_rusname": "Фрэнк Герберт",
                  "all_autor_name": "Frank Herbert",
                  "year": 1965,
                  "markcount": 9800,
                  "name_eng": "novel",
                  "pic_edition_id": 8300
                },
                {
                  "work_id": 9999,
                  "rusname": "Статья о Дюне",
                  "name": "",
                  "all_autor_rusname": "Критик",
                  "year": 2020,
                  "markcount": 3,
                  "name_eng": "article",
                  "pic_edition_id": 0
                }
              ]
            }
        """.trimIndent()

        val provider = FantLabMetadataProvider(unusedTransport)
        val parsed = provider.parseSearchResponse(searchJson, preferCyrillic = true)

        assertEquals(1, parsed.size)
        val item = parsed.single()
        assertEquals(BookMetadataSource.FANTLAB, item.source)
        assertEquals("Дюна", item.title)
        assertEquals("Фрэнк Герберт", item.author)
        assertEquals(4325L, item.fantLabWorkId)
        assertEquals("https://fantlab.ru/images/editions/big/8300", item.coverHdUrls.first())

        val workJson = """
            {
              "work_description": "Русская аннотация романа.",
              "image": "/images/editions/big/8300?r=123",
              "parents": {
                "cycles": [
                  {"work_id": 17877, "work_name": "Хроники Дюны"}
                ]
              }
            }
        """.trimIndent()
        val enrichment = provider.parseWorkResponse(workJson)
        assertNotNull(enrichment)
        assertEquals("Русская аннотация романа.", enrichment!!.description)
        assertEquals("Хроники Дюны", enrichment.series)
        assertEquals("https://fantlab.ru/images/editions/big/8300?r=123", enrichment.coverHdUrls.first())
    }

    @Test
    fun internetArchiveParserHandlesStringAndArrayFieldsAndAudioMedia() {
        val json = """
            {
              "response": {
                "docs": [
                  {
                    "identifier": "frankenstein_0806_librivox",
                    "title": "Frankenstein",
                    "creator": ["Mary Shelley"],
                    "year": "2008",
                    "description": ["Classic Gothic novel audiobook."],
                    "mediatype": "audio",
                    "downloads": 15000
                  }
                ]
              }
            }
        """.trimIndent()

        val provider = InternetArchiveMetadataProvider(unusedTransport)
        val parsed = provider.parseResponse(json)

        assertEquals(1, parsed.size)
        val item = parsed.single()
        assertEquals(BookMetadataSource.INTERNET_ARCHIVE, item.source)
        assertTrue(item.isAudiobookResult)
        assertEquals("Frankenstein", item.title)
        assertEquals("Mary Shelley", item.author)
        assertEquals("Classic Gothic novel audiobook.", item.description)
        assertEquals(
            "https://archive.org/download/frankenstein_0806_librivox/__ia_thumb.jpg",
            item.coverHdUrls.first()
        )
    }
}
