package com.cantussanctimeinradi.app.data

import com.cantussanctimeinradi.app.engine.MeinradEngine
import com.cantussanctimeinradi.app.model.AccidentalType
import com.cantussanctimeinradi.app.model.ChantToken
import com.cantussanctimeinradi.app.model.ClefType
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.LiturgicalSignType
import com.cantussanctimeinradi.app.model.NeumeKind
import com.cantussanctimeinradi.app.model.RomanianCue
import com.cantussanctimeinradi.app.model.SpacerSize

data class GlyphCatalogEntry(
    val id: String,
    val category: String,
    val name: String,
    val description: String,
    val meinradSample: String,
    val keyboardKeys: String,
    val unicodeRange: String,
    val buildToken: () -> ChantToken
)

sealed interface RefMarkEffect {
    data object Mora : RefMarkEffect
    data object Episema : RefMarkEffect
    data object Ictus : RefMarkEffect
    data class Accidental(val accidental: AccidentalType) : RefMarkEffect
    data class Romanian(val cue: RomanianCue) : RefMarkEffect
}

data class RefBoxItem(
    val id: String,
    val tab: String,
    val name: String,
    val latinSubtitle: String,
    val sample: String,
    val hint: String,
    val markEffect: RefMarkEffect? = null,
    val buildToken: ((anchor: Int) -> ChantToken)? = null
)

object GlyphCatalog {

    val CHART_CATEGORIES = listOf(
        "All",
        "Clefs & Staff",
        "Single Neumes",
        "Compound Neumes",
        "Divisions & Breaths",
        "Rhythmic & Markings",
        "Liturgical & PUA"
    )

    val ENTRIES: List<GlyphCatalogEntry> = listOf(
        GlyphCatalogEntry(
            "clef_c4", "Clefs & Staff", "C4 Clef (Do on 4th Line)",
            "Standard monastic clef placing Do (C) on the top staff line.",
            "Bvv", "B", "U+0042 / U+EA00",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLEF, clef = ClefType.C4, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "clef_c3", "Clefs & Staff", "C3 Clef (Do on 3rd Line)",
            "Common clef for Mode V, VI, and Kyriale melodies.",
            "Vvv", "V", "U+0056 / U+EA01",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLEF, clef = ClefType.C3, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "clef_c2", "Clefs & Staff", "C2 Clef (Do on 2nd Line)",
            "Places Do (C) on the second line from bottom.",
            "Cvv", "C", "U+0043 / U+EA02",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLEF, clef = ClefType.C2, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "clef_f3", "Clefs & Staff", "F3 Clef (Fa on 3rd Line)",
            "Lower-range chant clef placing Fa (F) on the third line.",
            "Xvv", "X", "U+0058 / U+EA03",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLEF, clef = ClefType.F3, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "clef_f2", "Clefs & Staff", "F2 Clef (Fa on 2nd Line)",
            "Deep tessitura clef placing Fa (F) on the second line.",
            "Zvv", "Z", "U+005A / U+EA05",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLEF, clef = ClefType.F2, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "staff_spacers", "Clefs & Staff", "Empty Staff Segments (3, 1, ⅜, ¼, ⅛)",
            "Five precision staff widths for micro-aligning neumes over syllables.",
            "cvzbx", "c  v  z  b  x", "U+EA10–U+EA14",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.SPACER, spacer = SpacerSize.ONE, trailingSpace = 0.0) }
        ),
        GlyphCatalogEntry(
            "custos_sign", "Clefs & Staff", "Custos (Line-End Guide)",
            "Indicates the opening pitch of the following staff line.",
            "vv\uEAA5v", "Alt+X EAA0–EAAA", "U+EAA0–U+EAAA",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CUSTOS, pitches = listOf(5), trailingSpace = 0.0) }
        ),
        GlyphCatalogEntry(
            "neume_punctum", "Single Neumes", "Punctum Quadratum",
            "Fundamental square note across 12 diatonic vertical positions.",
            "vsdfghjklv", "= a s d f g h j k l ;", "U+EA30–U+EA3B",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.PUNCTUM, pitches = listOf(5), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_virga", "Single Neumes", "Virga (Right Stem)",
            "Square note with descending right stem, used at melodic peaks or opening a climacus.",
            "v4v5v6v7v", "1 2 3 4 5 6 7 8 9 0", "U+EA70–U+EA7B",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.VIRGA, pitches = listOf(6), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_rhombus", "Single Neumes", "Punctum Inclinatum (Rhombus)",
            "Diamond-shaped descending note head used in climacus runs.",
            "v^b%b\$v", "! @ # \$ % ^ & * ( )", "U+EA80–U+EA8B",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.RHOMBUS, pitches = listOf(5), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_quilisma", "Single Neumes", "Quilisma",
            "Serrated anticipatory note lengthening the preceding pitch before rising.",
            "vf\uEA95bvjv", "Alt+X EA90–EA9A", "U+EA90–U+EA9A",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.QUILISMA, pitches = listOf(5, 6), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_oriscus", "Single Neumes", "Oriscus",
            "Ornamental inflection note often linked into a pressus or salicus.",
            "vv\uEB85vv", "Alt+X EB80–EB8B", "U+EB80–U+EB8B",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.ORISCUS, pitches = listOf(5), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_apostropha", "Single Neumes", "Apostropha / Strophicus",
            "Light repercussive note; doubled or tripled as Bistropha / Tristropha.",
            "v\uEB96b\uEB96b\uEB96v", "Alt+X EB90–EB9B", "U+EB90–U+EB9B",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.APOSTROPHA, pitches = listOf(6), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_reciting", "Single Neumes", "Reciting Tone (Tenor)",
            "Hollow/extended psalmody reciting note for liturgical tones.",
            "vv\uEAB6vv", "Alt+X EAB0–EABA", "U+EAB0–U+EABA",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.RECITING, pitches = listOf(6), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_podatus", "Compound Neumes", "Podatus (Pes)",
            "Two ascending notes: zero-width bottom (A–:) combined with special top (Q–P).",
            "vFTvFYvFU\uEC95\uEC96v", "Shift(A–:) + Shift(Q–P)", "U+EA4x + U+EA5x",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.PODATUS, pitches = listOf(4, 6), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_clivis", "Compound Neumes", "Clivis (Flexa)",
            "Two descending notes: left-stemmed upper note (q–p) + lower punctum (+ sidebar for 3rd+).",
            "vygvy\uEC76fv", "q–p + (EC7x) + a–;", "U+EA6x + U+EA3x",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLIVIS, pitches = listOf(6, 5), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_torculus", "Compound Neumes", "Torculus",
            "Three-note arch figure (low–high–low).",
            "vfygv", "f + y + g", "U+EA3x + U+EA6x + U+EA3x",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.TORCULUS, pitches = listOf(4, 6, 5), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_porrectus", "Compound Neumes", "Porrectus (Curved & Straight)",
            "Three-note valley figure (high–low–high) with diagonal ligature stroke.",
            "v\uEC76\uEAD6Yv\uEC77\uEAF7Yv", "EC7x + EAD/EAF + Top", "U+EAD0–U+EB2A",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.PORRECTUS, pitches = listOf(6, 5, 6), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_climacus", "Compound Neumes", "Climacus",
            "Virga followed by two or more descending puncta inclinata.",
            "v6z%b\$v", "Virga + z + Rhombi", "U+EA7x + U+EA8x",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLIMACUS, pitches = listOf(6, 5, 4), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_epiphonus", "Compound Neumes", "Epiphonus (Liquescent Podatus)",
            "Ascending two-note neume with diminished upper note for liquid consonants (l, m, n, r).",
            "vv\uEB54\uEB45vv", "Alt+X EB5x + EB4x", "U+EB50–EB5B + U+EB4x",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.EPIPHONUS, pitches = listOf(4, 5), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "neume_cephalicus", "Compound Neumes", "Cephalicus (Liquescent Clivis)",
            "Descending two-note liquescent neume.",
            "vv\uEB65\uEB72vv", "Alt+X EB6x + EB7x", "U+EB60–EB6B + U+EB7x",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.CEPHALICUS, pitches = listOf(6, 4), trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "div_virgula", "Divisions & Breaths", "Virgula (Breath Mark)",
            "Short breathing tick positioned above the fourth line.",
            "vv\\vv", "\\", "U+005C",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.VIRGULA, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "div_minima", "Divisions & Breaths", "Divisio Minima (Quarter Bar)",
            "Incise / brief phrasing pause across the top line.",
            "vv[vv", "[", "U+005B / U+EA20",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.MINIMA, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "div_minor", "Divisions & Breaths", "Divisio Minor (Half Bar)",
            "Member pause spanning the middle two spaces.",
            "vv{vv", "{", "U+007B / U+EA21",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.MINOR, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "div_maior", "Divisions & Breaths", "Divisio Maior (Full Bar)",
            "Full clause pause spanning all four lines of the staff.",
            "vv]vv", "]", "U+005D / U+EA22",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.MAIOR, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "div_finalis", "Divisions & Breaths", "Divisio Finalis (Double Bar)",
            "Concluding double barline or alternation marker between choirs.",
            "vv}vv", "}", "U+007D / U+EA23",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.FINALIS, trailingSpace = 0.0) }
        ),
        GlyphCatalogEntry(
            "mark_mora", "Rhythmic & Markings", "Punctum Mora (Rhythmic Dot)",
            "Doubles the duration of a note. Lower keys for lines, shifted keys for spaces.",
            "vf,vg<v", "n m , . /  &  N M < > ?", "U+EC30–U+EC3B",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.PUNCTUM, pitches = listOf(5), mora = true, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "mark_episema", "Rhythmic & Markings", "Horizontal Episema (1-Wide & 3-Wide)",
            "Expressive lengthening bar placed over a single note or a 3-note neume group.",
            "v\uEC55fv\uEC67ghgv", "Alt+X EC5x / EC6x", "U+EC50–U+EC6B",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.PUNCTUM, pitches = listOf(5), episema = true, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "mark_ictus", "Rhythmic & Markings", "Vertical Episema (Solesmes Ictus)",
            "Rhythmic step marker placed beneath a notehead.",
            "v\uEC42fv\uEC43gv", "Alt+X EC40–EC4D", "U+EC40–U+EC4D",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.PUNCTUM, pitches = listOf(5), ictus = true, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "mark_accidentals", "Rhythmic & Markings", "Flat, Natural & Sharp",
            "Pitch-aligned accidentals (most commonly B-flat te and B-natural ti).",
            "v\uEC07v\uEC17v\uEC27v", "EC0x / EC1x / EC2x", "U+EC00–U+EC2A",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.ACCIDENTAL, accidental = AccidentalType.FLAT, pitches = listOf(7), trailingSpace = 0.25) }
        ),
        GlyphCatalogEntry(
            "mark_romanian", "Rhythmic & Markings", "Romanian Letters (Tenete & Celeriter)",
            "St. Gall expressive cues: t (hold/tenete) and c (move lightly/celeriter).",
            "v\uECA7gv\uECB5gv", "ECAx / ECBx", "U+ECA0–U+ECB6",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.PUNCTUM, pitches = listOf(5), romanian = RomanianCue.TENETE, trailingSpace = 1.0) }
        ),
        GlyphCatalogEntry(
            "lit_versicle", "Liturgical & PUA", "Versicle & Response (℣ / ℟) & Cross (✠)",
            "Standard monastic office rubric symbols encoded in Meinrad PUA block EBF.",
            "\uEBF0 \uEBF1 \uEBF2", "EBF0 / EBF1 / EBF2", "U+EBF0–U+EBF2",
            { ChantToken(MeinradEngine.createTokenId(), NeumeKind.LITURGICAL, liturgical = LiturgicalSignType.VERSICLE, trailingSpace = 0.0) }
        )
    )

    val REF_TABS = listOf("All", "Neumes", "Quilismas & Ornaments", "Special Marks", "Divisions & Symbols")

    val REFERENCE_ITEMS: List<RefBoxItem> = listOf(
        RefBoxItem("ref_punctum", "Neumes", "Punctum", "Single square note", "vgv", "= a–;", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.PUNCTUM, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_podatus_2", "Neumes", "Podatus (2nd)", "Ascending step", "vFTv", "A–: + Q–P", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.PODATUS, listOf(a, MeinradEngine.clampPos(a + 1)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_podatus_3", "Neumes", "Podatus (3rd)", "Ascending skip", "vFYv", "A–: + Q–P", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.PODATUS, listOf(a, MeinradEngine.clampPos(a + 2)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_podatus_4", "Neumes", "Podatus (4th)", "With connecting bar", "vFU\uEC95\uEC96v", "U+EC9x bar", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.PODATUS, listOf(a, MeinradEngine.clampPos(a + 3)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_clivis_2", "Neumes", "Clivis (2nd)", "Descending step", "vygv", "q–p + a–;", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLIVIS, listOf(a, MeinradEngine.clampPos(a - 1)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_clivis_3", "Neumes", "Clivis (3rd)", "Descending skip + bar", "vy\uEC76fv", "U+EC7x bar", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLIVIS, listOf(a, MeinradEngine.clampPos(a - 2)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_torculus", "Neumes", "Torculus", "Low–High–Low arch", "vfygv", "3 notes", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.TORCULUS, listOf(a, MeinradEngine.clampPos(a + 1), a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_porrectus", "Neumes", "Porrectus", "High–Low–High valley", "v\uEC76\uEAD6Yv", "U+EADx", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.PORRECTUS, listOf(a, MeinradEngine.clampPos(a - 1), a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_climacus", "Neumes", "Climacus", "Virga + descending diamonds", "v6z%b\$v", "3 descending", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.CLIMACUS, listOf(a, MeinradEngine.clampPos(a - 1), MeinradEngine.clampPos(a - 2)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_scandicus", "Neumes", "Scandicus", "Three ascending notes", "vfGYv", "3 ascending", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.SCANDICUS, listOf(a, MeinradEngine.clampPos(a + 1), MeinradEngine.clampPos(a + 2)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_virga", "Neumes", "Virga", "Right-stemmed peak note", "v6v", "1–0", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.VIRGA, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_rhombus", "Neumes", "Inclinatum", "Diamond descending note", "v%v", "!–)", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.RHOMBUS, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_reciting", "Neumes", "Reciting Tenor", "Psalm tone reciting note", "v\uEAB6v", "U+EABx", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.RECITING, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_quilisma_2", "Quilismas & Ornaments", "Quilisma-Pes (2nd)", "Serrated anticipatory rise", "v\uEA95bhv", "U+EA9x", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.QUILISMA, listOf(a, MeinradEngine.clampPos(a + 1)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_quilisma_3", "Quilismas & Ornaments", "Quilisma-Pes (3rd)", "Quilisma leaping a third", "v\uEA95bjv", "U+EA9x", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.QUILISMA, listOf(a, MeinradEngine.clampPos(a + 2)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_oriscus", "Quilismas & Ornaments", "Oriscus", "Pressus / salicus inflection", "v\uEB85v", "U+EB8x", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.ORISCUS, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_apostropha", "Quilismas & Ornaments", "Apostropha", "Light strophicus note", "v\uEB95v", "U+EB9x", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.APOSTROPHA, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_bistropha", "Quilismas & Ornaments", "Bistropha", "Doubled repercussive unison", "v\uEB96b\uEB96v", "2× strophicus", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.BISTROPHA, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_tristropha", "Quilismas & Ornaments", "Tristropha", "Tripled repercussive unison", "v\uEB96b\uEB96b\uEB96v", "3× strophicus", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.TRISTROPHA, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_bivirga", "Quilismas & Ornaments", "Bivirga", "Doubled virga accent", "v6z6v", "2× virga", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.BIVIRGA, listOf(a), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_epiphonus", "Quilismas & Ornaments", "Epiphonus", "Liquescent ascending pes", "v\uEB54\uEB45v", "U+EB5x/EB4x", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.EPIPHONUS, listOf(a, MeinradEngine.clampPos(a + 1)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_cephalicus", "Quilismas & Ornaments", "Cephalicus", "Liquescent descending clivis", "v\uEB65\uEB72vv", "U+EB6x/EB7x", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.CEPHALICUS, listOf(a, MeinradEngine.clampPos(a - 1)), trailingSpace = 1.0)
        }),
        RefBoxItem("ref_mora", "Special Marks", "Punctum Mora", "Doubles note duration (dot)", "vg<v", "n–/ · N–?", markEffect = RefMarkEffect.Mora),
        RefBoxItem("ref_episema", "Special Marks", "Horizontal Episema", "Expressive lengthening bar", "v\uEC55gv", "U+EC5x/EC6x", markEffect = RefMarkEffect.Episema),
        RefBoxItem("ref_ictus", "Special Marks", "Vertical Ictus", "Solesmes rhythmic step mark", "v\uEC43gv", "U+EC4x", markEffect = RefMarkEffect.Ictus),
        RefBoxItem("ref_flat", "Special Marks", "Flat (Molle ♭)", "Lowers B to B-flat (te)", "v\uEC07jv", "U+EC0x", markEffect = RefMarkEffect.Accidental(AccidentalType.FLAT)),
        RefBoxItem("ref_natural", "Special Marks", "Natural (Durum ♮)", "Restores B-natural (ti)", "v\uEC17jv", "U+EC1x", markEffect = RefMarkEffect.Accidental(AccidentalType.NATURAL)),
        RefBoxItem("ref_tenete", "Special Marks", "Romanian \"t\" (Tenete)", "St. Gall hold / broaden cue", "v\uECA7gv", "U+ECAx", markEffect = RefMarkEffect.Romanian(RomanianCue.TENETE)),
        RefBoxItem("ref_celeriter", "Special Marks", "Romanian \"c\" (Celeriter)", "St. Gall light / flowing cue", "v\uECB5gv", "U+ECBx", markEffect = RefMarkEffect.Romanian(RomanianCue.CELERITER)),
        RefBoxItem("ref_virgula", "Divisions & Symbols", "Virgula (Breath)", "Quick breath tick above staff", "v\\v", "key \\", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.VIRGULA, trailingSpace = 1.0)
        }),
        RefBoxItem("ref_minima", "Divisions & Symbols", "Divisio Minima", "Quarter barline (incise)", "v[v", "key [", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.MINIMA, trailingSpace = 1.0)
        }),
        RefBoxItem("ref_minor", "Divisions & Symbols", "Divisio Minor", "Half barline (mediant)", "v{v", "key {", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.MINOR, trailingSpace = 1.0)
        }),
        RefBoxItem("ref_maior", "Divisions & Symbols", "Divisio Maior", "Full barline (clause)", "v]v", "key ]", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.MAIOR, trailingSpace = 1.0)
        }),
        RefBoxItem("ref_finalis", "Divisions & Symbols", "Divisio Finalis", "Double concluding bar", "v}v", "key }", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.FINALIS, trailingSpace = 0.0)
        }),
        RefBoxItem("ref_comma", "Divisions & Symbols", "Breath Comma", "Soft phrasing comma", "v\uEBF5v", "U+EBF5", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.DIVISION, division = DivisionType.COMMA, trailingSpace = 1.0)
        }),
        RefBoxItem("ref_custos", "Divisions & Symbols", "Custos (Guide)", "Next-line pitch cue", "v\uEAA5v", "U+EAAx", buildToken = { a ->
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.CUSTOS, listOf(a), trailingSpace = 0.0)
        }),
        RefBoxItem("ref_versicle", "Divisions & Symbols", "Versicle (℣)", "Cantor office rubric", "\uEBF0", "U+EBF0", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.LITURGICAL, liturgical = LiturgicalSignType.VERSICLE, trailingSpace = 0.0)
        }),
        RefBoxItem("ref_response", "Divisions & Symbols", "Response (℟)", "Choir response rubric", "\uEBF1", "U+EBF1", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.LITURGICAL, liturgical = LiturgicalSignType.RESPONSE, trailingSpace = 0.0)
        }),
        RefBoxItem("ref_cross", "Divisions & Symbols", "Liturgical Cross (✠)", "Blessing / Gospel sign", "\uEBF2", "U+EBF2", buildToken = {
            ChantToken(MeinradEngine.createTokenId(), NeumeKind.LITURGICAL, liturgical = LiturgicalSignType.CROSS, trailingSpace = 0.0)
        })
    )
}
