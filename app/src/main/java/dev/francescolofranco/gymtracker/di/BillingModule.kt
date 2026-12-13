package dev.francescolofranco.gymtracker.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.francescolofranco.gymtracker.data.billing.PlayTipBillingClient
import dev.francescolofranco.gymtracker.data.billing.TipBillingClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {

    @Binds
    @Singleton
    abstract fun bindTipBillingClient(impl: PlayTipBillingClient): TipBillingClient
}
