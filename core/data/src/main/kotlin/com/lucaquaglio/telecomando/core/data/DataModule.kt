package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.discovery.NetworkTvDiscovery
import com.lucaquaglio.telecomando.core.data.discovery.TvDiscovery
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Hilt bindings for the data layer. */
@Module
@InstallIn(SingletonComponent::class)
internal interface DataModule {
    @Binds
    fun tvDiscovery(impl: NetworkTvDiscovery): TvDiscovery
}
