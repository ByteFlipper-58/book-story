package com.byteflipper.everbook.data.parser.audiobook

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudiobookFolderRulesTest {

    @Test
    fun recognizesCommonEnglishAndRussianDiscFolderNames() {
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("CD1"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("CD 02"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("Disc 1"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("Disk_03"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("Part 2"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("Volume 1"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("Диск 1"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("Часть 02"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("Том 3"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("01"))
        assertTrue(AudiobookFolderRules.isDiscSubfolderName("2"))
    }

    @Test
    fun rejectsNormalBookTitlesAndFourDigitYears() {
        assertFalse(AudiobookFolderRules.isDiscSubfolderName("Dune"))
        assertFalse(AudiobookFolderRules.isDiscSubfolderName("Harry Potter"))
        assertFalse(AudiobookFolderRules.isDiscSubfolderName("1984"))
        assertFalse(AudiobookFolderRules.isDiscSubfolderName("2001"))
        assertFalse(AudiobookFolderRules.isDiscSubfolderName(""))
    }
}
