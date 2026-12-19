package com.lucaquaglio.telecomando.core.data

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Hilt bindings for the data layer. Repositories are added here as they are built. */
@Module
@InstallIn(SingletonComponent::class)
object DataModule
