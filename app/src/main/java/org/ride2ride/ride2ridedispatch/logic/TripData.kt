package org.ride2ride.ride2ridedispatch.logic

import java.util.UUID

/**
 * TripData: The standardized 15-point data blueprint for the Ride2Ride system.
 * Includes shiftId for session grouping, a unique UUID, and verification flags.
 */
data class TripData(
    val uuid: String = UUID.randomUUID().toString(),
    val shiftId: String = "",
    val type: String = "",
    val context: String = "",
    val fare: Double = 0.0,
    val rating: Double = 0.0,
    val surge: Double = 0.0,
    val pTime: Int = 0,
    val pDist: Double = 0.0,
    val pLoc: String = "",
    val dTime: Int = 0,
    val dDist: Double = 0.0,
    val dLoc: String = "",
    val isVerified: Boolean = false, // True if confirmed by "Last Trip" card
    val isCompletionState: Boolean = false // Helper flag for routing
)