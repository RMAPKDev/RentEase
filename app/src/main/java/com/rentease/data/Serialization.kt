package com.rentease.data

import kotlinx.serialization.json.Json

val RentalJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
