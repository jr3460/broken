package org.ride2ride.ride2ridedispatch.logic

import java.util.UUID

data class TripData(
    val uuid: String = UUID.randomUUID().toString(),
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
    val dLoc: String = ""
)