package com.kk.labelprinter.protocol

import java.util.Locale

/** Outcome of reading and matching an RFID label roll tag against the 11 supported [LabelSpec] sizes. */
sealed interface RfidDetectionResult {
    data class Detected(
        val labelSpec: LabelSpec,
        val tagInfo: RfidTagInfo
    ) : RfidDetectionResult

    data object NotDetected : RfidDetectionResult
}

/** Maps Niimbot RFID `barCode` / SKU strings onto the 11 predefined [LabelSpec] sizes without guessing. */
object RfidLabelCatalog {
    private val ROUND_PREFIX_PATTERN: Regex = Regex("(?:^|[^A-Z0-9])R(\\d{2})(?:[^0-9]|$)")
    private val ROUND_DIM_PATTERN: Regex = Regex("(?:^|[^0-9])(\\d{2})\\s*[*×X]\\s*(\\d{2})R(?:[^A-Z]|$)")
    private val RECT_DIM_PATTERN: Regex =
        Regex("(?:^|[^0-9])(\\d{2,3})\\s*[*×X]\\s*(\\d{2,3})(?!R(?:[^A-Z]|$))(?:[^0-9]|$)")

    private val EXACT_SKU_MAP: Map<String, LabelSpec> = buildMap {
        LabelSpec.entries.forEach { spec -> put(spec.id, spec) }
        put("R50", LabelSpec.ROUND_50)
        put("R41", LabelSpec.ROUND_41)
        put("R31", LabelSpec.ROUND_31)
    }

    private val ROUND_BY_DIAMETER_MM: Map<Int, LabelSpec> = LabelSpec.entries
        .filter { it.shape == LabelShape.ROUND }
        .associateBy { it.widthMm }

    private val NON_ROUND_BY_SIZE_MM: Map<Pair<Int, Int>, LabelSpec> = LabelSpec.entries
        .filter { it.shape != LabelShape.ROUND }
        .associateBy { it.widthMm to it.heightMm }

    /** Parses an `RfidInfo (0x1B)` packet and resolves its barcode into a strict [RfidDetectionResult]. */
    fun detectFromPacket(packet: NiimbotPacket): RfidDetectionResult {
        val tagInfo = ProtocolResponses.parseRfidTag(packet)
        val labelSpec = tagInfo?.let { resolveByBarCode(it.barCode) }
        return if (tagInfo != null && labelSpec != null) {
            RfidDetectionResult.Detected(labelSpec = labelSpec, tagInfo = tagInfo)
        } else {
            RfidDetectionResult.NotDetected
        }
    }

    /** Resolves an RFID barcode/SKU string onto a single unambiguous [LabelSpec], or `null` if unknown. */
    fun resolveByBarCode(barCode: String?): LabelSpec? {
        val normalized = barCode?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (normalized.isEmpty()) return null
        val exactMatch = EXACT_SKU_MAP[normalized]
        return exactMatch ?: matchByPattern(normalized)
    }

    private fun matchByPattern(normalized: String): LabelSpec? {
        val roundMatches = findRoundMatches(normalized)
        val nonRoundMatches = findNonRoundMatches(normalized)
        return when {
            roundMatches.isNotEmpty() && nonRoundMatches.isNotEmpty() -> null
            roundMatches.isNotEmpty() -> roundMatches.singleOrNull()
            else -> nonRoundMatches.singleOrNull()
        }
    }

    private fun findRoundMatches(normalized: String): Set<LabelSpec> {
        val matches = mutableSetOf<LabelSpec>()
        ROUND_DIM_PATTERN.findAll(normalized).forEach { result ->
            val widthMm = result.groupValues[1].toIntOrNull()
            val heightMm = result.groupValues[2].toIntOrNull()
            if (widthMm != null && widthMm == heightMm) {
                ROUND_BY_DIAMETER_MM[widthMm]?.let(matches::add)
            }
        }
        ROUND_PREFIX_PATTERN.findAll(normalized).forEach { result ->
            val diameterMm = result.groupValues[1].toIntOrNull()
            diameterMm?.let { ROUND_BY_DIAMETER_MM[it]?.let(matches::add) }
        }
        return matches
    }

    private fun findNonRoundMatches(normalized: String): Set<LabelSpec> {
        val matches = mutableSetOf<LabelSpec>()
        val rawMatches = RECT_DIM_PATTERN.findAll(normalized).toList()
        // Reject ambiguous barcodes containing multiple dimension pairs (e.g., "50*30 / 40*20").
        if (rawMatches.size > 1) return emptySet()
        rawMatches.forEach { result ->
            val widthMm = result.groupValues[1].toIntOrNull()
            val heightMm = result.groupValues[2].toIntOrNull()
            if (widthMm != null && heightMm != null) {
                NON_ROUND_BY_SIZE_MM[widthMm to heightMm]?.let(matches::add)
            }
        }
        return matches
    }
}
