package com.cantussanctimeinradi.app.data

import com.cantussanctimeinradi.app.model.ChantLine
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.NeumeKind

object SeedChants {
    val INITIAL_PIECES: List<ChantPiece> = listOf(
        ChantPiece(
            id = "seed_ad_te_levavi",
            title = "Ad te levavi",
            liturgicalType = "Introit",
            mode = "VIII",
            sourceRef = "Graduale Romanum · First Sunday of Advent (Ps. 24:1–3)",
            rubricNote = "Cantor intones to the asterisk; choir continues in alternation.",
            dropCap = true,
            createdAt = "2026-01-12T09:00:00Z",
            updatedAt = "2026-01-12T09:00:00Z",
            lines = listOf(
                ChantLine(
                    id = "ad_l1",
                    clef = ClefType.C4,
                    bFlatKey = false,
                    showCustos = true,
                    tokens = listOf(
                        ChantToken("ad_1", NeumeKind.CEPHALICUS, listOf(5, 2), "Ad", trailingSpace = 1.5),
                        ChantToken("ad_2", NeumeKind.PUNCTUM, listOf(4), "te", trailingSpace = 1.0),
                        ChantToken("ad_3", NeumeKind.PODATUS, listOf(5, 6), "le-", trailingSpace = 1.0),
                        ChantToken("ad_4", NeumeKind.PUNCTUM, listOf(6), "va-", trailingSpace = 1.0),
                        ChantToken("ad_5", NeumeKind.PUNCTUM, listOf(5), "vi", mora = true, trailingSpace = 1.0),
                        ChantToken("ad_6", NeumeKind.DIVISION, division = DivisionType.MINIMA, syllable = "*", trailingSpace = 1.0),
                        ChantToken("ad_7", NeumeKind.PODATUS, listOf(5, 8), "a-", trailingSpace = 1.0),
                        ChantToken("ad_8", NeumeKind.PUNCTUM, listOf(6), "ni-", trailingSpace = 1.0),
                        ChantToken("ad_9", NeumeKind.PODATUS, listOf(5, 6), "mam", trailingSpace = 1.0),
                        ChantToken("ad_10", NeumeKind.PODATUS, listOf(4, 5), "me-", trailingSpace = 1.0),
                        ChantToken("ad_11", NeumeKind.TORCULUS, listOf(5, 6, 5), "am:", mora = true, trailingSpace = 1.0),
                        ChantToken("ad_12", NeumeKind.DIVISION, division = DivisionType.MINOR, trailingSpace = 1.0)
                    )
                ),
                ChantLine(
                    id = "ad_l2",
                    clef = ClefType.C4,
                    bFlatKey = false,
                    showCustos = false,
                    tokens = listOf(
                        ChantToken("ad_13", NeumeKind.PUNCTUM, listOf(6), "De-", trailingSpace = 1.0),
                        ChantToken("ad_14", NeumeKind.BIVIRGA, listOf(8), "us", trailingSpace = 1.0),
                        ChantToken("ad_15", NeumeKind.CLIVIS, listOf(8, 6), "me-", trailingSpace = 1.0),
                        ChantToken("ad_16", NeumeKind.PODATUS, listOf(7, 8), "us", mora = true, trailingSpace = 1.0),
                        ChantToken("ad_17", NeumeKind.DIVISION, division = DivisionType.MINIMA, trailingSpace = 1.0),
                        ChantToken("ad_18", NeumeKind.EPIPHONUS, listOf(4, 5), "in", trailingSpace = 1.0),
                        ChantToken("ad_19", NeumeKind.PUNCTUM, listOf(5), "te", trailingSpace = 1.0),
                        ChantToken("ad_20", NeumeKind.PUNCTUM, listOf(4), "con-", trailingSpace = 1.0),
                        ChantToken("ad_21", NeumeKind.PODATUS, listOf(4, 6), "fi-", trailingSpace = 1.0),
                        ChantToken("ad_22", NeumeKind.CLIVIS, listOf(7, 6), "do,", episema = true, trailingSpace = 1.0),
                        ChantToken("ad_23", NeumeKind.DIVISION, division = DivisionType.MINIMA, trailingSpace = 1.0),
                        ChantToken("ad_24", NeumeKind.PUNCTUM, listOf(8), "non", trailingSpace = 1.0),
                        ChantToken("ad_25", NeumeKind.CLIVIS, listOf(6, 5), "e-", trailingSpace = 1.0),
                        ChantToken("ad_26", NeumeKind.PORRECTUS, listOf(6, 4, 5), "ru-", trailingSpace = 1.0),
                        ChantToken("ad_27", NeumeKind.TORCULUS, listOf(5, 6, 5), "be-", episema = true, trailingSpace = 1.0),
                        ChantToken("ad_28", NeumeKind.PUNCTUM, listOf(5), "scam.", mora = true, trailingSpace = 1.0),
                        ChantToken("ad_29", NeumeKind.DIVISION, division = DivisionType.FINALIS, trailingSpace = 0.0)
                    )
                )
            )
        ),
        ChantPiece(
            id = "seed_kyrie_viii",
            title = "Kyrie VIII — Missa de Angelis",
            liturgicalType = "Kyriale",
            mode = "V",
            sourceRef = "Graduale Romanum · Mass VIII (15th–16th c.)",
            rubricNote = "Intoned by cantor (iij); sung smoothly with broad phrasing on the climacus.",
            dropCap = true,
            createdAt = "2026-01-14T11:30:00Z",
            updatedAt = "2026-01-14T11:30:00Z",
            lines = listOf(
                ChantLine(
                    id = "ky_l1",
                    clef = ClefType.C3,
                    bFlatKey = true,
                    showCustos = true,
                    tokens = listOf(
                        ChantToken("ky_1", NeumeKind.PUNCTUM, listOf(2), "Ky-", trailingSpace = 1.0),
                        ChantToken("ky_2", NeumeKind.PODATUS, listOf(4, 6), "ri-", trailingSpace = 1.0),
                        ChantToken("ky_3", NeumeKind.CLIMACUS, listOf(7, 6, 5, 4), "e", episema = true, trailingSpace = 1.0),
                        ChantToken("ky_4", NeumeKind.TORCULUS, listOf(5, 6, 4), "e-", trailingSpace = 1.0),
                        ChantToken("ky_5", NeumeKind.CLIVIS, listOf(4, 3), "le-", trailingSpace = 1.0),
                        ChantToken("ky_6", NeumeKind.PUNCTUM, listOf(2), "i-", trailingSpace = 1.0),
                        ChantToken("ky_7", NeumeKind.PUNCTUM, listOf(2), "son.", mora = true, trailingSpace = 1.0),
                        ChantToken("ky_8", NeumeKind.DIVISION, division = DivisionType.MAIOR, syllable = "iij.", trailingSpace = 1.0)
                    )
                ),
                ChantLine(
                    id = "ky_l2",
                    clef = ClefType.C3,
                    bFlatKey = true,
                    showCustos = false,
                    tokens = listOf(
                        ChantToken("ky_9", NeumeKind.PODATUS, listOf(6, 7), "Chri-", trailingSpace = 1.0),
                        ChantToken("ky_10", NeumeKind.CLIVIS, listOf(8, 7), "ste", trailingSpace = 1.0),
                        ChantToken("ky_11", NeumeKind.CLIMACUS, listOf(6, 5, 4), "e-", trailingSpace = 1.0),
                        ChantToken("ky_12", NeumeKind.PODATUS, listOf(3, 4), "le-", episema = true, trailingSpace = 1.0),
                        ChantToken("ky_13", NeumeKind.PUNCTUM, listOf(3), "i-", trailingSpace = 1.0),
                        ChantToken("ky_14", NeumeKind.PUNCTUM, listOf(2), "son.", mora = true, trailingSpace = 1.0),
                        ChantToken("ky_15", NeumeKind.DIVISION, division = DivisionType.FINALIS, trailingSpace = 0.0)
                    )
                )
            )
        ),
        ChantPiece(
            id = "seed_salve_regina",
            title = "Salve Regina (Simple Tone)",
            liturgicalType = "Antiphon",
            mode = "V",
            sourceRef = "Liber Usualis · Marian Antiphon after Compline",
            rubricNote = "Sung standing from Trinity Sunday until the Saturday before Advent.",
            dropCap = true,
            createdAt = "2026-01-18T16:15:00Z",
            updatedAt = "2026-01-18T16:15:00Z",
            lines = listOf(
                ChantLine(
                    id = "sr_l1",
                    clef = ClefType.C4,
                    bFlatKey = false,
                    showCustos = true,
                    tokens = listOf(
                        ChantToken("sr_1", NeumeKind.PUNCTUM, listOf(5), "Sal-", trailingSpace = 1.0),
                        ChantToken("sr_2", NeumeKind.PUNCTUM, listOf(4), "ve,", mora = true, trailingSpace = 1.0),
                        ChantToken("sr_3", NeumeKind.PUNCTUM, listOf(5), "Re-", trailingSpace = 1.0),
                        ChantToken("sr_4", NeumeKind.PUNCTUM, listOf(6), "gi-", trailingSpace = 1.0),
                        ChantToken("sr_5", NeumeKind.PUNCTUM, listOf(5), "na,", mora = true, trailingSpace = 1.0),
                        ChantToken("sr_6", NeumeKind.DIVISION, division = DivisionType.MINIMA, trailingSpace = 1.0),
                        ChantToken("sr_7", NeumeKind.PUNCTUM, listOf(8), "ma-", trailingSpace = 1.0),
                        ChantToken("sr_8", NeumeKind.PUNCTUM, listOf(7), "ter", trailingSpace = 1.0),
                        ChantToken("sr_9", NeumeKind.PUNCTUM, listOf(6), "mi-", trailingSpace = 1.0),
                        ChantToken("sr_10", NeumeKind.PUNCTUM, listOf(5), "se-", trailingSpace = 1.0),
                        ChantToken("sr_11", NeumeKind.PUNCTUM, listOf(6), "ri-", trailingSpace = 1.0),
                        ChantToken("sr_12", NeumeKind.PUNCTUM, listOf(5), "cor-", trailingSpace = 1.0),
                        ChantToken("sr_13", NeumeKind.PUNCTUM, listOf(4), "di-", trailingSpace = 1.0),
                        ChantToken("sr_14", NeumeKind.PUNCTUM, listOf(3), "ae:", mora = true, trailingSpace = 1.0),
                        ChantToken("sr_15", NeumeKind.DIVISION, division = DivisionType.MINOR, trailingSpace = 1.0)
                    )
                ),
                ChantLine(
                    id = "sr_l2",
                    clef = ClefType.C4,
                    bFlatKey = false,
                    showCustos = false,
                    tokens = listOf(
                        ChantToken("sr_16", NeumeKind.PUNCTUM, listOf(5), "vi-", trailingSpace = 1.0),
                        ChantToken("sr_17", NeumeKind.PUNCTUM, listOf(6), "ta,", mora = true, trailingSpace = 1.0),
                        ChantToken("sr_18", NeumeKind.PUNCTUM, listOf(8), "dul-", trailingSpace = 1.0),
                        ChantToken("sr_19", NeumeKind.PUNCTUM, listOf(7), "ce-", trailingSpace = 1.0),
                        ChantToken("sr_20", NeumeKind.PUNCTUM, listOf(6), "do,", mora = true, trailingSpace = 1.0),
                        ChantToken("sr_21", NeumeKind.DIVISION, division = DivisionType.VIRGULA, trailingSpace = 1.0),
                        ChantToken("sr_22", NeumeKind.PUNCTUM, listOf(5), "et", trailingSpace = 1.0),
                        ChantToken("sr_23", NeumeKind.PUNCTUM, listOf(6), "spes", trailingSpace = 1.0),
                        ChantToken("sr_24", NeumeKind.PUNCTUM, listOf(5), "no-", trailingSpace = 1.0),
                        ChantToken("sr_25", NeumeKind.PUNCTUM, listOf(4), "stra,", trailingSpace = 1.0),
                        ChantToken("sr_26", NeumeKind.CLIVIS, listOf(4, 3), "sal-", episema = true, trailingSpace = 1.0),
                        ChantToken("sr_27", NeumeKind.PUNCTUM, listOf(3), "ve.", mora = true, trailingSpace = 1.0),
                        ChantToken("sr_28", NeumeKind.DIVISION, division = DivisionType.FINALIS, trailingSpace = 0.0)
                    )
                )
            )
        ),
        ChantPiece(
            id = "seed_veni_creator",
            title = "Veni Creator Spiritus",
            liturgicalType = "Hymn",
            mode = "VIII",
            sourceRef = "Antiphonale Monasticum · Vespers of Pentecost",
            rubricNote = "Hymn in iambic dimeter; observe gentle breath at each virgula.",
            dropCap = true,
            createdAt = "2026-01-22T08:40:00Z",
            updatedAt = "2026-01-22T08:40:00Z",
            lines = listOf(
                ChantLine(
                    id = "vc_l1",
                    clef = ClefType.C4,
                    bFlatKey = false,
                    showCustos = true,
                    tokens = listOf(
                        ChantToken("vc_1", NeumeKind.PUNCTUM, listOf(5), "Ve-", trailingSpace = 1.0),
                        ChantToken("vc_2", NeumeKind.PUNCTUM, listOf(6), "ni,", trailingSpace = 1.0),
                        ChantToken("vc_3", NeumeKind.CLIVIS, listOf(5, 4), "Cre-", trailingSpace = 1.0),
                        ChantToken("vc_4", NeumeKind.PUNCTUM, listOf(5), "a-", trailingSpace = 1.0),
                        ChantToken("vc_5", NeumeKind.PUNCTUM, listOf(6), "tor", trailingSpace = 1.0),
                        ChantToken("vc_6", NeumeKind.PODATUS, listOf(5, 6), "Spi-", episema = true, trailingSpace = 1.0),
                        ChantToken("vc_7", NeumeKind.PUNCTUM, listOf(8), "ri-", trailingSpace = 1.0),
                        ChantToken("vc_8", NeumeKind.PUNCTUM, listOf(8), "tus,", mora = true, trailingSpace = 1.0),
                        ChantToken("vc_9", NeumeKind.DIVISION, division = DivisionType.MINOR, trailingSpace = 1.0)
                    )
                ),
                ChantLine(
                    id = "vc_l2",
                    clef = ClefType.C4,
                    bFlatKey = false,
                    showCustos = false,
                    tokens = listOf(
                        ChantToken("vc_10", NeumeKind.PUNCTUM, listOf(8), "men-", trailingSpace = 1.0),
                        ChantToken("vc_11", NeumeKind.PUNCTUM, listOf(6), "tes", trailingSpace = 1.0),
                        ChantToken("vc_12", NeumeKind.PODATUS, listOf(7, 8), "tu-", trailingSpace = 1.0),
                        ChantToken("vc_13", NeumeKind.PUNCTUM, listOf(9), "o-", trailingSpace = 1.0),
                        ChantToken("vc_14", NeumeKind.PUNCTUM, listOf(8), "rum", trailingSpace = 1.0),
                        ChantToken("vc_15", NeumeKind.QUILISMA, listOf(7, 8), "vi-", trailingSpace = 1.0),
                        ChantToken("vc_16", NeumeKind.CLIVIS, listOf(8, 6), "si-", trailingSpace = 1.0),
                        ChantToken("vc_17", NeumeKind.PUNCTUM, listOf(5), "ta.", mora = true, trailingSpace = 1.0),
                        ChantToken("vc_18", NeumeKind.DIVISION, division = DivisionType.FINALIS, trailingSpace = 0.0)
                    )
                )
            )
        )
    )
}
