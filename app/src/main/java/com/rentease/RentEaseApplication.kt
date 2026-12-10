package com.rentease

import android.app.Application
import com.rentease.data.RentalDataModule

class RentEaseApplication : Application() {
    val dataModule: RentalDataModule by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RentalDataModule(this)
    }
}
